package com.jarvis.os.engine.atoms

data class AtomOverridePatch(
    val atomId: String,
    val visibleOverride: Boolean? = null,
    val enabledOverride: Boolean? = null,
    val propsOverride: Map<String, String> = emptyMap(),
    val styleOverride: Map<String, String> = emptyMap()
)

class AtomOverrideStore {
    private val overrides = LinkedHashMap<String, AtomOverridePatch>()

    fun applyOverride(patch: AtomOverridePatch): Boolean {
        val id = patch.atomId.trim()
        if (id.isEmpty() || id.length > 512) return false
        overrides[id] = patch.copy(atomId = id)
        return true
    }

    fun revertAtom(atomId: String): Boolean {
        return overrides.remove(atomId.trim()) != null
    }

    fun resetAll() {
        overrides.clear()
    }

    fun listOverrides(): Map<String, AtomOverridePatch> = overrides.toMap()

    fun applyToAtoms(atoms: List<AtomNode>): List<AtomNode> {
        if (overrides.isEmpty()) return atoms
        return atoms.map { atom ->
            val patch = overrides[atom.id] ?: return@map atom
            val nextVisible = when (patch.visibleOverride) {
                true -> "expr:true"
                false -> "expr:false"
                null -> atom.visibleExpr
            }
            val nextEnabled = when (patch.enabledOverride) {
                true -> "expr:true"
                false -> "expr:false"
                null -> atom.enabledExpr
            }
            atom.copy(
                visibleExpr = nextVisible,
                enabledExpr = nextEnabled,
                props = atom.props + patch.propsOverride,
                style = atom.style + patch.styleOverride
            )
        }
    }
}
