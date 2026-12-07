package com.jarvis.os.engine.atoms

import org.json.JSONArray
import org.json.JSONObject

data class AtomNode(
    val id: String,
    val type: String,
    val order: Int = 0,
    val visibleExpr: String = "expr:true",
    val enabledExpr: String = "expr:true",
    val props: Map<String, String> = emptyMap(),
    val action: String? = null
)

sealed class AtomParseResult {
    data class Success(val screen: String, val atoms: List<AtomNode>) : AtomParseResult()
    data class Error(val reason: String) : AtomParseResult()
}

object AtomJsonParser {
    fun parseScreenAtoms(rawJson: String): AtomParseResult {
        return try {
            val root = JSONObject(rawJson)
            val screen = root.optString("screen", "home")
            val arr: JSONArray = root.optJSONArray("atoms") ?: JSONArray()
            val list = ArrayList<AtomNode>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val id = item.optString("id", "").trim()
                val type = item.optString("type", "").trim()
                if (id.isEmpty() || !SafeExpressionEvaluator.isSupportedAtomType(type)) continue
                val propsObj = item.optJSONObject("props")
                val propsMap = LinkedHashMap<String, String>()
                if (propsObj != null) {
                    val keys = propsObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        propsMap[k] = propsObj.optString(k, "")
                    }
                }
                val act = item.optString("action", "").trim().ifEmpty { null }
                list.add(
                    AtomNode(
                        id = id,
                        type = type,
                        order = item.optInt("order", i),
                        visibleExpr = item.optString("visible", "expr:true"),
                        enabledExpr = item.optString("enabled", "expr:true"),
                        props = propsMap,
                        action = act
                    )
                )
            }
            AtomParseResult.Success(screen, list.sortedBy { it.order })
        } catch (ex: Exception) {
            AtomParseResult.Error(ex.message ?: "Invalid atom JSON")
        }
    }
}

data class AtomOverridePatch(
    val atomId: String,
    val visibleOverride: Boolean? = null,
    val enabledOverride: Boolean? = null,
    val propsOverride: Map<String, String> = emptyMap()
)

class AtomOverrideStore {
    private val overrides = LinkedHashMap<String, AtomOverridePatch>()

    fun applyOverride(patch: AtomOverridePatch): Boolean {
        if (patch.atomId.isBlank()) return false
        overrides[patch.atomId.trim()] = patch.copy(atomId = patch.atomId.trim())
        return true
    }

    fun revertAtom(atomId: String): Boolean = overrides.remove(atomId.trim()) != null

    fun resetAll() {
        overrides.clear()
    }

    fun listOverrides(): Map<String, AtomOverridePatch> = overrides.toMap()

    fun applyToAtoms(atoms: List<AtomNode>): List<AtomNode> {
        if (overrides.isEmpty()) return atoms
        return atoms.map { node ->
            val patch = overrides[node.id] ?: return@map node
            val visExpr = when (patch.visibleOverride) {
                true -> "expr:true"
                false -> "expr:false"
                null -> node.visibleExpr
            }
            val enExpr = when (patch.enabledOverride) {
                true -> "expr:true"
                false -> "expr:false"
                null -> node.enabledExpr
            }
            node.copy(
                visibleExpr = visExpr,
                enabledExpr = enExpr,
                props = node.props + patch.propsOverride
            )
        }
    }
}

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
