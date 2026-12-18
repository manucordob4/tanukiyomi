package eu.kanade.presentation.more.settings.screen.about

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.ExpressiveAppBar
import eu.kanade.presentation.more.LogoHeader
import eu.kanade.presentation.more.guide.FeatureGuideDialog
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.more.settings.widget.preferenceSegment
import eu.kanade.presentation.util.rememberIs24HourSystem
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.util.lang.toDateTimestampString
import eu.kanade.tachiyomi.util.system.copyToClipboard
import eu.kanade.tachiyomi.util.system.isPreviewBuildType
import eu.kanade.tachiyomi.util.system.toast
import exh.syDebugVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import logcat.LogPriority
import mihon.app.di.appGraph
import mihon.core.navigation.LocalBackButtonVisibility
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.NewUpdateRoute
import mihon.core.navigation.OpenSourceLicensesRoute
import mihon.icons.simpleicons.Github
import mihon.icons.simpleicons.SimpleIcons
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.release.interactor.GetApplicationRelease
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.LinkIcon
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.ReadableWidth
import tachiyomi.presentation.core.util.plus
import java.util.Locale
import kotlin.time.Instant

@Composable
fun AboutScreen() {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val backVisibility = LocalBackButtonVisibility.current
    val navigator = LocalNavigator.current
    var isCheckingUpdates by remember { mutableStateOf(false) }
    val crashLogUtil = remember { context.appGraph.crashLogUtil }
    val is24HourSystem = rememberIs24HourSystem()

    // SY -->
    var showWhatsNewDialog by remember { mutableStateOf(false) }
    // SY <--
    // TNK -->
    var showFeatureGuide by remember { mutableStateOf(false) }
    // TNK <--

    Scaffold(
        // TNK -->
        topBarScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(),
        // TNK <--
        topBar = { scrollBehavior ->
            /* TNK --> */ ExpressiveAppBar /* TNK <-- */(
                title = stringResource(MR.strings.pref_category_about),
                navigateUp = {
                    navigator.pop()
                    Unit
                }.takeIf { backVisibility },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        // TNK -->
        val showUpdater = BuildConfig.INCLUDE_UPDATER
        val showWhatsNew = !BuildConfig.DEBUG
        val rowCount = 4 + (if (showUpdater) 1 else 0) + (if (showWhatsNew) 1 else 0)
        // TNK <--
        // TNK -->
        ReadableWidth { readablePadding ->
            // TNK <--
            ScrollbarLazyColumn(
                contentPadding = contentPadding /* TNK --> */ + readablePadding /* TNK <-- */,
            ) {
                item {
                    LogoHeader(
                        iconPadding = PaddingValues(/* TNK --> */ top = 32.dp, bottom = 24.dp /* TNK <-- */),
                    )
                }

                item {
                    TextPreferenceWidget(
                        // TNK -->
                        modifier = Modifier.preferenceSegment(0, rowCount),
                        // TNK <--
                        title = stringResource(MR.strings.version),
                        // Keyed on the system 12/24h setting, which can change while the app is backgrounded.
                        // Date/time prefs only change in Appearance, which recreates this screen on return.
                        subtitle = remember(is24HourSystem) {
                            getVersionName(buildTime = getFormattedBuildTime(context))
                        },
                        onPreferenceClick = {
                            val deviceInfo = crashLogUtil.getDebugInfo()
                            context.copyToClipboard("Debug information", deviceInfo)
                        },
                    )
                }

                if (/* SY --> */ /* TNK --> */ showUpdater /* TNK <-- */ /* SY <-- */) {
                    item {
                        TextPreferenceWidget(
                            // TNK -->
                            modifier = Modifier.preferenceSegment(1, rowCount),
                            // TNK <--
                            title = stringResource(MR.strings.check_for_updates),
                            widget = {
                                AnimatedVisibility(visible = isCheckingUpdates) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 3.dp,
                                    )
                                }
                            },
                            onPreferenceClick = {
                                if (!isCheckingUpdates) {
                                    scope.launch {
                                        isCheckingUpdates = true

                                        checkVersion(
                                            context = context,
                                            onAvailableUpdate = { result ->
                                                val updateRoute = NewUpdateRoute(
                                                    versionName = result.release.version,
                                                    changelogInfo = result.release.info,
                                                    releaseLink = result.release.releaseLink,
                                                    downloadLink = /* SY --> */ result.release.getDownloadLink() /* SY <-- */,
                                                    // TNK -->
                                                    downloadSha256 = result.release.getDownloadSha256(),
                                                    // TNK <--
                                                )
                                                navigator.push(updateRoute)
                                            },
                                            onFinish = {
                                                isCheckingUpdates = false
                                            },
                                        )
                                    }
                                }
                            },
                        )
                    }
                }

                if (/* TNK --> */ showWhatsNew /* TNK <-- */) {
                    item {
                        TextPreferenceWidget(
                            // TNK -->
                            modifier = Modifier.preferenceSegment(if (showUpdater) 2 else 1, rowCount),
                            // TNK <--
                            title = stringResource(MR.strings.whats_new),
                            // SY -->
                            onPreferenceClick = { showWhatsNewDialog = true },
                            // SY <--
                        )
                    }
                }

                // TNK -->
                item {
                    TextPreferenceWidget(
                        modifier = Modifier.preferenceSegment(rowCount - 3, rowCount),
                        title = stringResource(TNKMR.strings.guide_title),
                        onPreferenceClick = { showFeatureGuide = true },
                    )
                }
                // TNK <--

                // SY -->
                // item {
                //     TextPreferenceWidget(
                //         title = stringResource(MR.strings.help_translate),
                //         onPreferenceClick = { uriHandler.openUri("https://mihon.app/docs/contribute#translation") },
                //     )
                // }
                // SY <--

                item {
                    TextPreferenceWidget(
                        // TNK -->
                        modifier = Modifier.preferenceSegment(rowCount - 2, rowCount),
                        // TNK <--
                        title = stringResource(MR.strings.licenses),
                        onPreferenceClick = { navigator.push(OpenSourceLicensesRoute) },
                    )
                }

                item {
                    TextPreferenceWidget(
                        // TNK -->
                        modifier = Modifier.preferenceSegment(rowCount - 1, rowCount),
                        // TNK <--
                        title = stringResource(MR.strings.privacy_policy),
                        onPreferenceClick = {
                            uriHandler.openUri(/* TNK --> */ "https://github.com/${BuildConfig.GITHUB_REPO}#privacy" /* TNK <-- */)
                        },
                    )
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        // TNK -->
                        // Mihon's website and social accounts aren't Tanukiyomi's, so only its repository is linked
                        // TNK <--
                        LinkIcon(
                            label = "GitHub",
                            icon = SimpleIcons.Github,
                            // TNK -->
                            url = "https://github.com/${BuildConfig.GITHUB_REPO}",
                            // TNK <--
                        )
                    }
                }
            }
            // TNK -->
        }
        // TNK <--
    }

    // SY -->
    if (showWhatsNewDialog) {
        WhatsNewDialog(onDismissRequest = { showWhatsNewDialog = false })
    }
    // SY <--
    // TNK -->
    if (showFeatureGuide) {
        FeatureGuideDialog(onDismissRequest = { showFeatureGuide = false })
    }
    // TNK <--
}

/**
 * Checks version and shows a user prompt if an update is available.
 */
private suspend fun checkVersion(
    context: Context,
    onAvailableUpdate: (GetApplicationRelease.Result.NewUpdate) -> Unit,
    onFinish: () -> Unit,
) {
    val updateChecker = context.appGraph.updateChecker
    withContext(Dispatchers.Main) {
        try {
            when (val result = updateChecker.checkForUpdate(forceCheck = true)) {
                is GetApplicationRelease.Result.NewUpdate -> {
                    onAvailableUpdate(result)
                }
                is GetApplicationRelease.Result.NoNewUpdate -> {
                    context.toast(MR.strings.update_check_no_new_updates)
                }
                is GetApplicationRelease.Result.OsTooOld -> {
                    context.toast(MR.strings.update_check_eol)
                }
            }
        } catch (e: Exception) {
            context.toast(e.message)
            logcat(LogPriority.ERROR, e)
        } finally {
            onFinish()
        }
    }
}

fun getVersionName(buildTime: String?): String {
    return when {
        BuildConfig.DEBUG -> {
            "Debug ${BuildConfig.COMMIT_SHA}".let {
                if (buildTime != null) {
                    "$it ($buildTime)"
                } else {
                    it
                }
            }
        }
        // SY -->
        isPreviewBuildType -> {
            "Preview r$syDebugVersion".let {
                if (buildTime != null) {
                    "$it (${BuildConfig.COMMIT_SHA}, $buildTime)"
                } else {
                    "$it (${BuildConfig.COMMIT_SHA})"
                }
            }
        }
        // SY <--
        else -> {
            /* SY --> */ "Stable ${BuildConfig.VERSION_NAME}" /* SY <-- */.let {
                if (buildTime != null) {
                    "$it ($buildTime)"
                } else {
                    it
                }
            }
        }
    }
}

internal fun getFormattedBuildTime(context: Context): String {
    return try {
        val uiPreferences = context.appGraph.uiPreferences
        Instant.parse(BuildConfig.BUILD_TIME)
            .toLocalDateTime(TimeZone.currentSystemDefault())
            .toDateTimestampString(
                UiPreferences.dateTimeFormat(
                    uiPreferences.dateFormat.get(),
                    uiPreferences.timeFormat.get(),
                    Locale.getDefault(),
                    DateFormat.is24HourFormat(context),
                ),
            )
    } catch (_: Exception) {
        BuildConfig.BUILD_TIME
    }
}
