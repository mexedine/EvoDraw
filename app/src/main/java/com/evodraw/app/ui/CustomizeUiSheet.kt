package com.evodraw.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.EvoFontOption
import com.evodraw.app.model.EvoThemePreset
import com.evodraw.app.model.SoundAndTouchSettings
import com.evodraw.app.model.UiCustomization
import com.evodraw.app.ui.theme.presetDefaultAccent
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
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
    var activeTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Look", "Canvas", "Sound")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text("Studio Customization", style = MaterialTheme.typography.titleLarge)

            // Spacious segmented tab selector
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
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

            when (activeTab) {
                0 -> {
                    // Theme Grid (2 columns)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("App Theme", style = MaterialTheme.typography.titleSmall)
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
                                                text = preset.label,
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
                        Text("UI Font Style", style = MaterialTheme.typography.titleSmall)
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
                                                text = "Aa",
                                                fontSize = 22.sp,
                                                fontFamily = previewFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = font.label,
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
                                title = "Custom UI Accent Color",
                                subtitle = "Override preset highlight color",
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
                                    Text("Open Color Mixer")
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                            SettingSwitchRow(
                                title = "Floating Pill Toolbars",
                                subtitle = "Detached rounded bars over the canvas",
                                checked = uiCustomization.compactFloatingBars,
                                onCheckedChange = {
                                    onHapticTap()
                                    onToggleCompactBars(it)
                                }
                            )
                        }
                    }
                }

                1 -> {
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
                            Text("Paper Background Color", style = MaterialTheme.typography.titleSmall)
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
                        Text("Canvas Guides", style = MaterialTheme.typography.titleSmall)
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
                                            Text(pattern.label, style = MaterialTheme.typography.labelLarge)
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
                                title = "Drawing Motion Sounds",
                                subtitle = "Brush & paper audio while sketching",
                                checked = soundSettings.drawingSoundsEnabled,
                                onCheckedChange = { enabled ->
                                    onHapticTap()
                                    onUpdateSoundSettings { it.copy(drawingSoundsEnabled = enabled) }
                                }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            SettingSwitchRow(
                                title = "UI Touch Press Sounds",
                                subtitle = "Tactile click on tools, undo, redo & save",
                                checked = soundSettings.touchSoundsEnabled,
                                onCheckedChange = { enabled ->
                                    onHapticTap()
                                    onUpdateSoundSettings { it.copy(touchSoundsEnabled = enabled) }
                                }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            SettingSwitchRow(
                                title = "Haptic Touch Presses",
                                subtitle = "Subtle vibration feedback on touch",
                                checked = soundSettings.hapticsEnabled,
                                onCheckedChange = { enabled ->
                                    onHapticTap()
                                    onUpdateSoundSettings { it.copy(hapticsEnabled = enabled) }
                                }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            SettingSwitchRow(
                                title = "Touch Press Visual Ripple",
                                subtitle = "Ink ring pulse where your finger lands",
                                checked = soundSettings.touchRippleEnabled,
                                onCheckedChange = { enabled ->
                                    onHapticTap()
                                    onUpdateSoundSettings { it.copy(touchRippleEnabled = enabled) }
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
                                    "Audio Volume · ${(soundSettings.soundVolume * 100).roundToInt()}%",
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
