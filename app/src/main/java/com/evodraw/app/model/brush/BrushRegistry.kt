package com.evodraw.app.model.brush

/**
 * Process-wide brush snapshots used when rendering. Strokes only store a [BrushSpec.id], so the
 * spec has to be reachable from every renderer (canvas, bitmap exports, SVG) without threading a
 * map through each call.
 *
 * Filled from the library, the built-in assets and every loaded or imported project, in that
 * order of authority: a project's embedded snapshot wins so reopening a file reproduces what was
 * drawn even if the library entry changed afterwards.
 */
object BrushRegistry {

    @Volatile
    private var specs: Map<String, BrushSpec> = emptyMap()

    /** Bumped on every change so callers can key caches on it. */
    @Volatile
    var generation: Int = 0
        private set

    fun find(id: String?): BrushSpec? = if (id == null) null else specs[id]

    /** Snapshot resolution used by the stamp planners: never null. */
    fun resolve(id: String?): BrushSpec = find(id) ?: BrushSpec.PEN_FALLBACK

    /** Adds or replaces one snapshot. */
    fun register(spec: BrushSpec) {
        val clean = spec.sanitized()
        if (specs[clean.id] == clean) return
        specs = specs + (clean.id to clean)
        generation++
    }

    /**
     * Adds specs without overwriting existing ones, so a project snapshot cannot be clobbered by
     * a library refresh that happens to load later.
     */
    fun registerMissing(candidates: Collection<BrushSpec>) {
        var next = specs
        for (candidate in candidates) {
            val clean = candidate.sanitized()
            if (!next.containsKey(clean.id)) next = next + (clean.id to clean)
        }
        if (next !== specs) {
            specs = next
            generation++
        }
    }

    fun registerProject(snapshots: Collection<BrushSpec>) {
        if (snapshots.isEmpty()) return
        var next = specs
        for (spec in snapshots) {
            val clean = spec.sanitized()
            next = next + (clean.id to clean)
        }
        specs = next
        generation++
    }

    fun all(): Collection<BrushSpec> = specs.values

    fun clear() {
        specs = emptyMap()
        generation++
    }
}
