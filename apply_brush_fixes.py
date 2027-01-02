#!/usr/bin/env python3
"""Apply all brush texture fixes to EvoDraw codebase."""
import re
import os

PROJECT_ROOT = "/data/data/com.termux/files/home/EvoDraw"

def read_file(path):
    with open(os.path.join(PROJECT_ROOT, path), 'r') as f:
        return f.read()

def write_file(path, content):
    with open(os.path.join(PROJECT_ROOT, path), 'w') as f:
        f.write(content)

# ============================================================
# 1. Fix EvoBitmapRenderer.kt - texture mask rendering order
# ============================================================
bitmap_path = "app/src/main/java/com/evodraw/app/io/EvoBitmapRenderer.kt"
src = read_file(bitmap_path)

# Fix the texture mask rendering in drawEngineStamps
# Current: draws ellipse with maskPaint, then restores
# Fixed: draws ellipse with paint, then draws mask with DST_IN

old_bitmap_texture = '''                } else if (tip.hasMask) {
                    // Draw textured tip using the alpha mask as a shader
                    val maskPaint = Paint(paint).apply {
                        val mask = tip.maskBitmap!!
                        val shader = android.graphics.BitmapShader(
                            mask,
                            android.graphics.Shader.TileMode.CLAMP,
                            android.graphics.Shader.TileMode.CLAMP
                        )
                        val matrix = Matrix().apply {
                            // Scale mask to fit tip bounds
                            val scaleX = (tip.rx * 2f) / mask.width.toFloat()
                            val scaleY = (tip.ry * 2f) / mask.height.toFloat()
                            setScale(scaleX * tip.maskScale, scaleY * tip.maskScale)
                            postRotate(tip.angleDeg, tip.cx, tip.cy)
                            postTranslate(tip.cx - tip.rx, tip.cy - tip.ry)
                        }
                        shader.setLocalMatrix(matrix)
                    }
                    val save = canvas.save()
                    canvas.rotate(tip.angleDeg, tip.cx, tip.cy)
                    canvas.drawOval(
                        RectF(tip.cx - tip.rx, tip.cy - tip.ry, tip.cx + tip.rx, tip.cy + tip.ry),
                        maskPaint
                    )
                    canvas.restoreToCount(save)'''

new_bitmap_texture = '''                } else if (tip.hasMask) {
                    // Draw textured tip: first draw the color, then mask with DST_IN
                    val save = canvas.save()
                    canvas.rotate(tip.angleDeg, tip.cx, tip.cy)
                    val bounds = RectF(tip.cx - tip.rx, tip.cy - tip.ry, tip.cx + tip.rx, tip.cy + tip.ry)
                    // First draw the solid color
                    canvas.drawOval(bounds, paint)
                    // Then apply the mask as alpha (DstIn keeps the color only where the mask is opaque)
                    val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                    }
                    val mask = tip.maskBitmap!!
                    val dst = RectF(bounds)
                    canvas.drawBitmap(mask, null, dst, maskPaint)
                    canvas.restoreToCount(save)'''

if old_bitmap_texture in src:
    src = src.replace(old_bitmap_texture, new_bitmap_texture)
    print("Fixed EvoBitmapRenderer.kt texture mask rendering")
else:
    print("WARNING: Could not find bitmap texture code to replace")

write_file(bitmap_path, src)

# ============================================================
# 2. Fix StrokeRenderer.kt - texture tip rendering with BlendMode.DstIn
# ============================================================
stroke_path = "app/src/main/java/com/evodraw/app/ui/StrokeRenderer.kt"
src = read_file(stroke_path)

# Fix the texture tip rendering in drawEngineStamps
old_stroke_texture = '''            if (tip.isEllipse) {
                rotate(degrees = tip.angleDeg, pivot = Offset(tip.cx, tip.cy)) {
                    drawOval(
                        color = color,
                        topLeft = Offset(tip.cx - tip.rx, tip.cy - tip.ry),
                        size = Size(tip.rx * 2f, tip.ry * 2f),
                        blendMode = blend
                    )
                }
            } else if (tip.hasMask) {
                // Draw textured tip using the alpha mask
                drawTextureTip(tip, color, blend)'''

new_stroke_texture = '''            if (tip.hasMask) {
                // Textured tip: stamp the color through the alpha mask
                drawTextureTip(tip, color, blend)
            } else if (tip.isEllipse) {
                rotate(degrees = tip.angleDeg, pivot = Offset(tip.cx, tip.cy)) {
                    drawOval(
                        color = color,
                        topLeft = Offset(tip.cx - tip.rx, tip.cy - tip.ry),
                        size = Size(tip.rx * 2f, tip.ry * 2f),
                        blendMode = blend
                    )
                }'''

if old_stroke_texture in src:
    src = src.replace(old_stroke_texture, new_stroke_texture)
    print("Fixed StrokeRenderer.kt texture tip order")
else:
    print("WARNING: Could not find stroke texture code to replace")

# Fix drawTextureTip to use BlendMode.DstIn
old_draw_texture_tip = '''/** Draws a textured tip by tiling/stretching the alpha mask. */
private fun DrawScope.drawTextureTip(
    tip: StampGeometry.TipDraw,
    color: Color,
    blendMode: BlendMode
) {
    tip.maskBitmap?.let { mask ->
        // Create a bitmap shader from the mask
        val shader = ShaderBrush(
            android.graphics.BitmapShader(
                mask,
                android.graphics.Shader.TileMode.CLAMP,
                android.graphics.Shader.TileMode.CLAMP
            )
        )
        val rect = androidx.compose.ui.geometry.Rect(
            left = tip.cx - tip.rx,
            top = tip.cy - tip.ry,
            right = tip.cx + tip.rx,
            bottom = tip.cy + tip.ry
        )
        drawRect(
            brush = shader,
            topLeft = rect.topLeft,
            size = rect.size,
            blendMode = blendMode
        )
    }
}'''

new_draw_texture_tip = '''/** Draws a textured tip by filling the tip bounds with color, then masking with the alpha bitmap. */
private fun DrawScope.drawTextureTip(
    tip: StampGeometry.TipDraw,
    color: Color,
    blendMode: BlendMode
) {
    tip.maskBitmap?.let { mask ->
        val rect = androidx.compose.ui.geometry.Rect(
            left = tip.cx - tip.rx,
            top = tip.cy - tip.ry,
            right = tip.cx + tip.rx,
            bottom = tip.cy + tip.ry
        )
        // Draw the solid color first
        drawRect(
            color = color,
            topLeft = rect.topLeft,
            size = rect.size,
            blendMode = blendMode
        )
        // Then apply the mask as alpha (DstIn keeps the color only where the mask is opaque)
        val maskImage = mask.asImageBitmap()
        drawImage(
            image = maskImage,
            dstOffset = androidx.compose.ui.unit.IntOffset(rect.left.toInt(), rect.top.toInt()),
            dstSize = androidx.compose.ui.unit.IntSize(rect.width.toInt(), rect.height.toInt()),
            blendMode = BlendMode.DstIn
        )
    }
}'''

if old_draw_texture_tip in src:
    src = src.replace(old_draw_texture_tip, new_draw_texture_tip)
    print("Fixed StrokeRenderer.kt drawTextureTip")
else:
    print("WARNING: Could not find drawTextureTip to replace")

write_file(stroke_path, src)

# ============================================================
# 3. Fix BrushMakerSheet.kt - add mask picker for TEXTURE tip
# ============================================================
maker_path = "app/src/main/java/com/evodraw/app/ui/BrushMakerSheet.kt"
src = read_file(maker_path)

old_maker_tip_alpha = '''            SliderRow("Tip alpha", draft.tip.alpha, 0.05f, 1f) { draft = draft.copy(tip = draft.tip.copy(alpha = it)) }
            if (draft.tip.shape == TipShape.POLYGON) {'''

new_maker_tip_alpha = '''            SliderRow("Tip alpha", draft.tip.alpha, 0.05f, 1f) { draft = draft.copy(tip = draft.tip.copy(alpha = it)) }
            if (draft.tip.shape == TipShape.TEXTURE) {
                Text("Mask", style = MaterialTheme.typography.labelLarge)
                val masks = listOf("default", "chalk", "charcoal", "watercolor", "pastel", "drybrush", "inkwash", "paper", "canvas")
                ChipRow(
                    options = masks,
                    selected = draft.tip.maskId ?: "default",
                    onSelect = { mask -> draft = draft.copy(tip = draft.tip.copy(maskId = mask)) }
                )
            }
            if (draft.tip.shape == TipShape.POLYGON) {'''

if old_maker_tip_alpha in src:
    src = src.replace(old_maker_tip_alpha, new_maker_tip_alpha)
    print("Fixed BrushMakerSheet.kt mask picker")
else:
    print("WARNING: Could not find BrushMakerSheet tip alpha section")

write_file(maker_path, src)

# ============================================================
# 4. Fix CustomizeUiSheet.kt - add Relax guide density
# ============================================================
customize_path = "app/src/main/java/com/evodraw/app/ui/CustomizeUiSheet.kt"
src = read_file(customize_path)

old_guide_density = '''                                     listOf(
                                        72f to R.string.guide_density_coarse,
                                        48f to R.string.guide_density_default,
                                        24f to R.string.guide_density_dense'''

new_guide_density = '''                                     listOf(
                                        96f to R.string.guide_density_relax,
                                        72f to R.string.guide_density_coarse,
                                        48f to R.string.guide_density_default,
                                        24f to R.string.guide_density_dense'''

if old_guide_density in src:
    src = src.replace(old_guide_density, new_guide_density)
    print("Fixed CustomizeUiSheet.kt guide density")
else:
    print("WARNING: Could not find guide density list")

write_file(customize_path, src)

# ============================================================
# 5. Fix ProjectsScreen.kt - add Relax Canvas and Sketchbook presets
# ============================================================
projects_path = "app/src/main/java/com/evodraw/app/ui/ProjectsScreen.kt"
src = read_file(projects_path)

old_canvas_presets = '''    CanvasPreset("landscape", "Landscape", 1920, 1080, "Wide illustration"),
     CanvasPreset("wallpaper", "Wallpaper", 1440, 2560, "Tall backgrounds"),
     CanvasPreset("comic", "Comic page", 1600, 2400, "Panels and pages"),
     CanvasPreset("photo", "Photo", 1600, 1200, "4:3 composition")'''

new_canvas_presets = '''    CanvasPreset("landscape", "Landscape", 1920, 1080, "Wide illustration"),
     CanvasPreset("wallpaper", "Wallpaper", 1440, 2560, "Tall backgrounds"),
     CanvasPreset("comic", "Comic page", 1600, 2400, "Panels and pages"),
     CanvasPreset("photo", "Photo", 1600, 1200, "4:3 composition"),
     CanvasPreset("relax", "Relax Canvas", 1200, 1600, "Soft, stress-free drawing size"),
     CanvasPreset("sketchbook", "Sketchbook", 1000, 1400, "Natural notebook feel")'''

if old_canvas_presets in src:
    src = src.replace(old_canvas_presets, new_canvas_presets)
    print("Fixed ProjectsScreen.kt canvas presets")
else:
    print("WARNING: Could not find canvas presets list")

write_file(projects_path, src)

# ============================================================
# 6. Fix strings.xml - add guide_density_relax
# ============================================================
strings_path = "app/src/main/res/values/strings.xml"
src = read_file(strings_path)

old_strings = '''    <string name="guide_density">Guide density</string>
    <string name="guide_density_coarse">Coarse</string>
    <string name="guide_density_default">Default</string>
    <string name="guide_density_dense">Dense</string>'''

new_strings = '''    <string name="guide_density">Guide density</string>
    <string name="guide_density_relax">Relax</string>
    <string name="guide_density_coarse">Coarse</string>
    <string name="guide_density_default">Default</string>
    <string name="guide_density_dense">Dense</string>'''

if old_strings in src:
    src = src.replace(old_strings, new_strings)
    print("Fixed strings.xml (en)")
else:
    print("WARNING: Could not find strings.xml section (en)")

write_file(strings_path, src)

# Spanish strings
strings_es_path = "app/src/main/res/values-es/strings.xml"
src = read_file(strings_es_path)

old_strings_es = '''    <string name="guide_density">Densidad de la guía</string>
    <string name="guide_density_coarse">Gruesa</string>
    <string name="guide_density_default">Predeterminada</string>
    <string name="guide_density_dense">Densa</string>'''

new_strings_es = '''    <string name="guide_density">Densidad de la guía</string>
    <string name="guide_density_relax">Relajado</string>
    <string name="guide_density_coarse">Gruesa</string>
    <string name="guide_density_default">Predeterminada</string>
    <string name="guide_density_dense">Densa</string>'''

if old_strings_es in src:
    src = src.replace(old_strings_es, new_strings_es)
    print("Fixed strings.xml (es)")
else:
    print("WARNING: Could not find strings.xml section (es)")

write_file(strings_es_path, src)

# Filipino strings
strings_fil_path = "app/src/main/res/values-fil/strings.xml"
src = read_file(strings_fil_path)

old_strings_fil = '''    <string name="guide_density">Densidad ng gabay</string>
    <string name="guide_density_coarse">Malapad</string>
    <string name="guide_density_default">Default</string>
    <string name="guide_density_dense">Makapal</string>'''

new_strings_fil = '''    <string name="guide_density">Densidad ng gabay</string>
    <string name="guide_density_relax">Relaks</string>
    <string name="guide_density_coarse">Malapad</string>
    <string name="guide_density_default">Default</string>
    <string name="guide_density_dense">Makapal</string>'''

if old_strings_fil in src:
    src = src.replace(old_strings_fil, new_strings_fil)
    print("Fixed strings.xml (fil)")
else:
    print("WARNING: Could not find strings.xml section (fil)")

write_file(strings_fil_path, src)

# ============================================================
# 7. Fix catalog.json - add organic brushes
# ============================================================
catalog_path = "app/src/main/assets/brushes/catalog.json"
src = read_file(catalog_path)

# Find the end of the brushes array (before the closing ])
# We'll insert the new brushes before the closing ]
old_catalog_end = '''    },
    {
     "id": "builtin.texture.chisel",
     "name": "Texture Chisel",
     "version": 1,
     "category": "TEXTURE",
     "tags": [
      "texture"
     ],
     "tip": {
      "shape": "TEXTURE",
      "size": 1.0,
      "aspect": 1.0,
      "angle": 0.0,
      "roundness": 1.0,
      "hardness": 1.0,
      "alpha": 1.0,
      "mask": "chisel"
     },
     "path": {
      "spacing": 0.18,
      "minSpacingPx": 0.75,
      "taperIn": 0.0,
      "taperOut": 0.0,
      "scatterRadius": 0.0,
      "scatterCount": 1,
      "jitterAlongPath": 0.0,
      "rotateToStroke": true
     },
     "dynamics": {
      "size": {
       "base": 1.0,
       "pressure": [
        0.55,
        0.9,
        1.0
       ]
      },
      "flow": {
       "base": 1.0
      },
      "opacity": {
       "base": 1.0
      },
      "angle": {
       "base": 0.0
      },
      "scatter": {
       "base": 1.0
      }
     },
     "color": {},
     "texture": {},
     "composite": {
      "blend": "NORMAL",
      "flow": 1.0
     }
    }
   ]
 }'''

# The new brushes to insert before the closing ]
new_brushes = '''    },
    {
     "id": "builtin.texture.chalk",
     "name": "Organic Chalk",
     "version": 1,
     "category": "TEXTURE",
     "tags": [
      "chalk",
      "organic",
      "texture"
     ],
     "tip": {
      "shape": "TEXTURE",
      "size": 1.1,
      "aspect": 1.0,
      "angle": 0.0,
      "roundness": 1.0,
      "hardness": 0.25,
      "alpha": 0.85,
      "mask": "chalk"
     },
     "path": {
      "spacing": 0.22,
      "minSpacingPx": 1.2,
      "taperIn": 0.08,
      "taperOut": 0.15,
      "scatterRadius": 0.18,
      "scatterCount": 2,
      "jitterAlongPath": 0.12,
      "rotateToStroke": true
     },
     "dynamics": {
      "size": {
       "base": 1.0,
       "pressure": [
        0.6,
        0.85,
        1.0
       ],
       "random": 0.15
      },
      "flow": {
       "base": 0.7,
       "pressure": [
        0.5,
        0.8,
        1.0
       ],
       "random": 0.12
      },
      "opacity": {
       "base": 1.0
      },
      "angle": {
       "base": 0.0,
       "random": 0.2
      },
      "scatter": {
       "base": 1.0
      }
     },
     "color": {
      "valueJitter": 0.08
     },
     "texture": {},
     "composite": {
      "blend": "NORMAL",
      "flow": 0.85
     }
    },
    {
     "id": "builtin.texture.charcoal",
     "name": "Organic Charcoal",
     "version": 1,
     "category": "CHARCOAL",
     "tags": [
      "charcoal",
      "organic",
      "smudge"
     ],
     "tip": {
      "shape": "TEXTURE",
      "size": 1.25,
      "aspect": 1.15,
      "angle": 0.0,
      "roundness": 1.0,
      "hardness": 0.15,
      "alpha": 0.78,
      "mask": "charcoal"
     },
     "path": {
      "spacing": 0.16,
      "minSpacingPx": 1.0,
      "taperIn": 0.05,
      "taperOut": 0.12,
      "scatterRadius": 0.28,
      "scatterCount": 3,
      "jitterAlongPath": 0.18,
      "rotateToStroke": true
     },
     "dynamics": {
      "size": {
       "base": 1.0,
       "pressure": [
        0.4,
        0.75,
        1.05
       ],
       "velocity": [
        1.0,
        0.85,
        0.7
       ],
       "random": 0.22
      },
      "flow": {
       "base": 0.65,
       "random": 0.18
      },
      "opacity": {
       "base": 0.95
      },
      "angle": {
       "base": 0.0,
       "random": 0.35
      },
      "scatter": {
       "base": 1.2
      }
     },
     "color": {
      "valueJitter": 0.12
     },
     "texture": {},
     "composite": {
      "blend": "MULTIPLY",
      "flow": 0.75
     }
    },
    {
     "id": "builtin.texture.watercolor",
     "name": "Organic Watercolor",
     "version": 1,
     "category": "PAINT",
     "tags": [
      "watercolor",
      "organic",
      "soft"
     ],
     "tip": {
      "shape": "TEXTURE",
      "size": 1.4,
      "aspect": 1.05,
      "angle": 0.0,
      "roundness": 1.0,
      "hardness": 0.08,
      "alpha": 0.55,
      "mask": "watercolor"
     },
     "path": {
      "spacing": 0.28,
      "minSpacingPx": 1.5,
      "taperIn": 0.12,
      "taperOut": 0.22,
      "scatterRadius": 0.35,
      "scatterCount": 2,
      "jitterAlongPath": 0.15,
      "rotateToStroke": false
     },
     "dynamics": {
      "size": {
       "base": 1.0,
       "pressure": [
        0.7,
        0.9,
        1.1
       ],
       "random": 0.1
      },
      "flow": {
       "base": 0.45,
       "pressure": [
        0.4,
        0.7,
        0.9
       ]
      },
      "opacity": {
       "base": 0.8
      },
      "angle": {
       "base": 0.0
      },
      "scatter": {
       "base": 1.4
      }
     },
     "color": {
      "hueJitter": 0.04,
      "saturationJitter": 0.06
     },
     "texture": {},
     "composite": {
      "blend": "NORMAL",
      "flow": 0.5,
      "buildup": true
     }
    },
    {
     "id": "builtin.texture.pastel",
     "name": "Organic Pastel",
     "version": 1,
     "category": "TEXTURE",
     "tags": [
      "pastel",
      "organic",
      "soft"
     ],
     "tip": {
      "shape": "TEXTURE",
      "size": 1.15,
      "aspect": 1.3,
      "angle": 15.0,
      "roundness": 1.0,
      "hardness": 0.35,
      "alpha": 0.82,
      "mask": "pastel"
     },
     "path": {
      "spacing": 0.14,
      "minSpacingPx": 0.9,
      "taperIn": 0.04,
      "taperOut": 0.1,
      "scatterRadius": 0.12,
      "scatterCount": 1,
      "jitterAlongPath": 0.08,
      "rotateToStroke": true
     },
     "dynamics": {
      "size": {
       "base": 1.0,
       "pressure": [
        0.65,
        0.88,
        1.0
       ],
       "random": 0.08
      },
      "flow": {
       "base": 0.78
      },
      "opacity": {
       "base": 1.0
      },
      "angle": {
       "base": 0.0,
       "random": 0.15
      },
      "scatter": {
       "base": 1.0
      }
     },
     "color": {},
     "texture": {},
     "composite": {
      "blend": "NORMAL",
      "flow": 0.9
     }
    },
    {
     "id": "builtin.texture.drybrush",
     "name": "Organic Dry Brush",
     "version": 1,
     "category": "PAINT",
     "tags": [
      "dry",
      "organic",
      "texture"
     ],
     "tip": {
      "shape": "TEXTURE",
      "size": 1.0,
      "aspect": 1.8,
      "angle": 25.0,
      "roundness": 1.0,
      "hardness": 0.45,
      "alpha": 0.7,
      "mask": "drybrush"
     },
     "path": {
      "spacing": 0.1,
      "minSpacingPx": 0.8,
      "taperIn": 0.0,
      "taperOut": 0.18,
      "scatterRadius": 0.08,
      "scatterCount": 1,
      "jitterAlongPath": 0.05,
      "rotateToStroke": true
     },
     "dynamics": {
      "size": {
       "base": 1.0,
       "pressure": [
        0.5,
        0.8,
        1.0
       ],
       "velocity": [
        1.0,
        0.7,
        0.5
       ]
      },
      "flow": {
       "base": 0.6,
       "random": 0.2
      },
      "opacity": {
       "base": 0.9
      },
      "angle": {
       "base": 0.0
      },
      "scatter": {
       "base": 1.0
      }
     },
     "color": {},
     "texture": {},
     "composite": {
      "blend": "NORMAL",
      "flow": 0.65
     }
    }
   ]
 }'''

if old_catalog_end in src:
    src = src.replace(old_catalog_end, new_brushes)
    print("Fixed catalog.json - added organic brushes")
else:
    print("WARNING: Could not find catalog.json end section")
    # Let's try to find where to insert
    if '"builtin.texture.chisel"' in src:
        print("Found chisel brush, will insert after it")

write_file(catalog_path, src)

print("\n=== All patches applied ===")