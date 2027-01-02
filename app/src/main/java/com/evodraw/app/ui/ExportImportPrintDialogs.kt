package com.evodraw.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Polyline
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.evodraw.app.model.PrintColorOption
import com.evodraw.app.model.PrintOptions
import com.evodraw.app.model.PrintOrientationMode
import com.evodraw.app.model.PrintPaperSize
import com.evodraw.app.model.PrintScaleMode
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import com.evodraw.app.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportImportSheet(
    hasBackgroundBitmap: Boolean,
    backgroundImageAlpha: Float,
    onSavePngGallery: () -> Unit,
    onSharePng: () -> Unit,
    onExportPngAs: () -> Unit,
    onExportJpegAs: () -> Unit,
    onExportSvg: () -> Unit,
    onExportPdf: () -> Unit,
    onExportPsd: () -> Unit,
    onExportGif: () -> Unit,
    onExportProjectJson: () -> Unit,
    onShareProject: () -> Unit,
    onImportProjectJson: () -> Unit,
    onImportBackgroundImage: () -> Unit,
    onBackgroundAlphaChange: (Float) -> Unit,
    onRemoveBackgroundImage: () -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            StudioSheetHeader(
                icon = Icons.Rounded.SaveAlt,
                title = stringResource(R.string.export_import),
                subtitle = stringResource(R.string.studio_subtitle_export)
            )

            // Quick primary actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        onHapticTap()
                        onSavePngGallery()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.save_png))
                }
                OutlinedButton(
                    onClick = {
                        onHapticTap()
                        onSharePng()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.share))
                }
            }

            // Export formats card
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.export_file_as), style = MaterialTheme.typography.titleSmall)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        SheetActionRow(
                            icon = Icons.Rounded.SaveAlt,
                            title = stringResource(R.string.png_image),
                            subtitle = stringResource(R.string.lossless_quality_with_full_detail),
                            onClick = {
                                onHapticTap()
                                onExportPngAs()
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )
                        SheetActionRow(
                            icon = Icons.Rounded.SaveAlt,
                            title = stringResource(R.string.jpeg_image),
                            subtitle = stringResource(R.string.smaller_file_size_for_sharing),
                            onClick = {
                                onHapticTap()
                                onExportJpegAs()
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )
                        SheetActionRow(
                            icon = Icons.Rounded.Polyline,
                            title = stringResource(R.string.svg_vector),
                            subtitle = stringResource(R.string.scalable_vector_for_other_apps),
                            onClick = {
                                onHapticTap()
                                onExportSvg()
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )
                        SheetActionRow(
                            icon = Icons.Rounded.PictureAsPdf,
                            title = stringResource(R.string.pdf_document),
                            subtitle = stringResource(R.string.single_page_pdf_for_printing),
                            onClick = {
                                onHapticTap()
                                onExportPdf()
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )
                        SheetActionRow(
                            icon = Icons.Rounded.SaveAlt,
                            title = stringResource(R.string.psd_document),
                            subtitle = stringResource(R.string.psd_document_subtitle),
                            onClick = {
                                onHapticTap()
                                onExportPsd()
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )
                        SheetActionRow(
                            icon = Icons.Rounded.Movie,
                            title = stringResource(R.string.gif_animation),
                            subtitle = stringResource(R.string.gif_animation_subtitle),
                            onClick = {
                                onHapticTap()
                                onExportGif()
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )
                        SheetActionRow(
                            icon = Icons.Rounded.Code,
                            title = stringResource(R.string.editable_project_evodraw),
                            subtitle = stringResource(R.string.save_strokes_to_continue_editing_later),
                            onClick = {
                                onHapticTap()
                                onExportProjectJson()
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )
                        SheetActionRow(
                            icon = Icons.Rounded.Share,
                            title = stringResource(R.string.share_project_file),
                            subtitle = stringResource(R.string.send_the_evodraw_file_to_another_app_or_device),
                            onClick = {
                                onHapticTap()
                                onShareProject()
                            }
                        )
                    }
                }
            }

            // Import card
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.import_into_canvas), style = MaterialTheme.typography.titleSmall)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        SheetActionRow(
                            icon = Icons.Rounded.FileOpen,
                            title = stringResource(R.string.evodraw_project_evodraw),
                            subtitle = stringResource(R.string.replace_or_merge_saved_strokes),
                            onClick = {
                                onHapticTap()
                                onImportProjectJson()
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )
                        SheetActionRow(
                            icon = Icons.Rounded.Image,
                            title = stringResource(R.string.background_reference_image),
                            subtitle = stringResource(R.string.trace_or_sketch_over_a_photo),
                            onClick = {
                                onHapticTap()
                                onImportBackgroundImage()
                            }
                        )
                    }
                }
            }

            if (hasBackgroundBitmap) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(R.string.reference_image_opacity, (backgroundImageAlpha * 100).roundToInt()),
                                style = MaterialTheme.typography.titleSmall
                            )
                            TextButton(onClick = {
                                onHapticTap()
                                onRemoveBackgroundImage()
                            }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.remove))
                            }
                        }
                        Slider(
                            value = backgroundImageAlpha,
                            onValueChange = onBackgroundAlphaChange,
                            valueRange = 0.1f..1f
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrintOptionsDialog(
    printOptions: PrintOptions,
    previewBitmap: Bitmap?,
    onUpdateOptions: ((PrintOptions) -> PrintOptions) -> Unit,
    onConfirmPrint: () -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Print,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Text(stringResource(R.string.print_options), style = MaterialTheme.typography.titleLarge)
            }

            if (previewBitmap != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.print_preview),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        )
                    }
                }
            }

            SegmentedOptionRow(
                title = stringResource(R.string.page_scaling),
                options = PrintScaleMode.entries.map { stringResource(it.label) },
                selectedIndex = PrintScaleMode.entries.indexOf(printOptions.scaleMode),
                onSelect = { idx ->
                    onHapticTap()
                    onUpdateOptions { it.copy(scaleMode = PrintScaleMode.entries[idx]) }
                }
            )

            SegmentedOptionRow(
                title = stringResource(R.string.orientation),
                options = PrintOrientationMode.entries.map { stringResource(it.label) },
                selectedIndex = PrintOrientationMode.entries.indexOf(printOptions.orientation),
                onSelect = { idx ->
                    onHapticTap()
                    onUpdateOptions { it.copy(orientation = PrintOrientationMode.entries[idx]) }
                }
            )

            SegmentedOptionRow(
                title = stringResource(R.string.paper_size),
                options = PrintPaperSize.entries.map { stringResource(it.label) },
                selectedIndex = PrintPaperSize.entries.indexOf(printOptions.paperSize),
                onSelect = { idx ->
                    onHapticTap()
                    onUpdateOptions { it.copy(paperSize = PrintPaperSize.entries[idx]) }
                }
            )

            SegmentedOptionRow(
                title = stringResource(R.string.color_output),
                options = PrintColorOption.entries.map { stringResource(it.label) },
                selectedIndex = PrintColorOption.entries.indexOf(printOptions.colorMode),
                onSelect = { idx ->
                    onHapticTap()
                    onUpdateOptions { it.copy(colorMode = PrintColorOption.entries[idx]) }
                }
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(stringResource(R.string.include_paper_grid), style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Turn off to print on plain white and save ink",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = printOptions.includeCanvasBackground,
                        onCheckedChange = { checked ->
                            onHapticTap()
                            onUpdateOptions { it.copy(includeCanvasBackground = checked) }
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onHapticTap()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = {
                        onHapticTap()
                        onConfirmPrint()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.print))
                }
            }
        }
    }
}

@Composable
private fun SegmentedOptionRow(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                options.forEachIndexed { idx, label ->
                    val selected = idx == selectedIndex
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                        shadowElevation = if (selected) 2.dp else 0.dp,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(idx) }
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
}
