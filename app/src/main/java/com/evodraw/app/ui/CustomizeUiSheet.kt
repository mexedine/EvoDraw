package com.evodraw.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.EvoFontOption
import com.evodraw.app.model.EvoThemePreset
import com.evodraw.app.model.SoundAndTouchSettings
import com.evodraw.app.model.UiCustomization
import com.evodraw.app.ui.theme.presetDefaultAccent
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomizeUiSheet(
    uiCustomization: UiCustomization,
    soundSettings: SoundAndTouchSettings,
    onSelectTheme: (EvoThemePreset) -> Unit,
    onSelectFont: (EvoFontOption) -> Unit,
    onToggleCustomAccent: (Boolean) -> Unit,
    onSelectAccentColor: (Long) -> Unit,
    onSelectCanvasBg: (Long) -> Unit,
    onSelectCanvasPattern: (CanvasPattern) -> Unit,
    onToggleCompactBars: (Boolean) -> Unit,
    onUpdateSoundSettings: ((SoundAndTouchSettings) -> SoundAndTouchSettings) -> Unit,
    onOpenColorMixer: () -> Unit,
    onTestSound: () -> Unit,
    onHapticTap: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Studio Customization", style = MaterialTheme.typography.titleLarge)

            // Themes
            Text("App Theme", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EvoThemePreset.entries.forEach { preset ->
                    val selected = uiCustomization.themePreset == preset
                    val swatch = presetDefaultAccent(preset)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = if (selected) 4.dp else 1.dp,
                        modifier = Modifier
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onHapticTap()
                                onSelectTheme(preset)
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (preset.isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC))
                                    .border(2.5.dp, swatch, CircleShape)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(preset.label, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Fonts
            Text("UI Font Style", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EvoFontOption.entries.forEach { font ->
                    val selected = uiCustomization.fontOption == font
                    val previewFamily = when (font) {
                        EvoFontOption.SANS -> FontFamily.SansSerif
                        EvoFontOption.SERIF -> FontFamily.Serif
                        EvoFontOption.MONO -> FontFamily.Monospace
                        EvoFontOption.DISPLAY -> FontFamily.Cursive
                    }
                    FilterChip(
                        selected = selected,
                        onClick = {
                            onHapticTap()
                            onSelectFont(font)
                        },
                        label = {
                            Text(
                                text = font.label,
                                fontFamily = previewFamily,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    )
                }
            }

            // Accent Color & Layout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Custom UI Accent Color", style = MaterialTheme.typography.titleSmall)
                    Text("Override preset theme highlight", style = MaterialTheme.typography.bodyMedium)
                }
                Switch(
                    checked = uiCustomization.useCustomAccent,
                    onCheckedChange = {
                        onHapticTap()
                        onToggleCustomAccent(it)
                    }
                )
            }

            if (uiCustomization.useCustomAccent) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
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
                            }
                        )
                    }
                    OutlinedButton(onClick = {
                        onHapticTap()
                        onOpenColorMixer()
                    }) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Mixer")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Floating Pill Toolbars", style = MaterialTheme.typography.titleSmall)
                    Text("Rounded detached bars over canvas", style = MaterialTheme.typography.bodyMedium)
                }
                Switch(
                    checked = uiCustomization.compactFloatingBars,
                    onCheckedChange = {
                        onHapticTap()
                        onToggleCompactBars(it)
                    }
                )
            }

            HorizontalDivider()

            // Canvas Paper & Pattern
            Text("Canvas Paper & Guides", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        }
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CanvasPattern.entries.forEach { pattern ->
                    FilterChip(
                        selected = uiCustomization.canvasPattern == pattern,
                        onClick = {
                            onHapticTap()
                            onSelectCanvasPattern(pattern)
                        },
                        label = { Text(pattern.label) }
                    )
                }
            }

            HorizontalDivider()

            // Drawing Sounds & Touch Presses
            Text("Drawing Sounds & Touch Presses", style = MaterialTheme.typography.titleSmall)

            SettingSwitchRow(
                title = "Drawing Motion Sounds",
                subtitle = "Brush & paper audio while sketching",
                checked = soundSettings.drawingSoundsEnabled,
                onCheckedChange = { enabled ->
                    onHapticTap()
                    onUpdateSoundSettings { it.copy(drawingSoundsEnabled = enabled) }
                }
            )

            SettingSwitchRow(
                title = "UI Touch Press Sounds",
                subtitle = "Tactile click on tools, undo, redo & save",
                checked = soundSettings.touchSoundsEnabled,
                onCheckedChange = { enabled ->
                    onHapticTap()
                    onUpdateSoundSettings { it.copy(touchSoundsEnabled = enabled) }
                }
            )

            SettingSwitchRow(
                title = "Haptic Touch Presses",
                subtitle = "Subtle vibration feedback on touch",
                checked = soundSettings.hapticsEnabled,
                onCheckedChange = { enabled ->
                    onHapticTap()
                    onUpdateSoundSettings { it.copy(hapticsEnabled = enabled) }
                }
            )

            SettingSwitchRow(
                title = "Touch Press Visual Ripple",
                subtitle = "Ink ring pulse where your finger lands",
                checked = soundSettings.touchRippleEnabled,
                onCheckedChange = { enabled ->
                    onHapticTap()
                    onUpdateSoundSettings { it.copy(touchRippleEnabled = enabled) }
                }
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Audio Volume (${(soundSettings.soundVolume * 100).roundToInt()}%)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    OutlinedButton(onClick = {
                        onHapticTap()
                        onTestSound()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Test")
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
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
