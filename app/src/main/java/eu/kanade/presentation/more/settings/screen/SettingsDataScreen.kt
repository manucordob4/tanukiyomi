package eu.kanade.presentation.more.settings.screen

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MultiChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.google.zxing.client.android.Intents
import com.hippo.unifile.UniFile
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.data.StorageInfo
import eu.kanade.presentation.more.settings.widget.BasePreferenceWidget
import eu.kanade.presentation.more.settings.widget.EditTextPreferenceWidget
import eu.kanade.presentation.more.settings.widget.PrefsHorizontalPadding
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TrailingWidgetBuffer
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.data.backup.create.BackupCreateWorker
import eu.kanade.tachiyomi.data.backup.create.BackupCreator
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreWorker
import eu.kanade.tachiyomi.data.download.WebDavChapterSyncWorker
import eu.kanade.tachiyomi.data.export.LibraryExporter
import eu.kanade.tachiyomi.data.export.LibraryExporter.ExportOptions
import eu.kanade.tachiyomi.data.sync.SyncDataJob
import eu.kanade.tachiyomi.data.sync.SyncManager
import eu.kanade.tachiyomi.data.sync.service.GoogleDriveSyncService
import eu.kanade.tachiyomi.data.sync.service.deleteWebDavSyncFile
import eu.kanade.tachiyomi.util.system.DeviceUtil
import eu.kanade.tachiyomi.util.system.launchOrToast
import eu.kanade.tachiyomi.util.system.notificationMessage
import eu.kanade.tachiyomi.util.system.startActivityOrToast
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import mihon.app.di.appGraph
import mihon.core.navigation.CreateBackupRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.RestoreBackupRoute
import mihon.core.navigation.SyncSettingsSelectorRoute
import mihon.core.navigation.SyncTriggerOptionsRoute
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.Help
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.sy.materialsymbols.SYMaterialSymbols
import mihon.icons.sy.materialsymbols.rounded.QrCodeScanner
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.storage.displayablePath
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.storage.service.StoragePreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import com.google.api.services.drive.model.File as DriveFile

@Serializable
data object SettingsDataScreen : SearchableSettings {

    val restorePreferenceKeyString = MR.strings.label_backup
    const val HELP_URL = "https://mihon.app/docs/faq/storage"

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.label_data_storage

    @Composable
    override fun RowScope.AppBarAction() {
        val uriHandler = LocalUriHandler.current
        IconButton(onClick = { uriHandler.openUri(HELP_URL) }) {
            Icon(
                imageVector = MaterialSymbols.AutoMirroredRounded.Help,
                contentDescription = stringResource(MR.strings.tracking_guide),
            )
        }
    }

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val backupPreferences = remember { context.appGraph.backupPreferences }
        val storagePreferences = remember { context.appGraph.storagePreferences }

        // SY -->
        val syncPreferences = remember { context.appGraph.syncPreferences }
        val syncService by syncPreferences.syncService.collectAsState()
        // SY <--

        return listOf(
            getStorageLocationPref(storagePreferences = storagePreferences),
            Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.pref_storage_location_info)),

            getBackupAndRestoreGroup(backupPreferences = backupPreferences),
            getDataGroup(),
            getExportGroup(),
        ) + /* SY --> */ getSyncPreferences(syncPreferences = syncPreferences, syncService = syncService) /* SY <-- */
    }

    @Composable
    fun storageLocationPicker(
        storageDirPref: tachiyomi.core.common.preference.Preference<String>,
    ): ManagedActivityResultLauncher<Uri?, Uri?> {
        val context = LocalContext.current

        return rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocumentTree(),
        ) { uri ->
            if (uri != null) {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION

                // For some reason InkBook devices do not implement the SAF properly. Persistable URI grants do not
                // work. However, simply retrieving the URI and using it works fine for these devices. Access is not
                // revoked after the app is closed or the device is restarted.
                // This also holds for some Samsung devices. Thus, we simply execute inside of a try-catch block and
                // ignore the exception if it is thrown.
                try {
                    context.contentResolver.takePersistableUriPermission(uri, flags)
                } catch (e: SecurityException) {
                    logcat(LogPriority.ERROR, e)
                    context.toast(MR.strings.file_picker_uri_permission_unsupported)
                }

                UniFile.fromUri(context, uri)?.let {
                    storageDirPref.set(it.uri.toString())
                }
            }
        }
    }

    @Composable
    fun storageLocationText(
        storageDirPref: tachiyomi.core.common.preference.Preference<String>,
    ): String {
        val context = LocalContext.current
        val storageDir by storageDirPref.collectAsState()

        if (storageDir == storageDirPref.defaultValue()) {
            return stringResource(MR.strings.no_location_set)
        }

        return remember(storageDir) {
            val file = UniFile.fromUri(context, storageDir.toUri())
            file?.displayablePath
        } ?: stringResource(MR.strings.invalid_location, storageDir)
    }

    @Composable
    private fun getStorageLocationPref(
        storagePreferences: StoragePreferences,
    ): Preference.PreferenceItem.TextPreference {
        val context = LocalContext.current
        val pickStorageLocation = storageLocationPicker(storagePreferences.baseStorageDirectory)

        return Preference.PreferenceItem.TextPreference(
            title = stringResource(MR.strings.pref_storage_location),
            subtitle = storageLocationText(storagePreferences.baseStorageDirectory),
            onClick = { pickStorageLocation.launchOrToast(context, null) },
        )
    }

    @Composable
    private fun getBackupAndRestoreGroup(backupPreferences: BackupPreferences): Preference.PreferenceGroup {
        val context = LocalContext.current
        val navigator = LocalNavigator.current
        val scope = rememberCoroutineScope()

        val lastAutoBackup by backupPreferences.lastAutoBackupTimestamp.collectAsState()
        // TNK -->
        val uploadToGoogleDrive by backupPreferences.uploadToGoogleDrive.collectAsState()
        val uploadToWebDav by backupPreferences.uploadToWebDav.collectAsState()
        val webDavUrl by backupPreferences.webDavUrl.collectAsState()
        // TNK <--

        val chooseBackup = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) {
            if (it == null) {
                context.toast(MR.strings.file_null_uri_error)
                return@rememberLauncherForActivityResult
            }

            try {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (e: SecurityException) {
                logcat(LogPriority.ERROR, e)
            }

            navigator.push(RestoreBackupRoute(it.toString()))
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.label_backup),
            preferenceItems = listOf(
                // Manual actions
                Preference.PreferenceItem.CustomPreference(
                    title = stringResource(restorePreferenceKeyString),
                ) {
                    BasePreferenceWidget(
                        subcomponent = {
                            MultiChoiceSegmentedButtonRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(intrinsicSize = IntrinsicSize.Min)
                                    .padding(horizontal = PrefsHorizontalPadding),
                            ) {
                                SegmentedButton(
                                    modifier = Modifier.fillMaxHeight(),
                                    checked = false,
                                    onCheckedChange = { navigator.push(CreateBackupRoute) },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                                ) {
                                    Text(stringResource(MR.strings.pref_create_backup))
                                }
                                SegmentedButton(
                                    modifier = Modifier.fillMaxHeight(),
                                    checked = false,
                                    onCheckedChange = {
                                        scope.launch {
                                            if (!BackupRestoreWorker.isRunning(context.workManager)) {
                                                if (DeviceUtil.isMiui && DeviceUtil.isMiuiOptimizationDisabled()) {
                                                    context.toast(MR.strings.restore_miui_warning)
                                                }
                                                chooseBackup.launchOrToast(context, arrayOf("*/*"))
                                            } else {
                                                context.toast(MR.strings.restore_in_progress)
                                            }
                                        }
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                                ) {
                                    Text(stringResource(MR.strings.pref_restore_backup))
                                }
                            }
                        },
                    )
                },

                // Automatic backups
                Preference.PreferenceItem.ListPreference(
                    preference = backupPreferences.backupInterval,
                    entries = mapOf(
                        0 to stringResource(MR.strings.off),
                        // TNK -->
                        3 to stringResource(SYMR.strings.update_3hour),
                        // TNK <--
                        6 to stringResource(MR.strings.update_6hour),
                        12 to stringResource(MR.strings.update_12hour),
                        24 to stringResource(MR.strings.update_24hour),
                        48 to stringResource(MR.strings.update_48hour),
                        168 to stringResource(MR.strings.update_weekly),
                    ),
                    title = stringResource(MR.strings.pref_backup_interval),
                    onValueChanged = {
                        BackupCreateWorker.setupTask(context, it)
                        true
                    },
                ),
                // TNK -->
                Preference.PreferenceItem.SliderPreference(
                    tanukiyomi = true,
                    preference = backupPreferences.numberOfAutoBackups,
                    valueRange = BackupCreator.MIN_AUTO_BACKUPS..BackupCreator.MAX_AUTO_BACKUPS,
                    title = stringResource(TNKMR.strings.pref_number_of_auto_backups),
                ),
                // TNK <--
                Preference.PreferenceItem.InfoPreference(
                    stringResource(MR.strings.backup_info) + "\n\n" +
                        stringResource(MR.strings.last_auto_backup_info, relativeTimeSpanString(lastAutoBackup)),
                ),
                // TNK -->
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = backupPreferences.uploadToGoogleDrive,
                    title = stringResource(TNKMR.strings.pref_backup_upload_google_drive),
                    subtitle = stringResource(TNKMR.strings.pref_backup_upload_google_drive_summary),
                ),
                Preference.PreferenceItem.TextPreference(
                    tanukiyomi = true,
                    title = stringResource(TNKMR.strings.pref_backup_google_drive_sign_in),
                    visible = uploadToGoogleDrive,
                    onClick = {
                        try {
                            context.startActivityOrToast(context.appGraph.googleDriveService.getSignInIntent())
                        } catch (e: Exception) {
                            logcat(LogPriority.ERROR, e)
                            context.toast(e.message)
                        }
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = backupPreferences.uploadToWebDav,
                    title = stringResource(TNKMR.strings.pref_backup_upload_webdav),
                    subtitle = stringResource(TNKMR.strings.pref_backup_upload_webdav_summary),
                ),
                *webDavServerItems(backupPreferences, detailsVisible = uploadToWebDav || webDavUrl.isNotBlank()).toTypedArray(),
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = backupPreferences.syncChaptersToWebDav,
                    title = stringResource(TNKMR.strings.pref_webdav_sync_chapters),
                    subtitle = stringResource(TNKMR.strings.pref_webdav_sync_chapters_summary),
                    visible = webDavUrl.isNotBlank(),
                    onValueChanged = { enabled ->
                        // Uploads what was downloaded before the switch, on top of each new download
                        if (enabled) WebDavChapterSyncWorker.enqueue(context)
                        true
                    },
                ),
                Preference.PreferenceItem.CustomPreference(
                    tanukiyomi = true,
                    title = stringResource(TNKMR.strings.action_webdav_restore),
                ) {
                    if (webDavUrl.isNotBlank()) WebDavRestoreItem()
                },
                Preference.PreferenceItem.CustomPreference(
                    tanukiyomi = true,
                    title = stringResource(TNKMR.strings.action_google_drive_backups),
                ) {
                    if (uploadToGoogleDrive) GoogleDriveBackupsItem()
                },
                Preference.PreferenceItem.TextPreference(
                    tanukiyomi = true,
                    title = stringResource(TNKMR.strings.action_backup_upload_now),
                    visible = uploadToGoogleDrive || uploadToWebDav,
                    onClick = { BackupCreateWorker.uploadNow(context) },
                ),
                // TNK <--
            ),
        )
    }

    // TNK -->

    /** Lists the backups in the app's Drive folder, to restore or delete one. */
    @Composable
    private fun GoogleDriveBackupsItem() {
        val context = LocalContext.current
        val navigator = LocalNavigator.current
        val scope = rememberCoroutineScope()
        val uploader = remember { context.appGraph.googleDriveBackupUploader }
        var backups by remember { mutableStateOf<List<DriveFile>?>(null) }
        var toDelete by remember { mutableStateOf<DriveFile?>(null) }
        var isBusy by remember { mutableStateOf(false) }

        fun runOrToast(block: suspend () -> Unit) {
            if (isBusy) return
            scope.launch {
                isBusy = true
                try {
                    block()
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    logcat(LogPriority.ERROR, e)
                    context.toast(e.message)
                } finally {
                    isBusy = false
                }
            }
        }

        TextPreferenceWidget(
            title = stringResource(TNKMR.strings.action_google_drive_backups),
            subtitle = stringResource(TNKMR.strings.action_google_drive_backups_summary),
            onPreferenceClick = {
                runOrToast {
                    val found = uploader.listBackups()
                    if (found.isEmpty()) context.toast(TNKMR.strings.google_drive_no_backups) else backups = found
                }
            },
        )

        toDelete?.let { backup ->
            AlertDialog(
                onDismissRequest = { toDelete = null },
                title = { Text(text = backup.name) },
                text = { Text(text = stringResource(TNKMR.strings.google_drive_delete_backup_confirm)) },
                confirmButton = {
                    TextButton(
                        enabled = !isBusy,
                        onClick = {
                            runOrToast {
                                uploader.delete(backup)
                                toDelete = null
                                backups = backups?.minus(backup)
                            }
                        },
                    ) {
                        Text(text = stringResource(MR.strings.action_delete))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { toDelete = null }) { Text(text = stringResource(MR.strings.action_cancel)) }
                },
            )
        }

        val files = backups ?: return
        AlertDialog(
            onDismissRequest = { if (!isBusy) backups = null },
            title = { Text(text = stringResource(TNKMR.strings.action_google_drive_backups)) },
            text = {
                LazyColumn {
                    items(files, key = { it.id }) { backup ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = backup.name,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !isBusy) {
                                        runOrToast {
                                            if (BackupRestoreWorker.isRunning(context.workManager)) {
                                                context.toast(MR.strings.restore_in_progress)
                                                return@runOrToast
                                            }
                                            val file = uploader.download(backup)
                                            backups = null
                                            navigator.push(RestoreBackupRoute(file.toUri().toString()))
                                        }
                                    }
                                    .padding(vertical = 12.dp),
                            )
                            IconButton(enabled = !isBusy, onClick = { toDelete = backup }) {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.Delete,
                                    contentDescription = stringResource(MR.strings.action_delete),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(enabled = !isBusy, onClick = { backups = null }) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            },
        )
    }

    /** The WebDAV server that backups, chapter syncing and library sync share. */
    @Composable
    private fun webDavServerItems(
        backupPreferences: BackupPreferences,
        detailsVisible: Boolean,
    ): List<Preference.PreferenceItem<out Any, out Any>> {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        return listOf(
            Preference.PreferenceItem.EditTextPreference(
                tanukiyomi = true,
                preference = backupPreferences.webDavUrl,
                title = stringResource(TNKMR.strings.pref_webdav_url),
                allowBlank = true,
            ),
            Preference.PreferenceItem.EditTextPreference(
                tanukiyomi = true,
                preference = backupPreferences.webDavUsername,
                title = stringResource(TNKMR.strings.pref_webdav_username),
                visible = detailsVisible,
                allowBlank = true,
            ),
            Preference.PreferenceItem.CustomPreference(
                tanukiyomi = true,
                title = stringResource(TNKMR.strings.pref_webdav_password),
            ) {
                if (detailsVisible) {
                    val passwordStore = remember { context.appGraph.webDavPasswordStore }
                    val storedPassword by backupPreferences.webDavPassword.collectAsState()
                    // The Keystore is a service of its own, so it's called off the main thread
                    val password by produceState("", storedPassword) {
                        value = withContext(Dispatchers.IO) { passwordStore.get() }
                    }
                    EditTextPreferenceWidget(
                        title = stringResource(TNKMR.strings.pref_webdav_password),
                        subtitle = if (password.isEmpty()) null else "••••••••",
                        icon = null,
                        value = password,
                        secure = true,
                        allowBlank = true,
                        onConfirm = {
                            scope.launch(Dispatchers.IO) { passwordStore.set(it) }
                            true
                        },
                    )
                }
            },
            Preference.PreferenceItem.EditTextPreference(
                tanukiyomi = true,
                preference = backupPreferences.webDavFolder,
                title = stringResource(TNKMR.strings.pref_webdav_folder),
                visible = detailsVisible,
                allowBlank = true,
            ),
            Preference.PreferenceItem.TextPreference(
                tanukiyomi = true,
                title = stringResource(TNKMR.strings.action_webdav_test_connection),
                visible = detailsVisible,
                onClick = {
                    scope.launch {
                        try {
                            context.appGraph.webDavBackupClient.testConnection()
                            context.toast(TNKMR.strings.webdav_connection_ok)
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            context.toast(e.message)
                        }
                    }
                },
            ),
        )
    }

    @Composable
    private fun WebDavRestoreItem() {
        val context = LocalContext.current
        val navigator = LocalNavigator.current
        val scope = rememberCoroutineScope()
        val webDavBackupClient = remember { context.appGraph.webDavBackupClient }
        var backups by remember { mutableStateOf<List<String>?>(null) }
        var isBusy by remember { mutableStateOf(false) }

        fun runOrToast(block: suspend () -> Unit) {
            if (isBusy) return
            scope.launch {
                isBusy = true
                try {
                    block()
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    logcat(LogPriority.ERROR, e)
                    context.toast(e.message)
                } finally {
                    isBusy = false
                }
            }
        }

        TextPreferenceWidget(
            title = stringResource(TNKMR.strings.action_webdav_restore),
            onPreferenceClick = {
                runOrToast {
                    if (BackupRestoreWorker.isRunning(context.workManager)) {
                        context.toast(MR.strings.restore_in_progress)
                        return@runOrToast
                    }
                    val found = webDavBackupClient.listBackups()
                    if (found.isEmpty()) {
                        context.toast(TNKMR.strings.webdav_no_backups)
                    } else {
                        backups = found
                    }
                }
            },
        )

        val names = backups ?: return
        AlertDialog(
            onDismissRequest = { if (!isBusy) backups = null },
            title = { Text(stringResource(TNKMR.strings.action_webdav_restore)) },
            text = {
                LazyColumn {
                    items(names) { name ->
                        Text(
                            text = name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isBusy) {
                                    runOrToast {
                                        val file = webDavBackupClient.download(name)
                                        backups = null
                                        navigator.push(RestoreBackupRoute(file.toUri().toString()))
                                    }
                                }
                                .padding(vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(enabled = !isBusy, onClick = { backups = null }) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            },
        )
    }
    // TNK <--

    @Composable
    private fun getDataGroup(): Preference.PreferenceGroup {
        val context = LocalContext.current
        val libraryPreferences = remember { context.appGraph.libraryPreferences }

        val chapterCache = remember { context.appGraph.chapterCache }
        var cacheReadableSizeSema by remember { mutableIntStateOf(0) }
        val cacheReadableSize by produceState("", cacheReadableSizeSema) {
            value = chapterCache.readableSize()
        }

        // SY -->
        val pagePreviewCache = remember { context.appGraph.pagePreviewCache }
        var pagePreviewReadableSizeSema by remember { mutableIntStateOf(0) }
        val pagePreviewReadableSize by produceState("", pagePreviewReadableSizeSema) {
            value = pagePreviewCache.readableSize()
        }
        // SY <--

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_storage_usage),
            preferenceItems = listOf(
                Preference.PreferenceItem.CustomPreference(
                    title = stringResource(MR.strings.pref_storage_usage),
                ) {
                    BasePreferenceWidget(
                        subcomponent = {
                            StorageInfo(
                                modifier = Modifier.padding(horizontal = PrefsHorizontalPadding),
                            )
                        },
                    )
                },

                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.pref_clear_chapter_cache),
                    subtitle = stringResource(MR.strings.used_cache, cacheReadableSize),
                    onClick = {
                        // Finishes even if the screen is left while it runs
                        /* SY --> */ context.appGraph.appScope.launch(Dispatchers.Main) /* SY <-- */ {
                            try {
                                val deletedFiles = chapterCache.clear()
                                context.toast(
                                    context.pluralStringResource(MR.plurals.cache_deleted, deletedFiles, deletedFiles),
                                )
                                cacheReadableSizeSema++
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                logcat(LogPriority.ERROR, e)
                                context.toast(MR.strings.cache_delete_error)
                            }
                        }
                    },
                ),
                // SY -->
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(SYMR.strings.pref_clear_page_preview_cache),
                    subtitle = stringResource(MR.strings.used_cache, pagePreviewReadableSize),
                    onClick = {
                        // Finishes even if the screen is left while it runs
                        context.appGraph.appScope.launch(Dispatchers.Main) {
                            try {
                                val deletedFiles = pagePreviewCache.clear()
                                context.toast(
                                    context.pluralStringResource(MR.plurals.cache_deleted, deletedFiles, deletedFiles),
                                )
                                pagePreviewReadableSizeSema++
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                logcat(LogPriority.ERROR, e)
                                context.toast(MR.strings.cache_delete_error)
                            }
                        }
                    },
                ),
                // SY <--
                Preference.PreferenceItem.SwitchPreference(
                    preference = libraryPreferences.autoClearChapterCache,
                    title = stringResource(MR.strings.pref_auto_clear_chapter_cache),
                ),
            ),
        )
    }

    @Composable
    private fun getExportGroup(): Preference.PreferenceGroup {
        var showDialog by remember { mutableStateOf(false) }
        var exportOptions by remember {
            mutableStateOf(
                ExportOptions(
                    includeTitle = true,
                    includeAuthor = true,
                    includeArtist = true,
                ),
            )
        }

        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val getFavorites = remember { context.appGraph.getFavorites }
        var favorites by remember { mutableStateOf<List<Manga>>(emptyList()) }
        LaunchedEffect(Unit) {
            favorites = getFavorites.await()
        }

        val saveFileLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("text/csv"),
        ) { uri ->
            uri?.let {
                scope.launch {
                    LibraryExporter.exportToCsv(
                        context = context,
                        uri = it,
                        favorites = favorites,
                        options = exportOptions,
                        onExportComplete = {
                            scope.launch(Dispatchers.Main) {
                                context.toast(MR.strings.library_exported)
                            }
                        },
                    )
                }
            }
        }

        if (showDialog) {
            ColumnSelectionDialog(
                options = exportOptions,
                onConfirm = { options ->
                    exportOptions = options
                    saveFileLauncher.launchOrToast(context, "mihon_library.csv")
                },
                onDismissRequest = { showDialog = false },
            )
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.export),
            preferenceItems = listOf(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.library_list),
                    onClick = { showDialog = true },
                ),
            ),
        )
    }

    @Composable
    private fun ColumnSelectionDialog(
        options: ExportOptions,
        onConfirm: (ExportOptions) -> Unit,
        onDismissRequest: () -> Unit,
    ) {
        var titleSelected by remember { mutableStateOf(options.includeTitle) }
        var authorSelected by remember { mutableStateOf(options.includeAuthor) }
        var artistSelected by remember { mutableStateOf(options.includeArtist) }

        AlertDialog(
            onDismissRequest = onDismissRequest,
            title = {
                Text(text = stringResource(MR.strings.migration_dialog_what_to_include))
            },
            text = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = titleSelected,
                            onCheckedChange = { checked ->
                                titleSelected = checked
                                if (!checked) {
                                    authorSelected = false
                                    artistSelected = false
                                }
                            },
                        )
                        Text(text = stringResource(MR.strings.title))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = authorSelected,
                            onCheckedChange = { authorSelected = it },
                            enabled = titleSelected,
                        )
                        Text(text = stringResource(MR.strings.author))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = artistSelected,
                            onCheckedChange = { artistSelected = it },
                            enabled = titleSelected,
                        )
                        Text(text = stringResource(MR.strings.artist))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onConfirm(
                            ExportOptions(
                                includeTitle = titleSelected,
                                includeAuthor = authorSelected,
                                includeArtist = artistSelected,
                            ),
                        )
                        onDismissRequest()
                    },
                ) {
                    Text(text = stringResource(MR.strings.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissRequest) {
                    Text(text = stringResource(MR.strings.action_cancel))
                }
            },
        )
    }

    // SY -->
    @Composable
    private fun getSyncPreferences(syncPreferences: SyncPreferences, syncService: Int): List<Preference> {
        return listOf(
            Preference.PreferenceGroup(
                title = stringResource(SYMR.strings.pref_sync_service_category),
                preferenceItems = listOf(
                    Preference.PreferenceItem.ListPreference(
                        preference = syncPreferences.syncService,
                        title = stringResource(SYMR.strings.pref_sync_service),
                        entries = mapOf(
                            SyncManager.SyncService.NONE.value to stringResource(MR.strings.off),
                            SyncManager.SyncService.SYNCYOMI.value to stringResource(SYMR.strings.syncyomi),
                            SyncManager.SyncService.GOOGLE_DRIVE.value to stringResource(SYMR.strings.google_drive),
                            // TNK -->
                            SyncManager.SyncService.WEBDAV.value to stringResource(TNKMR.strings.sync_webdav_service),
                            // TNK <--
                        ),
                        onValueChanged = { true },
                    ),
                ),
            ),
        ) + getSyncServicePreferences(syncPreferences, syncService)
    }

    @Composable
    private fun getSyncServicePreferences(syncPreferences: SyncPreferences, syncService: Int): List<Preference> {
        val syncServiceType = SyncManager.SyncService.fromInt(syncService)

        val basePreferences = getBasePreferences(syncServiceType, syncPreferences)

        return if (syncServiceType != SyncManager.SyncService.NONE) {
            basePreferences + getAdditionalPreferences(syncPreferences)
        } else {
            basePreferences
        }
    }

    @Composable
    private fun getBasePreferences(
        syncServiceType: SyncManager.SyncService,
        syncPreferences: SyncPreferences,
    ): List<Preference> {
        val navigator = LocalNavigator.current
        val preferences = when (syncServiceType) {
            SyncManager.SyncService.NONE -> emptyList()
            SyncManager.SyncService.SYNCYOMI -> getSelfHostPreferences(syncPreferences)
            SyncManager.SyncService.GOOGLE_DRIVE -> getGoogleDrivePreferences()
            // TNK -->
            SyncManager.SyncService.WEBDAV -> getWebDavSyncPreferences(syncPreferences)
            // TNK <--
        }

        return if (syncServiceType != SyncManager.SyncService.NONE) {
            preferences + Preference.PreferenceItem.TextPreference(
                title = stringResource(SYMR.strings.pref_choose_what_to_sync),
                onClick = {
                    navigator.push(SyncSettingsSelectorRoute)
                },
            )
        } else {
            preferences
        }
    }

    @Composable
    private fun getAdditionalPreferences(syncPreferences: SyncPreferences): List<Preference> {
        return listOf(getSyncNowPref(), getAutomaticSyncGroup(syncPreferences))
    }

    @Composable
    private fun getGoogleDrivePreferences(): List<Preference> {
        val context = LocalContext.current
        val googleDriveSync = context.appGraph.googleDriveService
        return listOf(
            Preference.PreferenceItem.TextPreference(
                title = stringResource(SYMR.strings.pref_google_drive_sign_in),
                onClick = {
                    try {
                        context.startActivityOrToast(googleDriveSync.getSignInIntent())
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e)
                        context.toast(e.message)
                    }
                },
            ),
            getGoogleDrivePurge(),
        )
    }

    @Composable
    private fun getGoogleDrivePurge(): Preference.PreferenceItem.TextPreference {
        val scope = rememberCoroutineScope()
        val context = LocalContext.current
        val googleDriveSync = remember { GoogleDriveSyncService(context, context.appGraph.json, context.appGraph.syncPreferences, ProtoBuf) }
        var showPurgeDialog by remember { mutableStateOf(false) }

        if (showPurgeDialog) {
            PurgeConfirmationDialog(
                onConfirm = {
                    showPurgeDialog = false
                    scope.launch {
                        val result = googleDriveSync.deleteSyncDataFromGoogleDrive()
                        when (result) {
                            GoogleDriveSyncService.DeleteSyncDataStatus.NOT_INITIALIZED -> context.toast(
                                SYMR.strings.google_drive_not_signed_in,
                                duration = 5000,
                            )
                            GoogleDriveSyncService.DeleteSyncDataStatus.NO_FILES -> context.toast(
                                SYMR.strings.google_drive_sync_data_not_found,
                                duration = 5000,
                            )
                            GoogleDriveSyncService.DeleteSyncDataStatus.SUCCESS -> context.toast(
                                SYMR.strings.google_drive_sync_data_purged,
                                duration = 5000,
                            )
                            GoogleDriveSyncService.DeleteSyncDataStatus.ERROR -> context.toast(
                                SYMR.strings.google_drive_sync_data_purge_error,
                                duration = 10000,
                            )
                        }
                    }
                },
                onDismissRequest = { showPurgeDialog = false },
            )
        }

        return Preference.PreferenceItem.TextPreference(
            title = stringResource(SYMR.strings.pref_google_drive_purge_sync_data),
            onClick = { showPurgeDialog = true },
        )
    }

    // TNK -->
    @Composable
    private fun getWebDavSyncPreferences(syncPreferences: SyncPreferences): List<Preference> {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val backupPreferences = remember { context.appGraph.backupPreferences }
        var showPurgeDialog by remember { mutableStateOf(false) }

        if (showPurgeDialog) {
            PurgeConfirmationDialog(
                message = stringResource(TNKMR.strings.sync_webdav_purge_confirmation),
                onConfirm = {
                    showPurgeDialog = false
                    scope.launch {
                        try {
                            val deleted = deleteWebDavSyncFile(context.appGraph.webDavBackupClient, backupPreferences, syncPreferences)
                            context.toast(if (deleted) TNKMR.strings.sync_webdav_purged else TNKMR.strings.sync_webdav_not_found)
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            context.toast(e.notificationMessage(context))
                        }
                    }
                },
                onDismissRequest = { showPurgeDialog = false },
            )
        }

        return listOf(
            Preference.PreferenceItem.InfoPreference(stringResource(TNKMR.strings.sync_webdav_shared_settings)),
            *webDavServerItems(backupPreferences, detailsVisible = true).toTypedArray(),
            Preference.PreferenceItem.TextPreference(
                tanukiyomi = true,
                title = stringResource(TNKMR.strings.sync_webdav_purge),
                onClick = { showPurgeDialog = true },
            ),
        )
    }
    // TNK <--

    @Composable
    private fun PurgeConfirmationDialog(
        // TNK -->
        message: String = stringResource(SYMR.strings.pref_purge_confirmation_message),
        // TNK <--
        onConfirm: () -> Unit,
        onDismissRequest: () -> Unit,
    ) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            title = { Text(text = stringResource(SYMR.strings.pref_purge_confirmation_title)) },
            text = { Text(text = /* TNK --> */ message /* TNK <-- */) },
            dismissButton = {
                TextButton(onClick = onDismissRequest) {
                    Text(text = stringResource(MR.strings.action_cancel))
                }
            },
            confirmButton = {
                TextButton(onClick = onConfirm) {
                    Text(text = stringResource(MR.strings.action_ok))
                }
            },
        )
    }

    @Composable
    private fun getSelfHostPreferences(syncPreferences: SyncPreferences): List<Preference> {
        val scope = rememberCoroutineScope()
        val extraHeadersEnabled by syncPreferences.clientExtraHeadersEnabled.collectAsState()

        val qrScanLauncher = rememberLauncherForActivityResult(ScanContract()) {
            if (it.contents != null && it.contents.isNotEmpty()) {
                syncPreferences.clientAPIKey.set(it.contents.trim())
            }
        }
        val context = LocalContext.current
        val scanOptions = remember {
            ScanOptions().apply {
                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                setOrientationLocked(false)
                setPrompt(SYMR.strings.scan_qr_code.getString(context))
                addExtra(Intents.Scan.SCAN_TYPE, Intents.Scan.MIXED_SCAN)
            }
        }

        return listOf(
            Preference.PreferenceItem.EditTextPreference(
                title = stringResource(SYMR.strings.pref_sync_host),
                subtitle = stringResource(SYMR.strings.pref_sync_host_summ),
                preference = syncPreferences.clientHost,
                onValueChanged = { newValue ->
                    scope.launch {
                        // Trim spaces at the beginning and end, then remove trailing slash if present
                        val trimmedValue = newValue.trim()
                        val modifiedValue = trimmedValue.trimEnd { it == '/' }
                        syncPreferences.clientHost.set(modifiedValue)
                    }
                    true
                },
            ),
            Preference.PreferenceItem.CustomPreference(
                title = stringResource(SYMR.strings.pref_sync_api_key),
            ) {
                val values by syncPreferences.clientAPIKey.collectAsState()
                EditTextPreferenceWidget(
                    title = stringResource(SYMR.strings.pref_sync_api_key),
                    subtitle = stringResource(SYMR.strings.pref_sync_api_key_summ),
                    onConfirm = {
                        syncPreferences.clientAPIKey.set(it.trim())
                        true
                    },
                    icon = null,
                    value = values,
                    widget = {
                        IconButton(
                            onClick = { qrScanLauncher.launch(scanOptions) },
                            modifier = Modifier.padding(start = TrailingWidgetBuffer),
                        ) {
                            Icon(
                                SYMaterialSymbols.Rounded.QrCodeScanner,
                                contentDescription = stringResource(SYMR.strings.scan_qr_code),
                            )
                        }
                    },
                )
            },
            Preference.PreferenceItem.SwitchPreference(
                preference = syncPreferences.clientExtraHeadersEnabled,
                title = stringResource(SYMR.strings.pref_sync_use_extra_headers),
            ),
            Preference.PreferenceItem.EditTextPreference(
                title = stringResource(SYMR.strings.pref_sync_extra_headers),
                subtitle = stringResource(SYMR.strings.pref_sync_extra_headers_summ),
                preference = syncPreferences.clientExtraHeaders,
                visible = extraHeadersEnabled,
            ),
        )
    }

    @Composable
    private fun getSyncNowPref(): Preference.PreferenceGroup {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        return Preference.PreferenceGroup(
            title = stringResource(SYMR.strings.pref_sync_now_group_title),
            preferenceItems = listOf(
                getSyncOptionsPref(),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(SYMR.strings.pref_sync_now),
                    subtitle = stringResource(SYMR.strings.pref_sync_now_subtitle),
                    onClick = {
                        scope.launch {
                            if (!SyncDataJob.isRunning(context)) {
                                SyncDataJob.startNow(context, manual = true)
                            } else {
                                context.toast(SYMR.strings.sync_in_progress)
                            }
                        }
                    },
                ),
            ),
        )
    }

    @Composable
    private fun getSyncOptionsPref(): Preference.PreferenceItem.TextPreference {
        val navigator = LocalNavigator.current
        return Preference.PreferenceItem.TextPreference(
            title = stringResource(SYMR.strings.pref_sync_options),
            subtitle = stringResource(SYMR.strings.pref_sync_options_summ),
            onClick = { navigator.push(SyncTriggerOptionsRoute) },
        )
    }

    @Composable
    private fun getAutomaticSyncGroup(syncPreferences: SyncPreferences): Preference.PreferenceGroup {
        val context = LocalContext.current
        val syncIntervalPref = syncPreferences.syncInterval
        val lastSync by syncPreferences.lastSyncTimestamp.collectAsState()

        return Preference.PreferenceGroup(
            title = stringResource(SYMR.strings.pref_sync_automatic_category),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = syncIntervalPref,
                    title = stringResource(SYMR.strings.pref_sync_interval),
                    entries = mapOf(
                        0 to stringResource(MR.strings.off),
                        30 to stringResource(SYMR.strings.update_30min),
                        60 to stringResource(SYMR.strings.update_1hour),
                        180 to stringResource(SYMR.strings.update_3hour),
                        360 to stringResource(MR.strings.update_6hour),
                        720 to stringResource(MR.strings.update_12hour),
                        1440 to stringResource(MR.strings.update_24hour),
                        2880 to stringResource(MR.strings.update_48hour),
                        10080 to stringResource(MR.strings.update_weekly),
                    ),
                    onValueChanged = {
                        SyncDataJob.setupTask(context, it)
                        true
                    },
                ),
                Preference.PreferenceItem.InfoPreference(
                    stringResource(SYMR.strings.last_synchronization, relativeTimeSpanString(lastSync)),
                ),
            ),
        )
    }
    // SY <--
}
