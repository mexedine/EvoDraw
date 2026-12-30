# Brushes (1.6.0)

EvoDraw ships a data-driven brush engine. A stroke stores only a brush id (`brushId`, format v5);
the brush itself is a `BrushSpec` that every renderer resolves through `BrushRegistry`.

## Where brushes live

| Kind | Location | Editable |
| --- | --- | --- |
| Built-in presets | `app/src/main/assets/brushes/catalog.json` (72 presets, 8 families) | by editing the JSON |
| User brushes | `<filesDir>/brushes/<id>.evobrush` (one file each, atomic temp+rename) | in the brush maker |
| Project snapshots | in the project file under `brushes` | read-only, wins over the library |

A stroke drawn with a library brush stores the brush id **and** the document embeds the snapshot, so
reopening a file reproduces the artwork even if the library entry changed afterwards. Strokes with
no `brushId` (every v1–v4 file) keep the frozen legacy `brushType` rendering, which is pinned by
`LegacyBrushGoldenTest`.

## Engine model

`BrushSpec` = `TipSpec` + `PathSpec` + `DynamicsSpec` + `ColorSpec` + `TextureSpec` + `CompositeSpec`.

- **Tip** — shape (circle, ellipse, rect, rounded rect, polygon, star, texture), `size` as a ratio of
  the stroke width, aspect, angle, roundness, hardness, alpha, mask id.
- **Path** — spacing as a fraction of the width, minimum spacing in px, taper in/out, scatter radius
  and count, jitter along the path, rotate-to-stroke.
- **Dynamics** — for size, flow, opacity, angle and scatter: base value, pressure curve, velocity
  curve and symmetric random jitter. Curves are 2–8 linear control points.
- **Composite** — blend mode, flow, buildup, eraser.

Spacing is widened automatically when a stroke would exceed 4000 stamps
(`BrushStamper.spacingFor`), and all randomness is seeded from the stroke id and stamp index, so
the live preview, the committed stroke and every export produce identical stamps.

## Adding a preset without touching code

Append an object to `assets/brushes/catalog.json`:

```json
{
  "id": "builtin.ink.mine", "name": "My Ink", "category": "INK", "tags": ["ink"],
  "tip": { "shape": "CIRCLE", "size": 1.0, "hardness": 0.6 },
  "path": { "spacing": 0.12, "taperOut": 0.2 },
  "dynamics": { "size": { "base": 1.0, "pressure": [0.45, 0.85, 1.0] } },
  "composite": { "blend": "NORMAL", "flow": 1.0 }
}
```

Missing keys fall back to defaults, and every value is clamped by `BrushSpec.sanitized()` on load, so
a bad number cannot break rendering. `BrushRepositoryTest` asserts the catalog stays at 64+ presets
with at least 8 per category.
