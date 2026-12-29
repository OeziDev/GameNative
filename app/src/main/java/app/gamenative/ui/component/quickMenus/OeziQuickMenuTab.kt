package app.gamenative.ui.component.quickMenus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.gamenative.R
import app.gamenative.powercontrol.PowerManager
import app.gamenative.powercontrol.profiles.PerformancePreset
import app.gamenative.ui.component.PerformanceQuickMenuState
import app.gamenative.ui.component.QuickMenuAction
import app.gamenative.ui.component.QuickMenuAdjustmentRow
import app.gamenative.ui.component.QuickMenuSectionHeader
import app.gamenative.ui.component.QuickMenuToggleRow
import app.gamenative.ui.component.fpsLimiterProgress
import app.gamenative.ui.component.nextFpsLimiterValue
import app.gamenative.ui.component.previousFpsLimiterValue
import app.gamenative.ui.theme.PluviaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * OeziPlay: one-tap game modes. Each mode sets the frame limit and, where the phone's power
 * driver is available (Samsung Performance SDK on Galaxy), how far the CPU and GPU may clock up.
 *
 * The ceilings are fractions of the driver's own range, so they fit any level count.
 * [fps] null means no frame limit.
 */
internal enum class OeziGameMode(
    val titleRes: Int,
    val descriptionRes: Int,
    val fps: Int?,
    val cpuCeiling: Float,
    val gpuCeiling: Float,
    val floor: Float,
) {
    COOL(R.string.oezi_mode_cool, R.string.oezi_mode_cool_desc, 30, 0.5f, 0.5f, 0f),
    BALANCED(R.string.oezi_mode_balanced, R.string.oezi_mode_balanced_desc, 45, 0.75f, 0.75f, 0f),
    SMOOTH(R.string.oezi_mode_smooth, R.string.oezi_mode_smooth_desc, 60, 1f, 1f, 0f),
    MAX(R.string.oezi_mode_max, R.string.oezi_mode_max_desc, null, 1f, 1f, 0.5f),
    ;

    companion object {
        /** The mode whose frame limit matches what is running now, or null for a custom limit. */
        fun matching(limiterEnabled: Boolean, target: Int): OeziGameMode? =
            if (!limiterEnabled) MAX else entries.find { it.fps == target }
    }
}

/** Index into a driver range of [size] steps for a 0..1 [fraction]. */
internal fun oeziLevel(size: Int, fraction: Float): Int =
    if (size <= 1) 0 else ((size - 1) * fraction).toInt().coerceIn(0, size - 1)

/** Blocking driver calls: call from a background thread. */
private fun applyPowerCeilings(mode: OeziGameMode) {
    try {
        if (!PowerManager.isDriverSupported()) return
        if (!PowerManager.isProfilePowerControlEnabled()) PowerManager.setPowerControlEnabled(true)
        PowerManager.setProfileName(PerformancePreset.CUSTOM.displayName)

        // Drop the floor before moving the ceiling, so the floor is never above it.
        val cpuSteps = PowerManager.getAvailableCpuFrequencies()
        if (cpuSteps.isNotEmpty()) {
            PowerManager.setMinCpuValue(cpuSteps.first())
            PowerManager.setMaxCpuValue(cpuSteps[oeziLevel(cpuSteps.size, mode.cpuCeiling)])
            if (mode.floor > 0f) PowerManager.setMinCpuValue(cpuSteps[oeziLevel(cpuSteps.size, mode.floor)])
        }
        val gpuLevels = if (PowerManager.isGpuSupported()) PowerManager.getGpuInfo()?.numGpuPowerLevels ?: 0 else 0
        if (gpuLevels > 1) {
            PowerManager.setMinGpuPowerLevel(0)
            PowerManager.setMaxGpuPowerLevel(oeziLevel(gpuLevels, mode.gpuCeiling))
            if (mode.floor > 0f) PowerManager.setMinGpuPowerLevel(oeziLevel(gpuLevels, mode.floor))
        }
        PowerManager.refreshUiState()
    } catch (e: Exception) {
        Timber.tag("OeziPlay").e(e, "Could not apply power ceilings for $mode")
    }
}

@Composable
internal fun OeziQuickMenuTab(
    performance: PerformanceQuickMenuState,
    activeToggleIds: Set<Int>,
    onItemSelected: (Int) -> Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    val accentColor = PluviaTheme.colors.accentPurple
    val scope = rememberCoroutineScope()
    val selectedMode = OeziGameMode.matching(performance.fpsLimiterEnabled, performance.fpsLimiterTarget)

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .focusGroup(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        QuickMenuSectionHeader(title = stringResource(R.string.oezi_section_mode))

        OeziGameMode.entries.forEachIndexed { index, mode ->
            OeziModeCard(
                title = stringResource(mode.titleRes),
                description = stringResource(mode.descriptionRes),
                badge = mode.fps?.let { stringResource(R.string.performance_hud_fps_limiter_value, it) }
                    ?: stringResource(R.string.oezi_mode_unlimited),
                selected = mode == selectedMode,
                accentColor = accentColor,
                focusRequester = if (index == 0) focusRequester else null,
                onClick = {
                    if (mode.fps != null) {
                        performance.onFpsLimiterChanged(mode.fps)
                        performance.onFpsLimiterEnabledChanged(true)
                    } else {
                        performance.onFpsLimiterEnabledChanged(false)
                    }
                    scope.launch(Dispatchers.IO) { applyPowerCeilings(mode) }
                },
            )
        }

        if (performance.fpsLimiterEnabled) {
            QuickMenuAdjustmentRow(
                title = stringResource(R.string.performance_hud_fps_limiter_target),
                valueText = stringResource(R.string.performance_hud_fps_limiter_value, performance.fpsLimiterTarget),
                progress = fpsLimiterProgress(performance.fpsLimiterTarget, performance.fpsLimiterMax),
                onDecrease = {
                    performance.onFpsLimiterChanged(
                        previousFpsLimiterValue(performance.fpsLimiterTarget, performance.fpsLimiterMax),
                    )
                },
                onIncrease = {
                    performance.onFpsLimiterChanged(
                        nextFpsLimiterValue(performance.fpsLimiterTarget, performance.fpsLimiterMax),
                    )
                },
                accentColor = accentColor,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        QuickMenuSectionHeader(title = stringResource(R.string.oezi_section_screen))

        QuickMenuToggleRow(
            title = stringResource(R.string.performance_hud),
            enabled = performance.hudEnabled,
            onToggle = { onItemSelected(QuickMenuAction.PERFORMANCE_HUD) },
            accentColor = accentColor,
        )
        QuickMenuToggleRow(
            title = stringResource(R.string.input_controls),
            enabled = QuickMenuAction.INPUT_CONTROLS in activeToggleIds,
            onToggle = { if (onItemSelected(QuickMenuAction.INPUT_CONTROLS)) onDismiss() },
            accentColor = accentColor,
        )
        QuickMenuToggleRow(
            title = stringResource(R.string.touchscreen_mode),
            enabled = QuickMenuAction.TOUCHSCREEN_MODE in activeToggleIds,
            onToggle = { if (onItemSelected(QuickMenuAction.TOUCHSCREEN_MODE)) onDismiss() },
            accentColor = accentColor,
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun OeziModeCard(
    title: String,
    description: String,
    badge: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    val shape = PluviaTheme.shape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(shape)
            .background(
                if (selected) {
                    accentColor.copy(alpha = 0.20f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
                },
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                shape = shape,
            )
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = badge,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
