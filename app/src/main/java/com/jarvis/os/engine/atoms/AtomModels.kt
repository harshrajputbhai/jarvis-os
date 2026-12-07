package com.jarvis.os.engine.atoms

data class AtomLockSpec(
    val requires: List<String> = emptyList(),
    val minAccessLevel: Int = 0
)

data class AtomMetaSpec(
    val module: String = "core.shell",
    val version: Int = 1
)

data class AtomNode(
    val id: String,
    val type: String,
    val parent: String? = null,
    val order: Int = 0,
    val visibleExpr: String = "expr:true",
    val enabledExpr: String = "expr:true",
    val props: Map<String, String> = emptyMap(),
    val style: Map<String, String> = emptyMap(),
    val action: String? = null,
    val lock: AtomLockSpec = AtomLockSpec(),
    val meta: AtomMetaSpec = AtomMetaSpec()
)

sealed class AtomParseResult {
    data class Success(val screen: String, val atoms: List<AtomNode>) : AtomParseResult()
    data class Error(val code: String, val message: String) : AtomParseResult()
}
