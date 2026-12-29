// Changed for OeziPlay by OeziDev, 2026.
package app.gamenative.ui.screen.library.components

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Face4
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.gamenative.BuildConfig
import app.gamenative.R
import app.gamenative.ui.component.focusOnNavigationKey
import app.gamenative.ui.data.AppMenuOption
import app.gamenative.ui.enums.AppOptionMenuType
import app.gamenative.ui.oezi.OeziSheet
import app.gamenative.ui.oezi.YouRow
import app.gamenative.ui.theme.MenuColorScope
import app.gamenative.ui.util.MenuSoundOnOpenChange

@Composable
fun GameOptionsPanel(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    options: List<AppMenuOption>,
    modifier: Modifier = Modifier,
) {
    MenuSoundOnOpenChange(isOpen)
    val firstItemFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isOpen) {
        if (isOpen) {
            try {
                firstItemFocusRequester.requestFocus()
            } catch (_: Exception) {
                // Focus request may fail if composition is not ready
            }
        }
    }

    OeziSheet(
        isOpen = isOpen,
        onDismiss = onDismiss,
        title = stringResource(R.string.game_options_title),
        modifier = modifier.focusOnNavigationKey(firstItemFocusRequester, enabled = isOpen),
    ) {
        MenuColorScope {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .focusGroup()
                    .padding(bottom = 16.dp),
            ) {
                val labels = mapOf(
                    OptionCategory.QUICK_ACTIONS to stringResource(R.string.game_options_quick_actions),
                    OptionCategory.GAME_MANAGEMENT to stringResource(R.string.game_options_game_management),
                    OptionCategory.CONTAINER to stringResource(R.string.game_options_container),
                    OptionCategory.CLOUD_SAVES to stringResource(R.string.game_options_cloud_saves),
                    OptionCategory.HELP_INFO to stringResource(R.string.game_options_help_info),
                )
                groupOptions(options).entries.filter { it.value.isNotEmpty() }.forEachIndexed { section, (category, entries) ->
                    Text(
                        text = labels.getValue(category),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = if (section == 0) 2.dp else 18.dp, bottom = 4.dp),
                    )
                    entries.forEachIndexed { index, option ->
                        YouRow(
                            text = stringResource(option.optionType.title),
                            icon = getIconForOption(option.optionType),
                            color = if (option.optionType in DESTRUCTIVE_OPTIONS) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            enabled = option.enabled,
                            modifier = if (section == 0 && index == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
                            onClick = {
                                option.onClick()
                                onDismiss()
                            },
                        )
                    }
                }
            }
        }
    }
}

private val DESTRUCTIVE_OPTIONS = setOf(
    AppOptionMenuType.Uninstall,
    AppOptionMenuType.ResetToDefaults,
    AppOptionMenuType.ResetDrm,
)

private enum class OptionCategory {
    QUICK_ACTIONS,
    GAME_MANAGEMENT,
    CONTAINER,
    CLOUD_SAVES,
    HELP_INFO,
}

private fun getIconForOption(type: AppOptionMenuType): ImageVector {
    return when (type) {
        AppOptionMenuType.StorePage -> Icons.AutoMirrored.Filled.OpenInNew
        AppOptionMenuType.CreateShortcut -> Icons.AutoMirrored.Filled.AddToHomeScreen
        AppOptionMenuType.ExportFrontend -> Icons.Default.Share
        AppOptionMenuType.CopyLaunchLink -> Icons.Default.Link
        AppOptionMenuType.RunContainer -> Icons.Default.PlayArrow
        AppOptionMenuType.EditContainer -> Icons.Default.Settings
        AppOptionMenuType.ResetToDefaults -> Icons.Default.RestartAlt
        AppOptionMenuType.GetSupport -> Icons.AutoMirrored.Filled.Help
        AppOptionMenuType.SubmitFeedback -> Icons.Default.Feedback
        AppOptionMenuType.ResetDrm -> Icons.Default.Key
        AppOptionMenuType.UseKnownConfig -> Icons.Default.Build
        AppOptionMenuType.Optimize -> Icons.Default.Speed
        AppOptionMenuType.BrowseCommunityConfigs -> Icons.Default.Search
        AppOptionMenuType.Uninstall -> Icons.Default.Delete
        AppOptionMenuType.VerifyFiles -> Icons.Default.VerifiedUser
        AppOptionMenuType.Update -> Icons.Default.Update
        AppOptionMenuType.MoveToExternalStorage -> Icons.Default.SdStorage
        AppOptionMenuType.MoveToInternalStorage -> Icons.Default.Storage
        AppOptionMenuType.ForceCloudSync -> Icons.Default.Sync
        AppOptionMenuType.BrowseOnlineSaves -> Icons.AutoMirrored.Filled.OpenInNew
        AppOptionMenuType.ForceDownloadRemote -> Icons.Default.CloudDownload
        AppOptionMenuType.ForceUploadLocal -> Icons.Default.CloudUpload
        AppOptionMenuType.FetchSteamGridDBImages -> Icons.Default.Image
        AppOptionMenuType.TestGraphics -> Icons.Default.Build
        AppOptionMenuType.PlayWithDiagnostics -> Icons.Default.BugReport
        AppOptionMenuType.ShareDiagnostics -> Icons.Default.Share
        AppOptionMenuType.ExportRunMetrics -> Icons.Default.Share
        AppOptionMenuType.AiDebugRun -> Icons.Default.SmartToy
        AppOptionMenuType.ImportConfig -> Icons.Default.ArrowDownward
        AppOptionMenuType.ExportConfig -> Icons.Default.ArrowUpward
        AppOptionMenuType.ImportSaves -> Icons.Default.ArrowDownward
        AppOptionMenuType.ExportSaves -> Icons.Default.ArrowUpward
        AppOptionMenuType.RestoreSaveBackup -> Icons.Default.Restore
        AppOptionMenuType.ManageGameContent -> Icons.Default.Apps
        AppOptionMenuType.ManageWorkshop -> Icons.Default.Build
        AppOptionMenuType.ImportFiles -> Icons.Default.UploadFile
        AppOptionMenuType.ExportFiles -> Icons.Default.FileDownload
        AppOptionMenuType.ManageMods -> Icons.Default.Extension
        AppOptionMenuType.ChangeBranch -> Icons.AutoMirrored.Filled.CallSplit
        AppOptionMenuType.ChangePreferredCopy -> Icons.Filled.Face4
        AppOptionMenuType.AddToFavorites -> Icons.Filled.StarOutline
        AppOptionMenuType.RemoveFromFavorites -> Icons.Filled.Star
    }
}

// These need the original project's server or community, which serve its own builds only.
private val ORIGINAL_SERVICE_OPTIONS = setOf(
    AppOptionMenuType.GetSupport,
    AppOptionMenuType.SubmitFeedback,
    AppOptionMenuType.Optimize,
    AppOptionMenuType.AiDebugRun,
    AppOptionMenuType.BrowseCommunityConfigs,
    AppOptionMenuType.UseKnownConfig,
)

private fun groupOptions(options: List<AppMenuOption>): Map<OptionCategory, List<AppMenuOption>> {
    val quickActions = mutableListOf<AppMenuOption>()
    val gameManagement = mutableListOf<AppMenuOption>()
    val containerSettings = mutableListOf<AppMenuOption>()
    val cloudSaves = mutableListOf<AppMenuOption>()
    val helpInfo = mutableListOf<AppMenuOption>()

    options.filter { BuildConfig.OFFICIAL_BUILD || it.optionType !in ORIGINAL_SERVICE_OPTIONS }.forEach { option ->
        when (option.optionType) {
            // Quick Actions
            AppOptionMenuType.Optimize,
            AppOptionMenuType.EditContainer,
            AppOptionMenuType.RunContainer,
            AppOptionMenuType.AiDebugRun,
            AppOptionMenuType.CreateShortcut,
            AppOptionMenuType.ExportFrontend,
            AppOptionMenuType.CopyLaunchLink,
            AppOptionMenuType.AddToFavorites,
            AppOptionMenuType.RemoveFromFavorites,
            -> quickActions.add(option)

            // Game Management
            AppOptionMenuType.Uninstall,
            AppOptionMenuType.VerifyFiles,
            AppOptionMenuType.Update,
            AppOptionMenuType.MoveToExternalStorage,
            AppOptionMenuType.MoveToInternalStorage,
            AppOptionMenuType.ChangeBranch,
            AppOptionMenuType.ChangePreferredCopy,
            -> gameManagement.add(option)

            // Container Settings
            AppOptionMenuType.ResetToDefaults,
            AppOptionMenuType.ResetDrm,
            AppOptionMenuType.UseKnownConfig,
            AppOptionMenuType.BrowseCommunityConfigs,
            AppOptionMenuType.ImportConfig,
            AppOptionMenuType.ExportConfig,
            AppOptionMenuType.ImportFiles,
            AppOptionMenuType.ExportFiles,
            AppOptionMenuType.ImportSaves,
            AppOptionMenuType.ExportSaves,
            -> containerSettings.add(option)

            // Cloud Saves
            AppOptionMenuType.ForceCloudSync,
            AppOptionMenuType.BrowseOnlineSaves,
            AppOptionMenuType.ForceDownloadRemote,
            AppOptionMenuType.ForceUploadLocal,
            AppOptionMenuType.RestoreSaveBackup,
            -> cloudSaves.add(option)

            // Help & Info
            AppOptionMenuType.StorePage,
            AppOptionMenuType.GetSupport,
            AppOptionMenuType.SubmitFeedback,
            AppOptionMenuType.FetchSteamGridDBImages,
            AppOptionMenuType.TestGraphics,
            AppOptionMenuType.PlayWithDiagnostics,
            AppOptionMenuType.ShareDiagnostics,
            AppOptionMenuType.ExportRunMetrics,
            AppOptionMenuType.ManageGameContent,
            AppOptionMenuType.ManageWorkshop,
            AppOptionMenuType.ManageMods,
            -> helpInfo.add(option)
        }
    }

    // Optimize sits directly above Get AI help, or first when that is not offered.
    quickActions.firstOrNull { it.optionType == AppOptionMenuType.Optimize }?.let { optimize ->
        quickActions.remove(optimize)
        val aiHelp = quickActions.indexOfFirst { it.optionType == AppOptionMenuType.AiDebugRun }
        quickActions.add(aiHelp.coerceAtLeast(0), optimize)
    }

    return linkedMapOf(
        OptionCategory.QUICK_ACTIONS to quickActions,
        OptionCategory.GAME_MANAGEMENT to gameManagement,
        OptionCategory.CONTAINER to containerSettings,
        OptionCategory.CLOUD_SAVES to cloudSaves,
        OptionCategory.HELP_INFO to helpInfo,
    )
}
