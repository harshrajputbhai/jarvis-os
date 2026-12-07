package com.jarvis.os.engine.atoms

import org.json.JSONArray
import org.json.JSONObject

object AtomJsonParser {
    private const val MAX_ATOMS = 256
    private const val MAX_STRING_LEN = 512

    fun parseScreenAtoms(rawJson: String): AtomParseResult {
        if (rawJson.isBlank()) {
            return AtomParseResult.Error("ATOM_EMPTY_JSON", "Atom JSON payload is empty.")
        }
        return try {
            val root = JSONObject(rawJson)
            val schemaVersion = root.optInt("schema_version", -1)
            if (schemaVersion != 1) {
                return AtomParseResult.Error(
                    "ATOM_UNSUPPORTED_SCHEMA",
                    "Unsupported Atom schema_version: $schemaVersion"
                )
            }
            val screen = root.optString("screen", "").trim()
            if (screen.isEmpty() || screen.length > MAX_STRING_LEN) {
                return AtomParseResult.Error("ATOM_INVALID_SCREEN", "Invalid or missing screen name.")
            }

            val atomsArray: JSONArray = root.optJSONArray("atoms")
                ?: return AtomParseResult.Error("ATOM_MISSING_ARRAY", "Missing 'atoms' array.")

            if (atomsArray.length() > MAX_ATOMS) {
                return AtomParseResult.Error("ATOM_LIMIT_EXCEEDED", "Atom count exceeds limit.")
            }

            val seenIds = HashSet<String>()
            val parsed = ArrayList<AtomNode>(atomsArray.length())

            for (i in 0 until atomsArray.length()) {
                val item = atomsArray.optJSONObject(i)
                    ?: return AtomParseResult.Error("ATOM_INVALID_ITEM", "Atom at index $i is not an object.")

                val id = item.optString("id", "").trim()
                if (id.isEmpty() || id.length > MAX_STRING_LEN || !seenIds.add(id)) {
                    return AtomParseResult.Error("ATOM_INVALID_ID", "Invalid or duplicate atom id '$id'.")
                }

                val type = item.optString("type", "").trim()
                if (!SafeExpressionEvaluator.isSupportedAtomType(type)) {
                    return AtomParseResult.Error("ATOM_UNSUPPORTED_TYPE", "Unsupported atom type '$type' in '$id'.")
                }

                val parentRaw = if (item.isNull("parent")) null else item.optString("parent", "").trim().ifEmpty { null }
                val order = item.optInt("order", i)
                val visibleExpr = item.optString("visible", "expr:true").take(MAX_STRING_LEN)
                val enabledExpr = item.optString("enabled", "expr:true").take(MAX_STRING_LEN)
                val actionRaw = if (item.isNull("action")) null else item.optString("action", "").trim().ifEmpty { null }

                val propsMap = jsonObjectToStringMap(item.optJSONObject("props"))
                val styleMap = jsonObjectToStringMap(item.optJSONObject("style"))

                val lockObj = item.optJSONObject("lock")
                val requiresList = ArrayList<String>()
                lockObj?.optJSONArray("requires")?.let { arr ->
                    for (r in 0 until arr.length()) {
                        val cap = arr.optString(r, "").trim()
                        if (cap.isNotEmpty()) requiresList.add(cap)
                    }
                }
                val minLevel = (lockObj?.optInt("level", 0) ?: 0).coerceIn(0, 100)

                val metaObj = item.optJSONObject("meta")
                val meta = AtomMetaSpec(
                    module = metaObj?.optString("module", "core.shell")?.take(MAX_STRING_LEN) ?: "core.shell",
                    version = metaObj?.optInt("version", 1) ?: 1
                )

                parsed.add(
                    AtomNode(
                        id = id,
                        type = type,
                        parent = parentRaw,
                        order = order,
                        visibleExpr = visibleExpr,
                        enabledExpr = enabledExpr,
                        props = propsMap,
                        style = styleMap,
                        action = actionRaw,
                        lock = AtomLockSpec(requires = requiresList, minAccessLevel = minLevel),
                        meta = meta
                    )
                )
            }

            AtomParseResult.Success(screen = screen, atoms = parsed.sortedBy { it.order })
        } catch (ex: Exception) {
            AtomParseResult.Error("ATOM_PARSE_FAILURE", "Failed to parse atom JSON: ${ex.message ?: "unknown"}")
        }
    }

    private fun jsonObjectToStringMap(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val result = LinkedHashMap<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next().trim()
            if (k.isNotEmpty() && k.length <= MAX_STRING_LEN) {
                val v = obj.optString(k, "").take(MAX_STRING_LEN)
                result[k] = v
            }
        }
        return result
    }
}
