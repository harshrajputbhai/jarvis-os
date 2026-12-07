package com.jarvis.os.engine.atoms

data class EvaluatedAtom(
    val node: AtomNode,
    val visible: Boolean,
    val enabled: Boolean,
    val lockReason: String? = null
)

object AtomTreeEvaluator {
    fun evaluateAtoms(
        atoms: List<AtomNode>,
        capabilities: Set<String> = emptySet(),
        accessLevel: Int = 0,
        flags: Map<String, Boolean> = emptyMap()
    ): List<EvaluatedAtom> {
        return atoms.map { node ->
            val vis = SafeExpressionEvaluator.evaluate(node.visibleExpr, capabilities, accessLevel, flags)
            val en = vis && SafeExpressionEvaluator.evaluate(node.enabledExpr, capabilities, accessLevel, flags)
            val lockReason = if (vis && !en) "Restricted by policy or access level ($accessLevel)" else null
            EvaluatedAtom(node = node, visible = vis, enabled = en, lockReason = lockReason)
        }
    }
}
