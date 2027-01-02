#!/usr/bin/env python3
"""Add organic brushes to catalog.json"""
import json

catalog_path = "/data/data/com.termux/files/home/EvoDraw/app/src/main/assets/brushes/catalog.json"

with open(catalog_path, 'r') as f:
    catalog = json.load(f)

# New organic brushes to add
organic_brushes = [
    {
        "id": "builtin.texture.chalk",
        "name": "Organic Chalk",
        "version": 1,
        "category": "TEXTURE",
        "tags": ["chalk", "organic", "texture"],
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
            "rotateToStroke": True
        },
        "dynamics": {
            "size": {
                "base": 1.0,
                "pressure": [0.6, 0.85, 1.0],
                "random": 0.15
            },
            "flow": {
                "base": 0.7,
                "pressure": [0.5, 0.8, 1.0],
                "random": 0.12
            },
            "opacity": {"base": 1.0},
            "angle": {"base": 0.0, "random": 0.2},
            "scatter": {"base": 1.0}
        },
        "color": {"valueJitter": 0.08},
        "texture": {},
        "composite": {"blend": "NORMAL", "flow": 0.85}
    },
    {
        "id": "builtin.texture.charcoal",
        "name": "Organic Charcoal",
        "version": 1,
        "category": "CHARCOAL",
        "tags": ["charcoal", "organic", "smudge"],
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
            "rotateToStroke": True
        },
        "dynamics": {
            "size": {
                "base": 1.0,
                "pressure": [0.4, 0.75, 1.05],
                "velocity": [1.0, 0.85, 0.7],
                "random": 0.22
            },
            "flow": {"base": 0.65, "random": 0.18},
            "opacity": {"base": 0.95},
            "angle": {"base": 0.0, "random": 0.35},
            "scatter": {"base": 1.2}
        },
        "color": {"valueJitter": 0.12},
        "texture": {},
        "composite": {"blend": "MULTIPLY", "flow": 0.75}
    },
    {
        "id": "builtin.texture.watercolor",
        "name": "Organic Watercolor",
        "version": 1,
        "category": "PAINT",
        "tags": ["watercolor", "organic", "soft"],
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
            "rotateToStroke": False
        },
        "dynamics": {
            "size": {"base": 1.0, "pressure": [0.7, 0.9, 1.1], "random": 0.1},
            "flow": {"base": 0.45, "pressure": [0.4, 0.7, 0.9]},
            "opacity": {"base": 0.8},
            "angle": {"base": 0.0},
            "scatter": {"base": 1.4}
        },
        "color": {"hueJitter": 0.04, "saturationJitter": 0.06},
        "texture": {},
        "composite": {"blend": "NORMAL", "flow": 0.5, "buildup": True}
    },
    {
        "id": "builtin.texture.pastel",
        "name": "Organic Pastel",
        "version": 1,
        "category": "TEXTURE",
        "tags": ["pastel", "organic", "soft"],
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
            "rotateToStroke": True
        },
        "dynamics": {
            "size": {"base": 1.0, "pressure": [0.65, 0.88, 1.0], "random": 0.08},
            "flow": {"base": 0.78},
            "opacity": {"base": 1.0},
            "angle": {"base": 0.0, "random": 0.15},
            "scatter": {"base": 1.0}
        },
        "color": {},
        "texture": {},
        "composite": {"blend": "NORMAL", "flow": 0.9}
    },
    {
        "id": "builtin.texture.drybrush",
        "name": "Organic Dry Brush",
        "version": 1,
        "category": "PAINT",
        "tags": ["dry", "organic", "texture"],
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
            "rotateToStroke": True
        },
        "dynamics": {
            "size": {"base": 1.0, "pressure": [0.5, 0.8, 1.0], "velocity": [1.0, 0.7, 0.5]},
            "flow": {"base": 0.6, "random": 0.2},
            "opacity": {"base": 0.9},
            "angle": {"base": 0.0},
            "scatter": {"base": 1.0}
        },
        "color": {},
        "texture": {},
        "composite": {"blend": "NORMAL", "flow": 0.65}
    }
]

# Add the new brushes to the catalog
with open("/data/data/com.termux/files/home/EvoDraw/app/src/main/assets/brushes/catalog.json", 'r') as f:
    catalog = json.load(f)

catalog["brushes"].extend(organic_brushes)

# Write back
with open("/data/data/com.termux/files/home/EvoDraw/app/src/main/assets/brushes/catalog.json", 'w') as f:
    json.dump(catalog, f, indent=2)

print("Added 5 organic brushes to catalog.json")