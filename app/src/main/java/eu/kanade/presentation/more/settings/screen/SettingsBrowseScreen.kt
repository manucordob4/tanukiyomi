package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import eu.kanade.core.preference.asState
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.ui.browse.HiddenMangaRoute
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.authenticate
import kotlinx.serialization.Serializable
import mihon.app.di.appGraph
import mihon.core.navigation.ExtensionStoresRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.SavedSearchesRoute
import mihon.core.navigation.SourceCategoryRoute
import mihon.domain.extension.model.ContentWarning
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Serializable
data object SettingsBrowseScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.browse

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val navigator = LocalNavigator.current

        val sourcePreferences = remember { context.appGraph.sourcePreferences }
        val getExtensionStoreCountAsFlow = remember { context.appGraph.getExtensionStoreCountAsFlow }

        val reposCount by getExtensionStoreCountAsFlow().collectAsState(0)

        // SY -->
        val scope = rememberCoroutineScope()
        val uiPreferences = remember { context.appGraph.uiPreferences }
        val hideFeedTab by remember { uiPreferences.hideFeedTab.asState(scope) }
        // SY <--
        return listOf(
            // SY -->
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.label_sources),
                preferenceItems = listOf(
                    kotlin.run {
                        val count by sourcePreferences.sourcesTabCategories.collectAsState()
                        Preference.PreferenceItem.TextPreference(
                            title = stringResource(MR.strings.action_edit_categories),
                            subtitle = pluralStringResource(MR.plurals.num_categories, count.size, count.size),
                            onClick = {
                                navigator.push(SourceCategoryRoute)
                            },
                        )
                    },
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.sourcesTabCategoriesFilter,
                        title = stringResource(SYMR.strings.pref_source_source_filtering),
                        subtitle = stringResource(SYMR.strings.pref_source_source_filtering_summery),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.sourcesTabShowCategoryCounts,
                        title = stringResource(SYMR.strings.pref_source_category_counts),
                        subtitle = stringResource(SYMR.strings.pref_source_category_counts_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = uiPreferences.useNewSourceNavigation,
                        title = stringResource(SYMR.strings.pref_source_navigation),
                        subtitle = stringResource(SYMR.strings.pref_source_navigation_summery),
                    ),
                    // TNK -->
                    Preference.PreferenceItem.SwitchPreference(
                        tanukiyomi = true,
                        preference = sourcePreferences.relatedMangas,
                        title = stringResource(TNKMR.strings.pref_source_related_mangas),
                        subtitle = stringResource(TNKMR.strings.pref_source_related_mangas_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        tanukiyomi = true,
                        preference = uiPreferences.expandRelatedMangas,
                        title = stringResource(TNKMR.strings.pref_expand_related_mangas),
                        subtitle = stringResource(TNKMR.strings.pref_expand_related_mangas_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        tanukiyomi = true,
                        preference = sourcePreferences.openLatestByDefault,
                        title = stringResource(TNKMR.strings.pref_open_latest_by_default),
                        subtitle = stringResource(TNKMR.strings.pref_open_latest_by_default_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        tanukiyomi = true,
                        preference = sourcePreferences.hideLastUsedSource,
                        title = stringResource(TNKMR.strings.pref_hide_last_used_source),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        tanukiyomi = true,
                        preference = sourcePreferences.hideLocalSource,
                        title = stringResource(TNKMR.strings.pref_hide_local_source),
                    ),
                    // TNK <--
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.allowLocalSourceHiddenFolders,
                        title = stringResource(SYMR.strings.pref_local_source_hidden_folders),
                        subtitle = stringResource(SYMR.strings.pref_local_source_hidden_folders_summery),
                    ),
                    // TNK -->
                    Preference.PreferenceItem.SwitchPreference(
                        tanukiyomi = true,
                        preference = sourcePreferences.localSourcePreferFileNames,
                        title = stringResource(TNKMR.strings.pref_local_source_prefer_file_names),
                        subtitle = stringResource(TNKMR.strings.pref_local_source_prefer_file_names_summary),
                    ),
                    // TNK <--
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(SYMR.strings.feed),
                preferenceItems = listOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = uiPreferences.hideFeedTab,
                        title = stringResource(SYMR.strings.pref_hide_feed),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = uiPreferences.feedTabInFront,
                        title = stringResource(SYMR.strings.pref_feed_position),
                        subtitle = stringResource(SYMR.strings.pref_feed_position_summery),
                        visible = hideFeedTab.not(),
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(SYMR.strings.saved_searches_manage),
                        onClick = {
                            navigator.push(SavedSearchesRoute)
                        },
                    ),
                ),
            ),
            // SY <--
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.label_sources),
                preferenceItems = listOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.hideInLibraryItems,
                        title = stringResource(MR.strings.pref_hide_in_library_items),
                    ),
                    // TNK -->
                    Preference.PreferenceItem.SwitchPreference(
                        tanukiyomi = true,
                        preference = sourcePreferences.paceBrowseLoads,
                        title = stringResource(TNKMR.strings.pref_pace_browse_loads),
                        subtitle = stringResource(TNKMR.strings.pref_pace_browse_loads_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        tanukiyomi = true,
                        preference = sourcePreferences.globalSearchChapterInfo,
                        title = stringResource(TNKMR.strings.pref_global_search_chapter_info),
                        subtitle = stringResource(TNKMR.strings.pref_global_search_chapter_info_summary),
                    ),
                    Preference.PreferenceItem.TextPreference(
                        tanukiyomi = true,
                        title = stringResource(TNKMR.strings.label_hidden_series),
                        onClick = { navigator.push(HiddenMangaRoute) },
                    ),
                    // TNK <--
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.extensionStores),
                        subtitle = pluralStringResource(MR.plurals.num_repos, reposCount.toInt(), reposCount),
                        onClick = {
                            navigator.push(ExtensionStoresRoute)
                        },
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_category_extensions),
                preferenceItems = listOf(
                    // TNK -->
                    Preference.PreferenceItem.SwitchPreference(
                        tanukiyomi = true,
                        preference = sourcePreferences.notifyObsoleteExtensions,
                        title = stringResource(TNKMR.strings.pref_notify_obsolete_extensions),
                        subtitle = stringResource(TNKMR.strings.pref_notify_obsolete_extensions_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        tanukiyomi = true,
                        preference = sourcePreferences.autoUpdateExtensions,
                        title = stringResource(TNKMR.strings.pref_auto_update_extensions),
                        subtitle = stringResource(TNKMR.strings.pref_auto_update_extensions_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        tanukiyomi = true,
                        preference = sourcePreferences.hideExtensionUpdatesBadge,
                        title = stringResource(TNKMR.strings.pref_hide_extension_updates_badge),
                        subtitle = stringResource(TNKMR.strings.pref_hide_extension_updates_badge_summary),
                    ),
                    // TNK <--
                    Preference.PreferenceItem.MultiSelectListPreference(
                        preference = sourcePreferences.enabledContentWarnings,
                        entries = mapOf(
                            ContentWarning.SAFE to stringResource(MR.strings.ext_content_warning_safe),
                            ContentWarning.MIXED to stringResource(MR.strings.ext_content_warning_mixed),
                            ContentWarning.NSFW to stringResource(MR.strings.ext_content_warning_nsfw),
                        ),
                        title = stringResource(MR.strings.pref_allowed_content_warnings),
                        subtitleProvider = { value, entries ->
                            remember(value, entries) {
                                entries.filterKeys { it in value }.values.joinToString()
                            }
                                .takeUnless { it.isBlank() }
                                ?: stringResource(MR.strings.none)
                        },
                        onValueChanged = { newValue ->
                            val added = newValue - sourcePreferences.enabledContentWarnings.get()
                            if (added.any { it != ContentWarning.SAFE }) {
                                (context as FragmentActivity).authenticate(
                                    title = context.stringResource(MR.strings.pref_allowed_content_warnings),
                                )
                            } else {
                                true
                            }
                        },
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.applyContentWarningsToInstalled,
                        title = stringResource(MR.strings.pref_apply_content_warnings_to_installed),
                        subtitle = stringResource(MR.strings.pref_apply_content_warnings_to_installed_summary),
                        onValueChanged = { newValue ->
                            if (newValue) {
                                true
                            } else {
                                (context as FragmentActivity).authenticate(
                                    title = context.stringResource(
                                        MR.strings.pref_apply_content_warnings_to_installed,
                                    ),
                                )
                            }
                        },
                    ),
                    Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.content_warnings_info)),
                ),
            ),
        )
    }
}
