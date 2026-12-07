package com.jarvis.os.engine.atoms

data class AtomInspectionItem(
    val atomId: String,
    val type: String,
    val visible: Boolean,
    val enabled: Boolean,
    val hasOverride: Boolean,
    val lockReason: String?,
    val actionId: String?
)

class AtomInspectorController(
    private val overrideStore: AtomOverrideStore = AtomOverrideStore()
) {
    fun setVisibility(atomId: String, visible: Boolean?): Boolean {
        val current = overrideStore.listOverrides()[atomId] ?: AtomOverridePatch(atomId = atomId)
        return overrideStore.applyOverride(current.copy(visibleOverride = visible))
    }

    fun setEnabled(atomId: String, enabled: Boolean?): Boolean {
        val current = overrideStore.listOverrides()[atomId] ?: AtomOverridePatch(atomId = atomId)
        return overrideStore.applyOverride(current.copy(enabledOverride = enabled))
    }

    fun updateProps(atomId: String, props: Map<String, String>): Boolean {
        val current = overrideStore.listOverrides()[atomId] ?: AtomOverridePatch(atomId = atomId)
        return overrideStore.applyOverride(current.copy(propsOverride = current.propsOverride + props))
    }

    fun revert(atomId: String): Boolean = overrideStore.revertAtom(atomId)

    fun resetAll(): Unit = overrideStore.resetAll()

    fun inspect(
        baseAtoms: List<AtomNode>,
        capabilities: Set<String> = emptySet(),
        accessLevel: Int = 0,
        flags: Map<String, Boolean> = emptyMap()
    ): List<AtomInspectionItem> {
        val overriddenIds = overrideStore.listOverrides().keys
        val patchedAtoms = overrideStore.applyToAtoms(baseAtoms)
        val evaluated = AtomTreeEvaluator.evaluateAtoms(
            atoms = patchedAtoms,
            capabilities = capabilities,
            accessLevel = accessLevel,
            flags = flags
        )
        return evaluated.map { ev ->
            AtomInspectionItem(
                atomId = ev.node.id,
                type = ev.node.type,
                visible = ev.visible,
                enabled = ev.enabled,
                hasOverride = ev.node.id in overriddenIds,
                lockReason = ev.lockReason,
                actionId = ev.node.action
            )
        }
    }
}
