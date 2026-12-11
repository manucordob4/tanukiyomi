package tachiyomi.domain.storage.service

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.storage.FolderProvider

@Inject
@SingleIn(AppScope::class)
class StoragePreferences(
    folderProvider: FolderProvider,
    preferenceStore: PreferenceStore,
) {

    val baseStorageDirectory: Preference<String> = preferenceStore.getString(
        Preference.appStateKey("storage_dir"),
        folderProvider.path(),
    )

    // TNK -->

    /** The folder the Files tab opens on; empty for the local source folder. */
    val filesDirectory: Preference<String> = preferenceStore.getString(Preference.appStateKey("files_directory"), "")

    /** The WebDAV and SMB shares the Files tab reads, as JSON with the password encrypted; empty for none. */
    val filesWebDav: Preference<String> = preferenceStore.getString(Preference.appStateKey("files_webdav"), "")
    val filesSmb: Preference<String> = preferenceStore.getString(Preference.appStateKey("files_smb"), "")
    // TNK <--
}
