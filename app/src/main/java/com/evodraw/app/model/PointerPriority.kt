package com.evodraw.app.model

/**
 * Pointer kind, decoupled from Compose's PointerType so the palm-rejection priority
 * rules stay pure-JVM unit-testable.
 */
enum class PointerKind { TOUCH, STYLUS, ERASER }

/**
 * Stylus priority / palm rejection: when a pen contact (stylus or eraser tip) is pressed
 * while a FINGER contact is the one being tracked, the pen wins — a palm resting on the
 * screen must never drive or hijack a stroke. Returns the id of the contact that should
 * take over as the active pointer, or null to keep tracking the current one.
 *
 * Rules:
 * - a stroke that started with a pen keeps the pen (no takeover needed);
 * - a finger stroke yields to a newly pressed pen (finger contact is abandoned);
 * - two fingers never trigger a takeover (that is a zoom/pan gesture, handled elsewhere).
 */
fun stylusTakeoverId(
    trackedId: Long,
    trackedKind: PointerKind,
    pressed: List<Pair<Long, PointerKind>>
): Long? {
    if (trackedKind != PointerKind.TOUCH) return null
    return pressed
        .firstOrNull { (id, kind) ->
            id != trackedId && (kind == PointerKind.STYLUS || kind == PointerKind.ERASER)
        }
        ?.first
}

/**
 * Eraser-tip routing for a pen contact: true when the contact is the eraser END of the pen
 * or the stylus barrel's secondary button is held while the tip touches — both are the
 * conventional "erase" affordances on hardware (S Pen button, Wacom barrel, etc.).
 */
fun eraserTipFor(isEraserContact: Boolean, barrelSecondaryPressed: Boolean): Boolean =
    isEraserContact || barrelSecondaryPressed
