package com.evodraw.app.ui

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Hexagon
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.brush.BrushSpec
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.ShapeTool
import com.evodraw.app.model.StrokePoint
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import com.evodraw.app.R

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrushStudioSheet(
    selectedBrush: BrushType,
    selectedBrushId: String?,
    libraryBrushes: List<BrushSpec>,
    onSelectLibraryBrush: (String?) -> Unit,
    onEditBrush: (BrushSpec) -> Unit,
    onCreateBrush: () -> Unit,
    selectedShapeTool: ShapeTool,
    brushSize: Float,
    brushAlpha: Float,
    selectedColorArgb: Long,
    gradientColorArgb: Long,
    recentColors: List<Long>,
    recentBrushIds: List<String>,
    favoriteBrushIds: List<String>,
    onAddRecentBrush: (String) -> Unit,
    onToggleFavoriteBrush: (String) -> Unit,
    canvasBgColor: Color,
    canvasPattern: CanvasPattern,
    onSelectBrush: (BrushType) -> Unit,
    onSelectGradientColor: (Long) -> Unit,
    onSelectShape: (ShapeTool) -> Unit,
    onSizeChange: (Float) -> Unit,
    onAlphaChange: (Float) -> Unit,
    onDismiss: () -> Unit,
    onHapticTap: () -> Unit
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
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            StudioSheetHeader(
                icon = Icons.Rounded.Brush,
                title = stringResource(R.string.brush_tool_studio),
                subtitle = stringResource(R.string.studio_subtitle_brush)
            )

            val currentFavoriteBrush = libraryBrushes.firstOrNull { it.id == selectedBrushId }
            val availableFavoriteBrushes = favoriteBrushIds.mapNotNull { favoriteId ->
                libraryBrushes.firstOrNull { it.id == favoriteId }
            }
            if (currentFavoriteBrush != null || availableFavoriteBrushes.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.favorites), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        if (currentFavoriteBrush != null) {
                            TextButton(onClick = { onToggleFavoriteBrush(currentFavoriteBrush.id) }) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(
                                    if (currentFavoriteBrush.id in favoriteBrushIds) R.string.remove_favorite
                                    else R.string.favorite_current_brush
                                ))
                            }
                        }
                    }
                    if (availableFavoriteBrushes.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            availableFavoriteBrushes.forEach { spec ->
                                FilterChip(
                                    selected = selectedBrushId == spec.id,
                                    onClick = {
                                        onSelectLibraryBrush(spec.id)
                                        onAddRecentBrush(spec.id)
                                    },
                                    label = { Text(spec.name) },
                                    leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                )
                            }
                        }
                    }
                }
            }

            // Live Stroke Preview
            Surface(
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCanvasPattern(canvasBgColor, canvasPattern, size.width, size.height)
                    }
                    val context = LocalContext.current
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    ) {
                        val samplePoints = listOf(
                            StrokePoint(size.width * 0.12f, size.height * 0.66f),
                            StrokePoint(size.width * 0.34f, size.height * 0.24f),
                            StrokePoint(size.width * 0.62f, size.height * 0.72f),
                            StrokePoint(size.width * 0.88f, size.height * 0.34f)
                        )
                        drawEvoStroke(
                            context,
                            DrawStroke(
                                id = 0L,
                                points = samplePoints,
                                colorArgb = selectedColorArgb,
                                strokeWidth = brushSize,
                                alpha = brushAlpha,
                                brushType = selectedBrush,
                                shapeTool = selectedShapeTool,
                                spraySeed = 12345,
                                gradientColorArgb = if (selectedBrush == BrushType.GRADIENT) gradientColorArgb else null,
                                brushId = selectedBrushId
                            )
                        )
                    }
                }
            }

            // Library presets (v5 stamp engine). Legacy keeps the classic brushType rendering.
            // Recently Used section (if any)
            if (recentBrushIds.isNotEmpty()) {
                Text(stringResource(R.string.brush_library_recent), style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    recentBrushIds.forEach { recentId ->
                        val spec = libraryBrushes.firstOrNull { it.id == recentId }
                        if (spec != null) {
                            FilterChip(
                                selected = selectedBrushId == spec.id,
                                onClick = {
                                    onSelectLibraryBrush(spec.id)
                                    onAddRecentBrush(spec.id)
                                },
                                label = { Text(spec.name) },
                                leadingIcon = { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.brush_library), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text(libraryBrushes.size.toString(), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = selectedBrushId == null,
                        onClick = { onSelectLibraryBrush(null) },
                        label = { Text(stringResource(R.string.brush_library_legacy)) }
                    )
                    for (spec in libraryBrushes) {
                        val selected = selectedBrushId == spec.id
                        val favorite = spec.id in favoriteBrushIds
                        Surface(
                            modifier = Modifier.width(150.dp).border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f),
                                RoundedCornerShape(18.dp)
                            ).clip(RoundedCornerShape(18.dp)).clickable {
                                onSelectLibraryBrush(spec.id)
                                onAddRecentBrush(spec.id)
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                            tonalElevation = if (selected) 2.dp else 0.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Brush, contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp))
                                Text(spec.name, modifier = Modifier.weight(1f).padding(horizontal = 7.dp),
                                    style = MaterialTheme.typography.labelMedium, maxLines = 2)
                                IconButton(onClick = { onToggleFavoriteBrush(spec.id) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Star, contentDescription = stringResource(
                                        if (favorite) R.string.remove_favorite else R.string.favorite_current_brush
                                    ), tint = if (favorite) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onCreateBrush) { Text(stringResource(R.string.brush_maker_new)) }
                val current = libraryBrushes.firstOrNull { it.id == selectedBrushId }
                if (current != null) {
                    TextButton(onClick = { onEditBrush(current) }) { Text(stringResource(R.string.brush_maker_edit)) }
                }
            }

            // Gradient end color: preview bar + swatches (only for the gradient brush)
            if (selectedBrush == BrushType.GRADIENT) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.gradient_end_color), style = MaterialTheme.typography.titleSmall)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(30.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    listOf(Color(selectedColorArgb), Color(gradientColorArgb)),
                                    start = Offset.Zero,
                                    end = Offset(size.width, 0f)
                                )
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        recentColors.forEach { c ->
                            ColorSwatchCircle(
                                color = Color(c.toInt()),
                                selected = c == gradientColorArgb,
                                onClick = {
                                    onHapticTap()
                                    onSelectGradientColor(c)
                                },
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                }
            }

            // Brush Style Tiles (horizontal scroll with generous touch targets)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.brush_style), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BrushType.entries.forEach { brush ->
                        val selected = selectedBrush == brush
                        Surface(
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .width(96.dp)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    onHapticTap()
                                    onSelectBrush(brush)
                                }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)
                            ) {
                                Icon(
                                    imageVector = brushIcon(brush),
                                    contentDescription = stringResource(brush.label),
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = stringResource(brush.label),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Shape Mode (equal-width segmented bar)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.shape_mode), style = MaterialTheme.typography.titleSmall)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ShapeTool.entries.forEach { shape ->
                            val selected = selectedShapeTool == shape
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (selected) 2.dp else 0.dp,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onHapticTap()
                                        onSelectShape(shape)
                                    }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = shapeIcon(shape),
                                        contentDescription = stringResource(shape.label),
                                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(shape.label),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Brush Size & Opacity Card with quick presets
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.brush_size), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.brush_size_px, brushSize.roundToInt()),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = brushSize,
                            onValueChange = onSizeChange,
                            valueRange = 2f..96f
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(4f, 12f, 24f, 48f, 72f).forEach { preset ->
                                val active = kotlin.math.abs(brushSize - preset) < 1.5f
                                Surface(
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onHapticTap()
                                            onSizeChange(preset)
                                        }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.size_preset, preset.roundToInt()),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.opacity), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.brush_alpha_percent, (brushAlpha * 100).roundToInt()),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = brushAlpha,
                            onValueChange = onAlphaChange,
                            valueRange = 0.05f..1f
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { preset ->
                                val active = kotlin.math.abs(brushAlpha - preset) < 0.03f
                                Surface(
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onHapticTap()
                                            onAlphaChange(preset)
                                        }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.alpha_preset, (preset * 100).roundToInt()),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ColorStudioSheet(
    selectedBrushColorArgb: Long,
    recentColors: List<Long>,
    favoriteColors: List<Long>,
    canvasBackgroundArgb: Long,
    uiAccentArgb: Long,
    onSelectBrushColor: (Long) -> Unit,
    onToggleFavoriteColor: (Long) -> Unit,
    onSelectCanvasColor: (Long) -> Unit,
    onSelectAccentColor: (Long) -> Unit,
    onDismiss: () -> Unit,
    onHapticTap: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var targetTab by remember { mutableIntStateOf(0) }
    var paletteGroup by remember { mutableIntStateOf(0) }

    val activeColorArgb = when (targetTab) {
        0 -> selectedBrushColorArgb
        1 -> canvasBackgroundArgb
        else -> uiAccentArgb
    }
    val initialHsv = remember(targetTab, activeColorArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(activeColorArgb.toInt(), it) }
    }
    var hue by remember(targetTab, activeColorArgb) { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember(targetTab, activeColorArgb) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(targetTab, activeColorArgb) { mutableFloatStateOf(initialHsv[2]) }
    var hexText by remember(targetTab, activeColorArgb) {
        mutableStateOf(String.format("#%06X", activeColorArgb.toInt() and 0xFFFFFF))
    }

    fun applyColor(argb: Long) {
        when (targetTab) {
            0 -> onSelectBrushColor(argb)
            1 -> onSelectCanvasColor(argb)
            else -> onSelectAccentColor(argb)
        }
    }

    fun syncFromColor(argb: Long) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(argb.toInt(), hsv)
        hue = hsv[0]
        sat = hsv[1]
        value = hsv[2]
        hexText = String.format("#%06X", argb.toInt() and 0xFFFFFF)
    }

    fun applyHsv(h: Float, s: Float, v: Float) {
        val colorInt = AndroidColor.HSVToColor(floatArrayOf(h, s, v))
        val argb = colorInt.toLong() and 0xFFFFFFFFL
        hexText = String.format("#%06X", argb.toInt() and 0xFFFFFF)
        applyColor(argb)
    }

    val curatedColors = remember {
        listOf(
            0xFF111827L, 0xFF4B5563L, 0xFF9CA3AFL, 0xFFFFFFFFL,
            0xFFEF4444L, 0xFFF97316L, 0xFFF59E0BL, 0xFFEAB308L,
            0xFF22C55EL, 0xFF10B981L, 0xFF06B6D4L, 0xFF3B82F6L,
            0xFF6366F1L, 0xFF8B5CF6L, 0xFFEC4899L, 0xFFF43F5EL,
            0xFFFDF6E3L, 0xFFFEF3C7L, 0xFFDBEAFEL, 0xFF0F172AL,
            0xFF7C2D12L, 0xFFB45309L, 0xFFCA8A04L, 0xFF166534L,
            0xFF365314L, 0xFF0F766EL, 0xFF0E7490L, 0xFF1E40AFL,
            0xFF6D28D9L, 0xFF7E22CEL, 0xFF9D174DL, 0xFFBE123CL
        )
    }
    val paletteLabels = listOf(
        stringResource(R.string.palette_core),
        stringResource(R.string.palette_bright),
        stringResource(R.string.palette_soft),
        stringResource(R.string.palette_deep)
    )
    val paletteColors = curatedColors.chunked(8).getOrElse(paletteGroup) { curatedColors.take(8) }
    val saturationBrightnessDescription = stringResource(R.string.color_picker_saturation_brightness)
    val hueDescription = stringResource(R.string.hue)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StudioSheetHeader(
                icon = Icons.Rounded.Palette,
                title = stringResource(R.string.color_studio),
                subtitle = stringResource(R.string.studio_subtitle_color)
            ) {
                Box(
                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(15.dp))
                        .background(Color(activeColorArgb.toInt()))
                        .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(15.dp))
                )
            }

            StudioSegmentedTabs(
                labels = listOf(
                    stringResource(R.string.tab_brush_ink),
                    stringResource(R.string.tab_canvas_paper),
                    stringResource(R.string.tab_ui_accent)
                ),
                selectedIndex = targetTab,
                onSelected = { index ->
                    onHapticTap()
                    targetTab = index
                    paletteGroup = 0
                }
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp))
                            .background(Color(activeColorArgb.toInt()))
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), RoundedCornerShape(13.dp))
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.color_selection), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(hexText, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            if (targetTab == 0 && recentColors.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(stringResource(R.string.recent_ink_colors), style = MaterialTheme.typography.titleSmall)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        recentColors.forEach { color ->
                            val hex = String.format("#%06X", color.toInt() and 0xFFFFFF)
                            ColorSwatchCircle(
                                color = Color(color.toInt()),
                                selected = color == selectedBrushColorArgb,
                                contentDescription = stringResource(R.string.color_swatch_description, hex),
                                onClick = {
                                    onHapticTap()
                                    syncFromColor(color)
                                    applyColor(color)
                                },
                                modifier = Modifier.size(42.dp)
                            )
                        }
                    }
                }
            }

            if (targetTab == 0) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.favorites), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onToggleFavoriteColor(selectedBrushColorArgb) }) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(
                                if (selectedBrushColorArgb in favoriteColors) R.string.remove_favorite
                                else R.string.favorite_current_color
                            ))
                        }
                    }
                    if (favoriteColors.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            favoriteColors.forEach { color ->
                                val hex = String.format("#%06X", color.toInt() and 0xFFFFFF)
                                ColorSwatchCircle(
                                    color = Color(color.toInt()),
                                    selected = color == selectedBrushColorArgb,
                                    contentDescription = stringResource(R.string.color_swatch_description, hex),
                                    onClick = {
                                        onHapticTap()
                                        syncFromColor(color)
                                        applyColor(color)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.studio_palette), style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    paletteLabels.forEachIndexed { index, label ->
                        FilterChip(
                            selected = paletteGroup == index,
                            onClick = {
                                onHapticTap()
                                paletteGroup = index
                            },
                            label = { Text(label) }
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    paletteColors.forEach { color ->
                        val hex = String.format("#%06X", color.toInt() and 0xFFFFFF)
                        ColorSwatchCircle(
                            color = Color(color.toInt()),
                            selected = color == activeColorArgb,
                            contentDescription = stringResource(R.string.color_swatch_description, hex),
                            onClick = {
                                onHapticTap()
                                syncFromColor(color)
                                applyColor(color)
                            },
                            modifier = Modifier.size(46.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(stringResource(R.string.custom_color_mixer), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.color_mixer_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Box(
                    modifier = Modifier.fillMaxWidth().height(156.dp).clip(RoundedCornerShape(16.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .semantics { contentDescription = saturationBrightnessDescription }
                        .pointerInput(hue) {
                            detectTapGestures { offset ->
                                val newSat = (offset.x / size.width).coerceIn(0f, 1f)
                                val newValue = 1f - (offset.y / size.height).coerceIn(0f, 1f)
                                sat = newSat
                                value = newValue
                                applyHsv(hue, newSat, newValue)
                            }
                        }
                        .pointerInput(hue) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val newSat = (change.position.x / size.width).coerceIn(0f, 1f)
                                val newValue = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                                sat = newSat
                                value = newValue
                                applyHsv(hue, newSat, newValue)
                            }
                        }
                ) {
                    val hueColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(brush = Brush.horizontalGradient(listOf(Color.White, hueColor)))
                        drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        val cx = sat * size.width
                        val cy = (1f - value) * size.height
                        drawCircle(Color.Black.copy(alpha = 0.72f), radius = 13f, center = Offset(cx, cy), style = Stroke(width = 2f))
                        drawCircle(Color.White, radius = 9f, center = Offset(cx, cy), style = Stroke(width = 3f))
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.hue), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Text("${hue.roundToInt()}°", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(
                    modifier = Modifier.fillMaxWidth().height(30.dp).clip(CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), CircleShape)
                        .semantics { contentDescription = hueDescription }
                        .pointerInput(sat, value) {
                            detectTapGestures { offset ->
                                val newHue = (offset.x / size.width).coerceIn(0f, 1f) * 360f
                                hue = newHue
                                applyHsv(newHue, sat, value)
                            }
                        }
                        .pointerInput(sat, value) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val newHue = (change.position.x / size.width).coerceIn(0f, 1f) * 360f
                                hue = newHue
                                applyHsv(newHue, sat, value)
                            }
                        }
                ) {
                    val rainbow = remember {
                        listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                    }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(brush = Brush.horizontalGradient(rainbow))
                        val markerX = (hue / 360f) * size.width
                        drawCircle(Color.Black.copy(alpha = 0.7f), radius = 10f, center = Offset(markerX, size.height / 2f), style = Stroke(width = 2f))
                        drawCircle(Color.White, radius = 7f, center = Offset(markerX, size.height / 2f), style = Stroke(width = 3f))
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                            .background(Color(activeColorArgb.toInt()))
                            .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    )
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { input ->
                            hexText = input.uppercase().take(7)
                            val clean = hexText.removePrefix("#")
                            if (clean.length == 6) {
                                clean.toLongOrNull(16)?.let { rgb ->
                                    val argb = 0xFF000000L or rgb
                                    syncFromColor(argb)
                                    applyColor(argb)
                                }
                            }
                        },
                        label = { Text(stringResource(R.string.hex_color)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun ColorSwatchCircle(
    color: Color,
    selected: Boolean,
    contentDescription: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(color)
            .border(if (selected) 3.dp else 1.dp, borderColor, CircleShape)
            .semantics { contentDescription?.let { this.contentDescription = it } }
            .clickable(onClick = onClick)
    ) {
        if (selected) {
            val lum = 0.299f * color.red + 0.587f * color.green + 0.114f * color.blue
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = stringResource(R.string.selected),
                tint = if (lum > 0.6f) Color.Black else Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

fun brushIcon(brush: BrushType): ImageVector = when (brush) {
    BrushType.PEN -> Icons.Rounded.Create
    BrushType.MARKER -> Icons.Rounded.Brush
    BrushType.CALLIGRAPHY -> Icons.Rounded.Gesture
    BrushType.SPRAY -> Icons.Rounded.BlurOn
    BrushType.DASHED -> Icons.Rounded.MoreHoriz
    BrushType.GLOW -> Icons.Rounded.AutoAwesome
    BrushType.GRADIENT -> Icons.Rounded.Gradient
    BrushType.ERASER -> Icons.Rounded.AutoFixOff
}

fun shapeIcon(shape: ShapeTool): ImageVector = when (shape) {
    ShapeTool.FREEHAND -> Icons.AutoMirrored.Rounded.ShowChart
    ShapeTool.LINE -> Icons.Rounded.HorizontalRule
    ShapeTool.RECTANGLE -> Icons.Rounded.CropSquare
    ShapeTool.CIRCLE -> Icons.Rounded.Circle
    ShapeTool.POLYGON -> Icons.Rounded.Hexagon
    ShapeTool.STAR -> Icons.Rounded.Star
    ShapeTool.ARROW -> Icons.AutoMirrored.Rounded.ArrowForward
}
