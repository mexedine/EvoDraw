package com.evodraw.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.evodraw.app.R
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.StrokePoint
import com.evodraw.app.model.brush.BrushCategory
import com.evodraw.app.model.brush.BrushRegistry
import com.evodraw.app.model.brush.BrushSpec
import com.evodraw.app.model.brush.CompositeSpec
import com.evodraw.app.model.brush.Curve
import com.evodraw.app.model.brush.DynamicSpec
import com.evodraw.app.model.brush.DynamicsSpec
import com.evodraw.app.model.brush.PathSpec
import com.evodraw.app.model.brush.StampBlend
import com.evodraw.app.model.brush.TipShape
import com.evodraw.app.model.brush.TipSpec
import kotlin.math.roundToInt

/**
 * Custom brush maker: every engine parameter is reachable here, and the preview draws through the
 * real stamp engine so the sheet shows exactly what the canvas will paint.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrushMakerSheet(
    initial: BrushSpec,
    strokeColorArgb: Long,
    brushSize: Float,
    brushAlpha: Float,
    onSave: (BrushSpec) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember { mutableStateOf(initial) }
    var name by remember { mutableStateOf(initial.name) }

    // The preview resolves its brush through the registry, so publish the draft there first
    val previewId = "draft.preview"
    val preview = draft.copy(id = previewId, name = name.ifBlank { "Brush" })
    BrushRegistry.register(preview)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(stringResource(R.string.brush_maker_title), style = MaterialTheme.typography.titleLarge)

            Surface(
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            ) {
                val context = LocalContext.current
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                ) {
                    drawEvoStroke(
                        context,
                        DrawStroke(
                            id = PREVIEW_STROKE_ID,
                            points = listOf(
                                StrokePoint(size.width * 0.08f, size.height * 0.72f, 0.25f),
                                StrokePoint(size.width * 0.32f, size.height * 0.28f, 0.6f),
                                StrokePoint(size.width * 0.62f, size.height * 0.74f, 0.9f),
                                StrokePoint(size.width * 0.92f, size.height * 0.3f, 1f)
                            ),
                            colorArgb = strokeColorArgb,
                            strokeWidth = brushSize,
                            alpha = brushAlpha,
                            brushType = BrushType.PEN,
                            brushId = previewId
                        )
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.brush_maker_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            SectionTitle("Tip")
            ChipRow(
                options = TipShape.entries.map { it.name },
                selected = draft.tip.shape.name,
                onSelect = { shape -> draft = draft.copy(tip = draft.tip.copy(shape = TipShape.valueOf(shape))) }
            )
            SliderRow("Size", draft.tip.size, 0.05f, 4f) { draft = draft.copy(tip = draft.tip.copy(size = it)) }
            SliderRow("Hardness", draft.tip.hardness, 0f, 1f) { draft = draft.copy(tip = draft.tip.copy(hardness = it)) }
            SliderRow("Aspect", draft.tip.aspect, 0.1f, 6f) { draft = draft.copy(tip = draft.tip.copy(aspect = it)) }
            SliderRow("Angle", draft.tip.angleDeg, -90f, 90f) { draft = draft.copy(tip = draft.tip.copy(angleDeg = it)) }
            SliderRow("Roundness", draft.tip.roundness, 0f, 1f) { draft = draft.copy(tip = draft.tip.copy(roundness = it)) }
            SliderRow("Tip alpha", draft.tip.alpha, 0.05f, 1f) { draft = draft.copy(tip = draft.tip.copy(alpha = it)) }
            if (draft.tip.shape == TipShape.TEXTURE) {
                Text("Mask", style = MaterialTheme.typography.labelLarge)
                val masks = listOf("default", "chalk", "charcoal", "watercolor", "pastel", "drybrush", "inkwash", "paper", "canvas")
                ChipRow(
                    options = masks,
                    selected = draft.tip.maskId ?: "default",
                    onSelect = { mask -> draft = draft.copy(tip = draft.tip.copy(maskId = mask)) }
                )
            }
            if (draft.tip.shape == TipShape.POLYGON) {
                SliderRow("Sides", draft.tip.polygonSides.toFloat(), 3f, 12f) {
                    draft = draft.copy(tip = draft.tip.copy(polygonSides = it.roundToInt()))
                }
            }
            if (draft.tip.shape == TipShape.STAR) {
                SliderRow("Star points", draft.tip.starPoints.toFloat(), 3f, 12f) {
                    draft = draft.copy(tip = draft.tip.copy(starPoints = it.roundToInt()))
                }
            }

            SectionTitle("Path")
            SliderRow("Spacing", draft.path.spacing, 0.02f, 2f) { draft = draft.copy(path = draft.path.copy(spacing = it)) }
            SliderRow("Min spacing px", draft.path.minSpacingPx, 0.25f, 8f) {
                draft = draft.copy(path = draft.path.copy(minSpacingPx = it))
            }
            SliderRow("Taper in", draft.path.taperIn, 0f, 0.9f) { draft = draft.copy(path = draft.path.copy(taperIn = it)) }
            SliderRow("Taper out", draft.path.taperOut, 0f, 0.9f) { draft = draft.copy(path = draft.path.copy(taperOut = it)) }
            SliderRow("Scatter radius", draft.path.scatterRadius, 0f, 2f) {
                draft = draft.copy(path = draft.path.copy(scatterRadius = it))
            }
            SliderRow("Scatter count", draft.path.scatterCount.toFloat(), 1f, 8f) {
                draft = draft.copy(path = draft.path.copy(scatterCount = it.roundToInt()))
            }
            SliderRow("Jitter along path", draft.path.jitterAlongPath, 0f, 1.5f) {
                draft = draft.copy(path = draft.path.copy(jitterAlongPath = it))
            }
            ToggleRow("Rotate to stroke", draft.path.rotateToStroke) {
                draft = draft.copy(path = draft.path.copy(rotateToStroke = it))
            }

            SectionTitle("Dynamics")
            DynamicEditor("Size", draft.dynamics.size) { draft = draft.copy(dynamics = draft.dynamics.copy(size = it)) }
            DynamicEditor("Flow", draft.dynamics.flow) { draft = draft.copy(dynamics = draft.dynamics.copy(flow = it)) }
            DynamicEditor("Opacity", draft.dynamics.opacity) { draft = draft.copy(dynamics = draft.dynamics.copy(opacity = it)) }
            DynamicEditor("Angle", draft.dynamics.angle) { draft = draft.copy(dynamics = draft.dynamics.copy(angle = it)) }
            DynamicEditor("Scatter", draft.dynamics.scatter) { draft = draft.copy(dynamics = draft.dynamics.copy(scatter = it)) }

            SectionTitle("Composite")
            ChipRow(
                options = StampBlend.entries.map { it.name },
                selected = draft.composite.blend.name,
                onSelect = { blend ->
                    draft = draft.copy(composite = draft.composite.copy(blend = StampBlend.valueOf(blend)))
                }
            )
            SliderRow("Flow", draft.composite.flow, 0.05f, 1f) {
                draft = draft.copy(composite = draft.composite.copy(flow = it))
            }
            ToggleRow("Buildup", draft.composite.buildup) {
                draft = draft.copy(composite = draft.composite.copy(buildup = it))
            }
            ToggleRow("Eraser", draft.eraser) { draft = draft.copy(eraser = it) }

            SectionTitle("Category")
            ChipRow(
                options = BrushCategory.entries.map { it.name },
                selected = draft.category.name,
                onSelect = { category -> draft = draft.copy(category = BrushCategory.valueOf(category)) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val id = if (initial.id.startsWith("user.")) initial.id else newUserId(name)
                        onSave(draft.copy(id = id, name = name.ifBlank { "Custom brush" }))
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(stringResource(R.string.brush_maker_save)) }
                if (initial.id.startsWith("user.")) {
                    TextButton(onClick = { onDelete(initial.id) }) { Text(stringResource(R.string.delete_generic)) }
                }
                TextButton(onClick = { draft = initial.copy(); name = initial.name }) { Text(stringResource(R.string.brush_maker_reset)) }
            }
        }
    }
}

private const val PREVIEW_STROKE_ID = 424242L

internal fun newUserId(name: String): String {
    val slug = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "brush" }
    return "user.$slug.${System.currentTimeMillis()}"
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun ChipRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (option in options) {
            FilterChip(selected = option == selected, onClick = { onSelect(option) }, label = { Text(option) })
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(String.format("%.2f", value), style = MaterialTheme.typography.bodySmall)
        }
        Slider(value = value.coerceIn(min, max), onValueChange = onChange, valueRange = min..max)
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

@Composable
private fun DynamicEditor(label: String, dynamic: DynamicSpec, onChange: (DynamicSpec) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SliderRow("$label base", dynamic.base, 0f, 4f) { onChange(dynamic.copy(base = it)) }
        SliderRow("$label random", dynamic.random, 0f, 1f) { onChange(dynamic.copy(random = it)) }
        // Pressure curve endpoints: the two control points a designer actually reasons about
        val pressure = dynamic.pressure
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(
                onClick = { onChange(dynamic.copy(pressure = null)) },
                label = { Text(stringResource(R.string.no_pressure)) }
            )
            AssistChip(
                onClick = { onChange(dynamic.copy(pressure = Curve(listOf(0.35f, 1f)))) },
                label = { Text(stringResource(R.string.soft_pressure)) }
            )
            AssistChip(
                onClick = {
                    val low = pressure?.values?.firstOrNull() ?: 0.6f
                    onChange(dynamic.copy(pressure = Curve(listOf(low, 1f))))
                },
                label = { Text(stringResource(R.string.pressure)) }
            )
        }
    }
}
