package com.evodraw.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.evodraw.app.model.PrintColorOption
import com.evodraw.app.model.PrintOptions
import com.evodraw.app.model.PrintOrientationMode
import com.evodraw.app.model.PrintScaleMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportImportSheet(
    hasBackgroundBitmap: Boolean,
    backgroundImageAlpha: Float,
    onSavePngGallery: () -> Unit,
    onSharePng: () -> Unit,
    onExportPngAs: () -> Unit,
    onExportJpegAs: () -> Unit,
    onExportProjectJson: () -> Unit,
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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Export & Import", style = MaterialTheme.typography.titleLarge)

            Text("Export Artwork", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        onHapticTap()
                        onSavePngGallery()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save PNG")
                }
                OutlinedButton(
                    onClick = {
                        onHapticTap()
                        onSharePng()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onHapticTap()
                        onExportPngAs()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PNG As...")
                }
                OutlinedButton(
                    onClick = {
                        onHapticTap()
                        onExportJpegAs()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("JPEG As...")
                }
            }

            OutlinedButton(
                onClick = {
                    onHapticTap()
                    onExportProjectJson()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Export Editable Project (.evodraw)")
            }

            HorizontalDivider()

            Text("Import Into Canvas", style = MaterialTheme.typography.titleSmall)

            OutlinedButton(
                onClick = {
                    onHapticTap()
                    onImportProjectJson()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Import EvoDraw Project (.evodraw)")
            }

            OutlinedButton(
                onClick = {
                    onHapticTap()
                    onImportBackgroundImage()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Import Background / Reference Image")
            }

            if (hasBackgroundBitmap) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Image Opacity (${(backgroundImageAlpha * 100).roundToInt()}%)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(onClick = {
                            onHapticTap()
                            onRemoveBackgroundImage()
                        }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove")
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

@Composable
fun PrintOptionsDialog(
    printOptions: PrintOptions,
    previewBitmap: Bitmap?,
    onUpdateOptions: ((PrintOptions) -> PrintOptions) -> Unit,
    onConfirmPrint: () -> Unit,
    onHapticTap: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Print, contentDescription = null) },
        title = { Text("Print Options") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Print preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                    )
                }

                Text("Page Scaling", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrintScaleMode.entries.forEach { mode ->
                        FilterChip(
                            selected = printOptions.scaleMode == mode,
                            onClick = {
                                onHapticTap()
                                onUpdateOptions { it.copy(scaleMode = mode) }
                            },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Text("Orientation", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrintOrientationMode.entries.forEach { mode ->
                        FilterChip(
                            selected = printOptions.orientation == mode,
                            onClick = {
                                onHapticTap()
                                onUpdateOptions { it.copy(orientation = mode) }
                            },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Text("Color Output", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrintColorOption.entries.forEach { mode ->
                        FilterChip(
                            selected = printOptions.colorMode == mode,
                            onClick = {
                                onHapticTap()
                                onUpdateOptions { it.copy(colorMode = mode) }
                            },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Include Paper & Grid", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Off prints on plain white to save ink",
                            style = MaterialTheme.typography.bodyMedium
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
        },
        confirmButton = {
            Button(onClick = {
                onHapticTap()
                onConfirmPrint()
            }) {
                Text("Print")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onHapticTap()
                onDismiss()
            }) {
                Text("Cancel")
            }
        }
    )
}
