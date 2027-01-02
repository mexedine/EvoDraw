package com.evodraw.app.ui

import android.graphics.Bitmap

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.evodraw.app.R
import com.evodraw.app.io.EvoBitmapRenderer
import com.evodraw.app.model.Layer
import com.evodraw.app.model.BlendMode
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayersSheet(
    layers: List<Layer>,
    activeLayerId: Long,
    documentSize: IntSize,
    // Matches the top-bar button size so large-touch-targets mode applies here too
    touchTargetSize: Dp = 34.dp,
    onSelectLayer: (Long) -> Unit,
    onToggleVisible: (Long, Boolean) -> Unit,
    onSetOpacity: (Long, Float) -> Unit,
    onSetBlendMode: (Long, BlendMode) -> Unit,
    onMoveLayer: (Long, Int) -> Unit,
    onDuplicateLayer: (Long) -> Unit,
    onRemoveLayer: (Long) -> Unit,
    onAddLayer: () -> Unit,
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
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudioSheetHeader(
                icon = Icons.Rounded.Layers,
                title = stringResource(R.string.layers),
                subtitle = stringResource(R.string.studio_subtitle_layers)
            )

            // Topmost layer first (layers are stored bottom-to-top)
            layers.reversed().forEachIndexed { displayIndex, layer ->
                val isActive = layer.id == activeLayerId
                Surface(
                    color = if (isActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isActive) 2.dp else 1.dp,
                            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onHapticTap()
                            onSelectLayer(layer.id)
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        LayerThumbnail(
                            layer = layer,
                            documentSize = documentSize,
                            modifier = Modifier.padding(end = 10.dp)
                        )
                        IconButton(
                            onClick = {
                                onHapticTap()
                                onToggleVisible(layer.id, !layer.visible)
                            },
                            modifier = Modifier.size(touchTargetSize)
                        ) {
                            Icon(
                                imageVector = if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = stringResource(R.string.toggle_layer_visibility),
                                tint = if (layer.visible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = layer.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.layer_stroke_count, layer.strokes.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onHapticTap(); onMoveLayer(layer.id, +1) },
                            enabled = displayIndex > 0,
                            modifier = Modifier.size(touchTargetSize)
                        ) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = stringResource(R.string.move_layer_up))
                        }
                        IconButton(
                            onClick = { onHapticTap(); onMoveLayer(layer.id, -1) },
                            enabled = displayIndex < layers.size - 1,
                            modifier = Modifier.size(touchTargetSize)
                        ) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = stringResource(R.string.move_layer_down))
                        }
                        IconButton(
                            onClick = { onHapticTap(); onDuplicateLayer(layer.id) },
                            modifier = Modifier.size(touchTargetSize)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.duplicate_layer))
                        }
                        IconButton(
                            onClick = { onHapticTap(); onRemoveLayer(layer.id) },
                            enabled = layers.size > 1,
                            modifier = Modifier.size(touchTargetSize)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.delete_layer))
                        }
                    }
                }

                if (isActive) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                stringResource(R.string.layer_opacity),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                "${(layer.opacity * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = layer.opacity,
                            onValueChange = { onSetOpacity(layer.id, it) },
                            valueRange = 0.05f..1f
                        )

                        // Blend mode dropdown (compositing over the layers below)
                        var blendMenuExpanded by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(R.string.layer_blend_mode),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Box {
                                TextButton(onClick = { blendMenuExpanded = true }) {
                                    Text(stringResource(layer.blendMode.label))
                                }
                                DropdownMenu(
                                    expanded = blendMenuExpanded,
                                    onDismissRequest = { blendMenuExpanded = false }
                                ) {
                                    BlendMode.entries.forEach { mode ->
                                        DropdownMenuItem(
                                            text = { Text(stringResource(mode.label)) },
                                            onClick = {
                                                blendMenuExpanded = false
                                                onHapticTap()
                                                onSetBlendMode(layer.id, mode)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onHapticTap()
                    onAddLayer()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.add_layer))
            }
        }
    }
}

/**
 * Small live preview of a layer, rasterized off the UI thread at thumbnail size.
 * Hidden or empty layers show a placeholder icon instead (renderLayerToBitmap
 * returns null for them). Bitmaps are intentionally not recycled: the GC owns them,
 * matching EvoLayerBitmapCache's policy.
 */
@Composable
private fun LayerThumbnail(
    layer: Layer,
    documentSize: IntSize,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmap = remember(layer, documentSize) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(layer, documentSize) {
        bitmap.value = withContext(Dispatchers.Default) {
            if (layer.visible && (layer.strokes.isNotEmpty() || layer.texts.isNotEmpty())) {
                EvoBitmapRenderer.renderLayerToBitmap(
                    context,
                    layer,
                    viewW = documentSize.width,
                    viewH = documentSize.height,
                    docW = documentSize.width,
                    docH = documentSize.height,
                    maxEdge = 96
                )
            } else {
                null
            }
        }
    }
    Box(
        modifier = modifier
            .size(width = 48.dp, height = 36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap.value
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = stringResource(R.string.layer_thumbnail, layer.name),
                contentScale = ContentScale.Fit,
                modifier = Modifier.matchParentSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Layers,
                contentDescription = stringResource(R.string.layer_thumbnail_empty, layer.name),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
