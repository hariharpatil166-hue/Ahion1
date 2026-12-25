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

    val downloadsStorageDirectory: Preference<String> = preferenceStore.getString(
        Preference.appStateKey("downloads_storage_dir"),
        "",
    )

    val backupsStorageDirectory: Preference<String> = preferenceStore.getString(
        Preference.appStateKey("backups_storage_dir"),
        "",
    )
}
