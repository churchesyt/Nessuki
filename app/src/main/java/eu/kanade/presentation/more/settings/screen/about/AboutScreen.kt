package eu.kanade.presentation.more.settings.screen.about

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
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
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.LogoHeader
import eu.kanade.presentation.more.components.MoreItem
import eu.kanade.presentation.more.components.MoreSection
import eu.kanade.presentation.util.LocalBackPress
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.data.updater.AppUpdateChecker
import eu.kanade.tachiyomi.data.updater.GITHUB_REPO
import eu.kanade.tachiyomi.data.updater.PROJECT_URL
import eu.kanade.tachiyomi.data.updater.RELEASE_URL
import eu.kanade.tachiyomi.ui.more.NewUpdateScreen
import eu.kanade.tachiyomi.ui.more.WhatsNewScreen
import eu.kanade.tachiyomi.util.CrashLogUtil
import eu.kanade.tachiyomi.util.lang.toDateTimestampString
import eu.kanade.tachiyomi.util.system.copyToClipboard
import eu.kanade.tachiyomi.util.system.openInBrowser
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import logcat.LogPriority
import mihon.icons.simpleicons.Github
import mihon.icons.simpleicons.SimpleIcons
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.release.interactor.GetApplicationRelease
import tachiyomi.i18n.MR
import tachiyomi.i18n.ank.AMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

object AboutScreen : Screen() {
    private fun readResolve(): Any = AboutScreen

    @Composable
    override fun Content() {
        val scope = rememberCoroutineScope()
        val context = LocalContext.current
        val uriHandler = LocalUriHandler.current
        val handleBack = LocalBackPress.current
        val navigator = LocalNavigator.currentOrThrow
        var isCheckingUpdates by remember { mutableStateOf(false) }

        // KMK -->
        var isCheckingWhatsNew by remember { mutableStateOf(false) }
        // KMK <--

        // SY -->
        var showWhatsNewDialog by remember { mutableStateOf(false) }
        // SY <--

        // ANZ -->
        val uiPreferences = remember { Injekt.get<UiPreferences>() }
        val tachiStyle by uiPreferences.tachiStyle().collectAsState()
        val useContainer = !tachiStyle
        // ANZ <--

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(MR.strings.pref_category_about),
                    navigateUp = if (handleBack != null) handleBack::invoke else null,
                    scrollBehavior = scrollBehavior,
                )
            },
            containerColor = MaterialTheme.colorScheme.background,
        ) { contentPadding ->
            ScrollbarLazyColumn(
                // ANZ -->
                contentPadding = if (useContainer) PaddingValues(16.dp) else contentPadding,
                modifier = if (useContainer) {
                    Modifier.padding(top = contentPadding.calculateTopPadding())
                } else {
                    Modifier
                },
                verticalArrangement = Arrangement.spacedBy(if (useContainer) 16.dp else 0.dp),
                // ANZ <--
            ) {
                item {
                    // ANZ -->
                    LogoHeader(showDivider = !useContainer)
                    // ANZ <--
                }

                item {
                    MoreSection(title = "Nessuki", useContainer = useContainer) {
                        MoreItem(
                            title = stringResource(MR.strings.version),
                            // ANZ -->
                            subtitle = getVersionName(withBuildDate = true),
                            onClick = { uriHandler.openUri(RELEASE_URL) },
                        )
                        MoreItem(
                            title = stringResource(AMR.strings.nessuki_debug_info),
                            // ANZ <--
                            onClick = {
                                val deviceInfo = CrashLogUtil(context).getDebugInfo()
                                context.copyToClipboard("Debug information", deviceInfo)
                            },
                        )

                        MoreItem(
                            title = stringResource(MR.strings.check_for_updates),
                            subtitle = if (isCheckingUpdates) stringResource(AMR.strings.nessuki_checking) else null,
                            onClick = {
                                if (!isCheckingUpdates) {
                                    scope.launch {
                                        isCheckingUpdates = true

                                        checkVersion(
                                            context = context,
                                            onAvailableUpdate = { result ->
                                                val updateScreen = NewUpdateScreen(
                                                    versionName = result.release.version,
                                                    changelogInfo = result.release.info,
                                                    releaseLink = result.release.releaseLink,
                                                    downloadLink = result.release.getDownloadLink(),
                                                    // ANZ -->
                                                    autoDownload = true,
                                                    // ANZ <--
                                                )
                                                navigator.push(updateScreen)
                                            },
                                            onFinish = {
                                                isCheckingUpdates = false
                                            },
                                        )
                                    }
                                }
                            },
                        )

                        // KMK -->
                        MoreItem(
                            title = stringResource(MR.strings.whats_new),
                            subtitle = if (isCheckingWhatsNew) stringResource(AMR.strings.nessuki_checking) else null,
                            onClick = {
                                if (!isCheckingWhatsNew) {
                                    scope.launch {
                                        isCheckingWhatsNew = true

                                        getReleaseNotes(
                                            context = context,
                                            onAvailableUpdate = { result ->
                                                val whatsNewScreen = WhatsNewScreen(
                                                    currentVersion = BuildConfig.VERSION_NAME,
                                                    versionName = result.release.version,
                                                    changelogInfo = result.release.info,
                                                    releaseLink = result.release.releaseLink,
                                                )
                                                navigator.push(whatsNewScreen)
                                            },
                                            onFinish = {
                                                isCheckingWhatsNew = false
                                            },
                                        )
                                    }
                                }
                            },
                        )

                        // KMK <--
                    }
                }

                // ANZ -->
                item {
                    MoreSection(title = "GitHub", useContainer = useContainer) {
                        MoreItem(
                            title = GITHUB_REPO,
                            icon = if (useContainer) SimpleIcons.Github else null,
                            onClick = { uriHandler.openUri(PROJECT_URL) },
                        )
                        MoreItem(
                            title = stringResource(AMR.strings.nessuki_releases),
                            onClick = { uriHandler.openUri(RELEASE_URL) },
                        )
                        MoreItem(
                            title = stringResource(AMR.strings.nessuki_changes),
                            onClick = { uriHandler.openUri("$PROJECT_URL/commits/main/") },
                        )
                        MoreItem(
                            title = stringResource(AMR.strings.nessuki_issues),
                            onClick = { uriHandler.openUri("$PROJECT_URL/issues") },
                        )
                        MoreItem(
                            title = stringResource(MR.strings.licenses),
                            onClick = { navigator.push(OpenSourceLicensesScreen()) },
                        )
                    }
                }
                // ANZ <--
            }
        }

        // SY -->
        // KMK: Unused now
        if (showWhatsNewDialog) {
            WhatsNewDialog(onDismissRequest = { showWhatsNewDialog = false })
        }
        // SY <--
    }

    /**
     * Checks version and shows a user prompt if an update is available.
     */
    private suspend fun checkVersion(
        context: Context,
        onAvailableUpdate: (GetApplicationRelease.Result.NewUpdate) -> Unit,
        onFinish: () -> Unit,
    ) {
        val updateChecker = AppUpdateChecker()
        withUIContext {
            try {
                // ANZ -->
                when (val result = withIOContext { updateChecker.checkForUpdate(context, forceCheck = true, notify = false) }) {
                    // ANZ <--
                    is GetApplicationRelease.Result.NewUpdate -> {
                        onAvailableUpdate(result)
                    }
                    is GetApplicationRelease.Result.NoNewUpdate -> {
                        context.toast(MR.strings.update_check_no_new_updates)
                    }
                    is GetApplicationRelease.Result.OsTooOld -> {
                        context.toast(MR.strings.update_check_eol)
                    }
                    // ANZ -->
                    is GetApplicationRelease.Result.ThirdPartyInstallation -> context.openInBrowser(RELEASE_URL)
                    // ANZ <--
                }
            } catch (e: Exception) {
                context.toast(e.message)
                logcat(LogPriority.ERROR, e)
            } finally {
                onFinish()
            }
        }
    }

    // KMK -->
    private suspend fun getReleaseNotes(
        context: Context,
        onAvailableUpdate: (GetApplicationRelease.Result.NewUpdate) -> Unit,
        onFinish: () -> Unit,
    ) {
        val updateChecker = AppUpdateChecker()
        withUIContext {
            try {
                when (val result = withIOContext { updateChecker.getReleaseNotes() }) {
                    is GetApplicationRelease.Result.NewUpdate -> {
                        onAvailableUpdate(result)
                    }
                    // ANZ -->
                    else -> context.openInBrowser(RELEASE_URL)
                    // ANZ <--
                }
            } catch (e: Exception) {
                context.toast(e.message)
                logcat(LogPriority.ERROR, e)
            } finally {
                onFinish()
            }
        }
    }
    // KMK <--

    fun getVersionName(withBuildDate: Boolean): String {
        // ANZ -->
        val version = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}, ${BuildConfig.BUILD_TYPE})"
        return if (withBuildDate) "$version · ${getFormattedBuildTime()}" else version
        // ANZ <--
    }

    internal fun getFormattedBuildTime(): String {
        return try {
            LocalDateTime.ofInstant(
                Instant.parse(BuildConfig.BUILD_TIME),
                ZoneId.systemDefault(),
            )
                .toDateTimestampString(
                    UiPreferences.dateFormat(
                        Injekt.get<UiPreferences>().dateFormat().get(),
                    ),
                )
        } catch (e: Exception) {
            BuildConfig.BUILD_TIME
        }
    }
}
