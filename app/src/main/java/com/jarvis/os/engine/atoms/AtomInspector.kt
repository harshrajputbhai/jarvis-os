package com.jarvis.os.engine.atoms

data class AtomInspectionReport(
    val screen: String,
    val totalAtoms: Int,
    val visibleAtoms: Int,
    val enabledAtoms: Int,
    val activeOverridesCount: Int,
    val evaluated: List<EvaluatedAtom>
)

object AtomInspector {
    fun inspect(
        rawJson: String,
        overrideStore: AtomOverrideStore = AtomOverrideStore(),
        capabilities: Set<String> = emptySet(),
        accessLevel: Int = 0,
        flags: Map<String, Boolean> = emptyMap()
    ): AtomInspectionReport? {
        val parsed = AtomJsonParser.parseScreenAtoms(rawJson)
        if (parsed !is AtomParseResult.Success) return null

        val patched = overrideStore.applyToAtoms(parsed.atoms)
        val evaluated = AtomTreeEvaluator.evaluateAtoms(
            atoms = patched,
            capabilities = capabilities,
            accessLevel = accessLevel,
            flags = flags
        )
        return AtomInspectionReport(
            screen = parsed.screen,
            totalAtoms = evaluated.size,
            visibleAtoms = evaluated.count { it.visible },
            enabledAtoms = evaluated.count { it.enabled },
            activeOverridesCount = overrideStore.listOverrides().size,
            evaluated = evaluated
        )
    }
}
