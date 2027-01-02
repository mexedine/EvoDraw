package com.evodraw.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.sp
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.EvoFontOption
import com.evodraw.app.model.EvoThemePreset
import com.evodraw.app.model.SoundAndTouchSettings
import com.evodraw.app.model.SymmetryMode
import com.evodraw.app.model.UiCustomization
import com.evodraw.app.ui.theme.presetDefaultAccent
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import com.evodraw.app.R

private val documentPresets = listOf(
    Triple(R.string.doc_a4_300, 2480, 3508),
    Triple(R.string.doc_a4_150, 1240, 1754),
    Triple(R.string.doc_square, 2048, 2048),
    Triple(R.string.doc_wide_16_9, 1920, 1080),
    Triple(R.string.doc_tall_9_16, 1080, 1920)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeUiSheet(
    uiCustomization: UiCustomization,
    soundSettings: SoundAndTouchSettings,
    documentSize: IntSize,
    onSelectTheme: (EvoThemePreset) -> Unit,
    onSelectFont: (EvoFontOption) -> Unit,
    onToggleCustomAccent: (Boolean) -> Unit,
    onSelectAccentColor: (Long) -> Unit,
    onSelectCanvasBg: (Long) -> Unit,
    onSelectCanvasPattern: (CanvasPattern) -> Unit,
    onSelectDocumentSize: (IntSize) -> Unit,
    onToggleCompactBars: (Boolean) -> Unit,
    onToggleSnap: (Boolean) -> Unit,
    onSelectSymmetry: (SymmetryMode) -> Unit,
    onUpdateUiCustomization: ((UiCustomization) -> UiCustomization) -> Unit,
    onUpdateSoundSettings: ((SoundAndTouchSettings) -> SoundAndTouchSettings) -> Unit,
    onOpenColorMixer: () -> Unit,
    onTestSound: () -> Unit,
    onShowOnboarding: () -> Unit,
    appVersion: String,
    onCheckForUpdates: () -> Unit,
    onHapticTap: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(stringResource(R.string.tab_look), stringResource(R.string.tab_canvas), stringResource(R.string.tab_sound))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                StudioSheetHeader(
                    icon = Icons.Rounded.Palette,
                    title = stringResource(R.string.studio_customization),
                    subtitle = stringResource(R.string.studio_subtitle_customize)
                )

                // Spacious segmented tab selector
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("settings-tabs")
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        tabs.forEachIndexed { index, label ->
                            val selected = activeTab == index
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (selected) 2.dp else 0.dp,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onHapticTap()
                                        activeTab = index
                                    }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                }

            Column(
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
                    .testTag("settings-content"),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                when (activeTab) {
                    0 -> {
                        // Theme Grid (2 columns)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(stringResource(R.string.app_theme), style = MaterialTheme.typography.titleSmall)
                            EvoThemePreset.entries.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { preset ->
                                        val selected = uiCustomization.themePreset == preset
                                        val swatch = presetDefaultAccent(preset)
                                        Surface(
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .border(
                                                    width = if (selected) 2.dp else 1.dp,
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                                    shape = RoundedCornerShape(16.dp)
                                                )
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable {
                                                    onHapticTap()
                                                    onSelectTheme(preset)
                                                }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(if (preset.isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC))
                                                        .border(3.dp, swatch, CircleShape)
                                                )
                                                Spacer(Modifier.width(10.dp))
                                                Text(
                                                    text = stringResource(preset.label),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    maxLines = 1,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (selected) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        // Font Grid (2 columns with large Aa preview)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(stringResource(R.string.ui_font_style), style = MaterialTheme.typography.titleSmall)
                            EvoFontOption.entries.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { font ->
                                        val selected = uiCustomization.fontOption == font
                                        val previewFamily = when (font) {
                                            EvoFontOption.SANS -> FontFamily.SansSerif
                                            EvoFontOption.SERIF -> FontFamily.Serif
                                            EvoFontOption.MONO -> FontFamily.Monospace
                                            EvoFontOption.DISPLAY -> FontFamily.Cursive
                                        }
                                        Surface(
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .border(
                                                    width = if (selected) 2.dp else 1.dp,
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                                    shape = RoundedCornerShape(16.dp)
                                                )
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable {
                                                    onHapticTap()
                                                    onSelectFont(font)
                                                }
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.aa),
                                                    fontSize = 22.sp,
                                                    fontFamily = previewFamily,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = stringResource(font.label),
                                                    fontFamily = previewFamily,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Accent & Layout Card
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                SettingSwitchRow(
                                    title = stringResource(R.string.custom_ui_accent_color),
                                    subtitle = stringResource(R.string.override_preset_highlight_color),
                                    checked = uiCustomization.useCustomAccent,
                                    onCheckedChange = {
                                        onHapticTap()
                                        onToggleCustomAccent(it)
                                    }
                                )

                                if (uiCustomization.useCustomAccent) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        val accentSwatches = listOf(
                                            0xFF4F46E5L, 0xFF0EA5E9L, 0xFF10B981L,
                                            0xFFF59E0BL, 0xFFEC4899L, 0xFFEF4444L
                                        )
                                        accentSwatches.forEach { c ->
                                            ColorSwatchCircle(
                                                color = Color(c.toInt()),
                                                selected = uiCustomization.customAccentArgb == c,
                                                onClick = {
                                                    onHapticTap()
                                                    onSelectAccentColor(c)
                                                },
                                                modifier = Modifier.size(32.dp)
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onHapticTap()
                                            onOpenColorMixer()
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.open_color_mixer))
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                                SettingSwitchRow(
                                    title = stringResource(R.string.floating_pill_toolbars),
                                    subtitle = stringResource(R.string.detached_rounded_bars_over_the_canvas),
                                    checked = uiCustomization.compactFloatingBars,
                                    onCheckedChange = {
                                        onHapticTap()
                                        onToggleCompactBars(it)
                                    }
                                )
                            }
                        }

                        // Layout & Readability Card
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(stringResource(R.string.layout_and_readability), style = MaterialTheme.typography.titleSmall)

                                SettingSwitchRow(
                                    title = stringResource(R.string.large_touch_targets),
                                    subtitle = stringResource(R.string.larger_toolbar_buttons_and_icons),
                                    checked = uiCustomization.largeTouchTargets,
                                    onCheckedChange = { enabled ->
                                        onHapticTap()
                                        onUpdateUiCustomization { it.copy(largeTouchTargets = enabled) }
                                    }
                                )

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                                // Text size segmented control (0.9 / 1.0 / 1.1)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(stringResource(R.string.text_size), style = MaterialTheme.typography.titleSmall)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(
                                            0.9f to R.string.text_scale_small,
                                            1.0f to R.string.text_scale_default,
                                            1.1f to R.string.text_scale_large
                                        ).forEach { (scale, labelRes) ->
                                            val selected = kotlin.math.abs(uiCustomization.textScale - scale) < 0.01f
                                            Surface(
                                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .border(
                                                        width = if (selected) 2.dp else 1.dp,
                                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        onHapticTap()
                                                        onUpdateUiCustomization { it.copy(textScale = scale) }
                                                    }
                                            ) {
                                                Text(
                                                    text = stringResource(labelRes),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                                // Guide density segmented control (72 coarse / 48 default / 24 dense)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(stringResource(R.string.guide_density), style = MaterialTheme.typography.titleSmall)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(
                                            72f to R.string.guide_density_coarse,
                                            48f to R.string.guide_density_default,
                                            24f to R.string.guide_density_dense
                                        ).forEach { (spacing, labelRes) ->
                                            val selected = kotlin.math.abs(uiCustomization.guideSpacingPx - spacing) < 0.5f
                                            Surface(
                                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .border(
                                                        width = if (selected) 2.dp else 1.dp,
                                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        onHapticTap()
                                                        onUpdateUiCustomization { it.copy(guideSpacingPx = spacing) }
                                                    }
                                            ) {
                                                Text(
                                                    text = stringResource(labelRes),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        // Document Size: the coordinate space strokes live in and the
                        // resolution exports/prints render at (independent of the screen)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(stringResource(R.string.document_size), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.document_size_current, documentSize.width, documentSize.height),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                documentPresets.forEach { (labelRes, w, h) ->
                                    val selected = documentSize.width == w && documentSize.height == h
                                    Surface(
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                onHapticTap()
                                                onSelectDocumentSize(IntSize(w, h))
                                            }
                                    ) {
                                        Text(
                                            text = stringResource(labelRes),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Symmetry modes
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(stringResource(R.string.symmetry), style = MaterialTheme.typography.titleSmall)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SymmetryMode.entries.forEach { mode ->
                                    val selected = uiCustomization.symmetryMode == mode
                                    Surface(
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                onHapticTap()
                                                onSelectSymmetry(mode)
                                            }
                                    ) {
                                        Text(
                                            text = stringResource(symmetryLabel(mode)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        SettingSwitchRow(
                            title = stringResource(R.string.snap_to_grid),
                            subtitle = stringResource(R.string.snap_to_grid_subtitle),
                            checked = uiCustomization.snapEnabled,
                            onCheckedChange = {
                                onHapticTap()
                                onToggleSnap(it)
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        SettingSwitchRow(
                            title = stringResource(R.string.onion_skin),
                            subtitle = stringResource(R.string.onion_skin_subtitle),
                            checked = uiCustomization.onionSkinEnabled,
                            onCheckedChange = { enabled ->
                                onHapticTap()
                                onUpdateUiCustomization { it.copy(onionSkinEnabled = enabled) }
                            }
                        )
                        if (uiCustomization.onionSkinEnabled) {
                            Text(
                                stringResource(R.string.onion_skin_opacity, (uiCustomization.onionSkinOpacity * 100).roundToInt()),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Slider(
                                value = uiCustomization.onionSkinOpacity,
                                onValueChange = { v ->
                                    onUpdateUiCustomization { it.copy(onionSkinOpacity = v.coerceIn(0.05f, 0.9f)) }
                                },
                                valueRange = 0.05f..0.9f
                            )
                        }

                        // Stroke smoothing + pressure curve card
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    stringResource(R.string.stroke_smoothing, (uiCustomization.strokeSmoothing * 100).roundToInt()),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Slider(
                                    value = uiCustomization.strokeSmoothing,
                                    onValueChange = { v ->
                                        onUpdateUiCustomization { it.copy(strokeSmoothing = v.coerceIn(0f, 0.95f)) }
                                    },
                                    valueRange = 0f..0.95f
                                )
                                Text(
                                    stringResource(R.string.pressure_curve, uiCustomization.pressureCurveExponent),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Slider(
                                    value = uiCustomization.pressureCurveExponent,
                                    onValueChange = { v ->
                                        onUpdateUiCustomization { it.copy(pressureCurveExponent = v.coerceIn(0.25f, 4f)) }
                                    },
                                    valueRange = 0.25f..4f
                                )
                            }
                        }

                        // Canvas Paper Color
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(stringResource(R.string.paper_background_color), style = MaterialTheme.typography.titleSmall)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    val paperColors = listOf(
                                        0xFFFFFFFFL, 0xFFFDF6E3L, 0xFFEFF6FFL,
                                        0xFF1E293BL, 0xFF090812L, 0xFF000000L
                                    )
                                    paperColors.forEach { c ->
                                        ColorSwatchCircle(
                                            color = Color(c.toInt()),
                                            selected = uiCustomization.canvasBackgroundArgb == c,
                                            onClick = {
                                                onHapticTap()
                                                onSelectCanvasBg(c)
                                            },
                                            modifier = Modifier.size(40.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Guide Pattern Grid (2x2)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(stringResource(R.string.canvas_guides), style = MaterialTheme.typography.titleSmall)
                            CanvasPattern.entries.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { pattern ->
                                        val selected = uiCustomization.canvasPattern == pattern
                                        Surface(
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .border(
                                                    width = if (selected) 2.dp else 1.dp,
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                                    shape = RoundedCornerShape(16.dp)
                                                )
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable {
                                                    onHapticTap()
                                                    onSelectCanvasPattern(pattern)
                                                }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                                            ) {
                                                Text(stringResource(pattern.label), style = MaterialTheme.typography.labelLarge)
                                                if (selected) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        // Sound & Touch Settings Card
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                SettingSwitchRow(
                                    title = stringResource(R.string.drawing_motion_sounds),
                                    subtitle = stringResource(R.string.brush_paper_audio_while_sketching),
                                    checked = soundSettings.drawingSoundsEnabled,
                                    onCheckedChange = { enabled ->
                                        onHapticTap()
                                        onUpdateSoundSettings { it.copy(drawingSoundsEnabled = enabled) }
                                    }
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                SettingSwitchRow(
                                    title = stringResource(R.string.ui_touch_press_sounds),
                                    subtitle = stringResource(R.string.tactile_click_on_tools_undo_redo_save),
                                    checked = soundSettings.touchSoundsEnabled,
                                    onCheckedChange = { enabled ->
                                        onHapticTap()
                                        onUpdateSoundSettings { it.copy(touchSoundsEnabled = enabled) }
                                    }
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                SettingSwitchRow(
                                    title = stringResource(R.string.haptic_touch_presses),
                                    subtitle = stringResource(R.string.subtle_vibration_feedback_on_touch),
                                    checked = soundSettings.hapticsEnabled,
                                    onCheckedChange = { enabled ->
                                        onHapticTap()
                                        onUpdateSoundSettings { it.copy(hapticsEnabled = enabled) }
                                    }
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                SettingSwitchRow(
                                    title = stringResource(R.string.touch_press_visual_ripple),
                                    subtitle = stringResource(R.string.ink_ring_pulse_where_your_finger_lands),
                                    checked = soundSettings.touchRippleEnabled,
                                    onCheckedChange = { enabled ->
                                        onHapticTap()
                                        onUpdateSoundSettings { it.copy(touchRippleEnabled = enabled) }
                                    }
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                SettingSwitchRow(
                                    title = stringResource(R.string.shake_to_undo),
                                    subtitle = stringResource(R.string.shake_to_undo_subtitle),
                                    checked = soundSettings.shakeToUndoEnabled,
                                    onCheckedChange = { enabled ->
                                        onHapticTap()
                                        onUpdateSoundSettings { it.copy(shakeToUndoEnabled = enabled) }
                                    }
                                )
                            }
                        }

                        // Audio Volume Card
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        stringResource(R.string.audio_volume, (soundSettings.soundVolume * 100).roundToInt()),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    OutlinedButton(onClick = {
                                        onHapticTap()
                                        onTestSound()
                                    }) {
                                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.test))
                                    }
                                }
                                Slider(
                                    value = soundSettings.soundVolume,
                                    onValueChange = { vol ->
                                        onUpdateSoundSettings { it.copy(soundVolume = vol) }
                                    },
                                    valueRange = 0.1f..1f
                                )
                            }
                        }
                    }
                }
            }

                // About / updates card
                Spacer(Modifier.height(16.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.app_version, appVersion),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = {
                            onHapticTap()
                            onCheckForUpdates()
                        }) {
                            Text(stringResource(R.string.update_check))
                        }
                    }
                    TextButton(onClick = { onHapticTap(); onShowOnboarding() }) {
                        Text(stringResource(R.string.how_to_use))
                    }
                    var showAbout by remember { mutableStateOf(false) }
                    TextButton(onClick = { onHapticTap(); showAbout = true }) {
                        Text(stringResource(R.string.about_evodraw))
                    }
                    if (showAbout) {
                        AlertDialog(
                            onDismissRequest = { showAbout = false },
                            title = { Text(stringResource(R.string.about_evodraw)) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleSmall)
                                    Text(stringResource(R.string.app_version, appVersion))
                                    Text(stringResource(R.string.about_body))
                                    Text(
                                        stringResource(R.string.about_source),
                                        color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        stringResource(R.string.about_credits),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { showAbout = false }) { Text(stringResource(R.string.ok)) }
                            }
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun symmetryLabel(mode: SymmetryMode): Int = when (mode) {
    SymmetryMode.NONE -> R.string.sym_none
    SymmetryMode.MIRROR_H -> R.string.sym_mirror_h
    SymmetryMode.MIRROR_V -> R.string.sym_mirror_v
    SymmetryMode.QUAD -> R.string.sym_quad
    SymmetryMode.RADIAL -> R.string.sym_radial
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
