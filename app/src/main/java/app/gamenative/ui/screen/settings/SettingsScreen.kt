// Changed for OeziPlay by OeziDev, 2026.
package app.gamenative.ui.screen.settings

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gamenative.PrefManager
import app.gamenative.R
import app.gamenative.ui.oezi.oeziLandscape
import app.gamenative.ui.oezi.OeziRoundButton
import app.gamenative.ui.oezi.OeziPanel
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.ScrollState
import androidx.annotation.StringRes
import androidx.activity.compose.BackHandler
import app.gamenative.enums.AppTheme
import app.gamenative.ui.component.FocusOnOpen
import app.gamenative.ui.component.focusOnNavigationKey
import app.gamenative.ui.component.focusRing
import app.gamenative.ui.theme.PluviaTheme
import app.gamenative.ui.theme.ThemeBackdrop
import com.materialkolor.PaletteStyle

@Composable
fun SettingsScreen(
    appTheme: AppTheme,
    paletteStyle: PaletteStyle,
    onAppTheme: (AppTheme) -> Unit,
    onPaletteStyle: (PaletteStyle) -> Unit,
    onBack: () -> Unit,
) {
    SettingsScreenContent(
        appTheme = appTheme,
        paletteStyle = paletteStyle,
        onAppTheme = onAppTheme,
        onPaletteStyle = onPaletteStyle,
        onBack = onBack,
    )
}

/** The groups of the settings, each on a page of its own. */
internal enum class SettingsPage(@StringRes val title: Int, @StringRes val about: Int, val icon: ImageVector) {
    GAMES(R.string.oezi_settings_games, R.string.oezi_settings_games_about, Icons.Rounded.SportsEsports),
    SPEED(R.string.oezi_settings_speed, R.string.oezi_settings_speed_about, Icons.Rounded.Speed),
    LOOK(R.string.oezi_settings_look, R.string.oezi_settings_look_about, Icons.Rounded.Palette),
    ACCOUNTS(R.string.oezi_settings_accounts, R.string.oezi_settings_accounts_about, Icons.Rounded.ManageAccounts),
    HELP(R.string.oezi_settings_help, R.string.oezi_settings_help_about, Icons.Rounded.BugReport),
    ABOUT(R.string.oezi_settings_about, R.string.oezi_settings_about_about, Icons.Rounded.Info),
}

/** Upright: the list first, then the page picked from it. On its side: both next to each other. */
@Composable
internal fun SettingsScreenContent(
    appTheme: AppTheme,
    paletteStyle: PaletteStyle,
    onAppTheme: (AppTheme) -> Unit,
    onPaletteStyle: (PaletteStyle) -> Unit,
    onBack: () -> Unit,
    start: SettingsPage? = null,
) {
    val landscape = oeziLandscape
    var open by rememberSaveable { mutableStateOf(start) }
    val shown = open ?: if (landscape) SettingsPage.GAMES else null
    val rowsFocus = remember { FocusRequester() }
    val backFocus = remember { FocusRequester() }
    FocusOnOpen(rowsFocus, fallback = backFocus)

    BackHandler(enabled = open != null && !landscape) { open = null }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusOnNavigationKey(rowsFocus, fallback = backFocus)
            .then(if (PluviaTheme.hasBackdrop) Modifier else Modifier.background(MaterialTheme.colorScheme.background)),
    ) {
        ThemeBackdrop()
        Column(Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OeziRoundButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    description = stringResource(R.string.back),
                    onClick = { if (open != null && !landscape) open = null else onBack() },
                    modifier = Modifier.focusRequester(backFocus),
                )
                Text(
                    text = stringResource(if (landscape || shown == null) R.string.settings_title else shown.title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = 26.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (landscape) {
                Row(Modifier.weight(1f).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    SettingsPages(shown, { open = it }, Modifier.weight(0.4f).focusRequester(rowsFocus))
                    SettingsPageContent(shown, appTheme, paletteStyle, onAppTheme, onPaletteStyle, Modifier.weight(0.6f))
                }
            } else if (shown == null) {
                SettingsPages(null, { open = it }, Modifier.weight(1f).padding(horizontal = 16.dp).focusRequester(rowsFocus))
            } else {
                SettingsPageContent(
                    shown, appTheme, paletteStyle, onAppTheme, onPaletteStyle,
                    Modifier.weight(1f).padding(horizontal = 16.dp).focusRequester(rowsFocus),
                )
            }
        }
    }
}

@Composable
private fun SettingsPages(selected: SettingsPage?, onOpen: (SettingsPage) -> Unit, modifier: Modifier) {
    Column(
        modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SettingsPage.entries.forEach { page ->
            val source = remember { MutableInteractionSource() }
            val shape = PluviaTheme.shape(20.dp)
            val on = page == selected
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else PluviaTheme.colors.surfacePanel)
                    .focusRing(source, shape, width = 3.dp)
                    .selectable(selected = on, interactionSource = source, indication = null, role = Role.Tab) { onOpen(page) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(
                    page.icon, null,
                    tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(26.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(page.title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(page.about),
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsPageContent(
    page: SettingsPage?,
    appTheme: AppTheme,
    paletteStyle: PaletteStyle,
    onAppTheme: (AppTheme) -> Unit,
    onPaletteStyle: (PaletteStyle) -> Unit,
    modifier: Modifier,
) {
    // Every page starts at its top
    val scroll = rememberSaveable(page, saver = ScrollState.Saver) { ScrollState(0) }
    Column(modifier.fillMaxHeight().verticalScroll(scroll).navigationBarsPadding().padding(top = 4.dp, bottom = 24.dp)) {
        OeziPanel {
            when (page) {
                SettingsPage.GAMES -> SettingsGroupEmulation()
                SettingsPage.SPEED -> SettingsGroupPerformance()
                SettingsPage.LOOK -> SettingsGroupInterface(
                    appTheme = appTheme,
                    paletteStyle = paletteStyle,
                    onAppTheme = onAppTheme,
                    onPaletteStyle = onPaletteStyle,
                )
                SettingsPage.ACCOUNTS -> SettingsGroupAccounts()
                SettingsPage.HELP -> SettingsGroupDebug()
                SettingsPage.ABOUT -> SettingsGroupInfo()
                null -> Unit
            }
        }
    }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL)
@Preview(
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
    device = "spec:width=1920px,height=1080px,dpi=440,orientation=landscape",
)
@Composable
private fun Preview_SettingsScreen() {
    val isPreview = LocalInspectionMode.current
    if (!isPreview) {
        val context = LocalContext.current
        PrefManager.init(context)
    }
    PluviaTheme {
        SettingsScreenContent(
            appTheme = AppTheme.DAY,
            paletteStyle = PaletteStyle.TonalSpot,
            onAppTheme = { },
            onPaletteStyle = { },
            onBack = { },
        )
    }
}
