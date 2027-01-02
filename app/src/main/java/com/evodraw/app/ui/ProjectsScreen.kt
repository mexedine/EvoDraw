package com.evodraw.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import com.evodraw.app.R
import com.evodraw.app.data.ProjectMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class CanvasPreset(
    val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val note: String
)

private val canvasPresets = listOf(
    CanvasPreset("portrait", "Portrait", 1080, 1920, "Phone artwork"),
    CanvasPreset("square", "Square", 2048, 2048, "Social and icons"),
    CanvasPreset("landscape", "Landscape", 1920, 1080, "Wide illustration"),
    CanvasPreset("wallpaper", "Wallpaper", 1440, 2560, "Tall backgrounds"),
    CanvasPreset("comic", "Comic page", 1600, 2400, "Panels and pages"),
    CanvasPreset("photo", "Photo", 1600, 1200, "4:3 composition"),
    CanvasPreset("relax", "Relax Canvas", 1200, 1600, "Soft, stress-free drawing size"),
    CanvasPreset("sketchbook", "Sketchbook", 1000, 1400, "Natural notebook feel")
)

/**
 * Projects home screen: the on-device library of saved .evodraw projects with thumbnails,
 * plus entry points to continue the current (autosaved) drawing or start a new one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsScreen(
    projects: List<ProjectMeta>,
    hasCurrentDrawing: Boolean,
    initialCanvasSize: IntSize,
    onContinue: () -> Unit,
    onNewDrawing: (IntSize) -> Unit,
    onOpenProject: (ProjectMeta) -> Unit,
    onSaveCurrent: (String) -> Unit,
    onRename: (ProjectMeta, String) -> Unit,
    onDelete: (ProjectMeta) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var showSaveDialog by remember { mutableStateOf(false) }
    var showCanvasDialog by rememberSaveable { mutableStateOf(false) }
    var selectedCanvasPreset by rememberSaveable { mutableStateOf("portrait") }
    var customCanvasWidth by remember(initialCanvasSize) { mutableStateOf(initialCanvasSize.width.toString()) }
    var customCanvasHeight by remember(initialCanvasSize) { mutableStateOf(initialCanvasSize.height.toString()) }
    var renameTarget by remember { mutableStateOf<ProjectMeta?>(null) }
    var deleteTarget by remember { mutableStateOf<ProjectMeta?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.projects_home)) },
                actions = {
                    IconButton(
                        onClick = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove); showSaveDialog = true },
                        enabled = hasCurrentDrawing
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = stringResource(R.string.save_to_projects))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    selectedCanvasPreset = canvasPresets.firstOrNull {
                        it.width == initialCanvasSize.width && it.height == initialCanvasSize.height
                    }?.id ?: "custom"
                    customCanvasWidth = initialCanvasSize.width.toString()
                    customCanvasHeight = initialCanvasSize.height.toString()
                    showCanvasDialog = true
                }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.new_drawing))
                }
                if (hasCurrentDrawing) {
                    OutlinedButton(onClick = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove); onContinue() }) {
                        Text(stringResource(R.string.continue_drawing))
                    }
                }
            }

            if (projects.isEmpty()) {
                Text(
                    stringResource(R.string.empty_projects),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 24.dp)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 150.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(projects, key = { it.id }) { meta ->
                        ProjectCard(
                            meta = meta,
                            onClick = { onOpenProject(meta) },
                            onRename = { renameTarget = meta },
                            onDelete = { deleteTarget = meta }
                        )
                    }
                }
            }
        }
    }

    if (showCanvasDialog) {
        val preset = canvasPresets.firstOrNull { it.id == selectedCanvasPreset }
        val width = if (selectedCanvasPreset == "custom") customCanvasWidth.toIntOrNull() else preset?.width
        val height = if (selectedCanvasPreset == "custom") customCanvasHeight.toIntOrNull() else preset?.height
        val validSize = width != null && height != null && width in 64..8192 && height in 64..8192

        AlertDialog(
            onDismissRequest = { showCanvasDialog = false },
            title = { Text(stringResource(R.string.new_canvas)) },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(stringResource(R.string.choose_a_starting_size), style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)

                    canvasPresets.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { item ->
                                CanvasPresetCard(
                                    preset = item,
                                    selected = selectedCanvasPreset == item.id,
                                    modifier = Modifier.weight(1f),
                                    onClick = { selectedCanvasPreset = item.id }
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }

                    CanvasCustomPresetCard(
                        selected = selectedCanvasPreset == "custom",
                        onClick = { selectedCanvasPreset = "custom" }
                    )

                    if (selectedCanvasPreset == "custom") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = customCanvasWidth,
                                onValueChange = { customCanvasWidth = it.filter { char -> char.isDigit() }.take(4) },
                                modifier = Modifier.weight(1f),
                                label = { Text(stringResource(R.string.width_px)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                            OutlinedTextField(
                                value = customCanvasHeight,
                                onValueChange = { customCanvasHeight = it.filter { char -> char.isDigit() }.take(4) },
                                modifier = Modifier.weight(1f),
                                label = { Text(stringResource(R.string.height_px)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    } else if (preset != null) {
                        Text("${preset.width} × ${preset.height} px",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Text(stringResource(R.string.supported_dimensions),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = validSize,
                    onClick = {
                        val w = width
                        val h = height
                        if (w != null && h != null && w in 64..8192 && h in 64..8192) {
                            onNewDrawing(IntSize(w, h))
                            showCanvasDialog = false
                        }
                    }
                ) { Text(stringResource(R.string.create_canvas)) }
            },
            dismissButton = {
                TextButton(onClick = { showCanvasDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showSaveDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(stringResource(R.string.save_to_projects)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.project_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveCurrent(name)
                    showSaveDialog = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    renameTarget?.let { meta ->
        var name by remember(meta.id) { mutableStateOf(meta.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.rename_project)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.project_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = { onRename(meta, name); renameTarget = null }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    deleteTarget?.let { meta ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.delete_project)) },
            text = { Text(stringResource(R.string.delete_project_confirm, meta.name)) },
            confirmButton = {
                TextButton(onClick = { onDelete(meta); deleteTarget = null }) { Text(stringResource(R.string.delete_project)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun CanvasPresetCard(
    preset: CanvasPreset,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(14.dp)
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Row(Modifier.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
            CanvasPaperPreview(preset.width, preset.height)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    preset.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )
                Text(
                    "${preset.width} × ${preset.height}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    preset.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CanvasCustomPresetCard(selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(14.dp)
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Edit, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(stringResource(R.string.custom_size), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                Text(
                    "Set your own width and height",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CanvasPaperPreview(width: Int, height: Int) {
    val landscape = width > height
    Box(
        Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .width(if (landscape) 32.dp else 23.dp)
                .height(if (landscape) 23.dp else 32.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White)
                .border(1.dp, Color(0xFFB8B8B8), RoundedCornerShape(2.dp))
        )
    }
}

@Composable
private fun ProjectCard(
    meta: ProjectMeta,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ProjectThumbnail(meta = meta, contentDescription = stringResource(R.string.project_thumbnail, meta.name))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(meta.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    Text(
                        SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault()).format(Date(meta.modifiedTimeMs)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.project_options))
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.rename_project)) },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = { menuExpanded = false; onRename() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete_project)) },
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }
        }
    }
}

/** Decodes the stored thumbnail off the UI thread; falls back to a placeholder box. */
@Composable
private fun ProjectThumbnail(meta: ProjectMeta, contentDescription: String) {
    val context = LocalContext.current
    var bmp by remember(meta.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(meta.id) {
        bmp = withContext(Dispatchers.IO) {
            meta.thumbnailFile?.let { runCatching { BitmapFactory.decodeFile(it.absolutePath) }.getOrNull() }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            Image(
                bitmap = b.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(".evodraw", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
