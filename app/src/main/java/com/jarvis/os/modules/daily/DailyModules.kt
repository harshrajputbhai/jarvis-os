package com.jarvis.os.modules.daily

import com.jarvis.os.services.security.SecretRedactor

data class NoteItem(
    val id: String,
    val title: String,
    val body: String,
    val tags: List<String> = emptyList()
)

data class TaskItem(
    val id: String,
    val title: String,
    val completed: Boolean = false,
    val priority: Int = 2
)

class NotesAndTasksRepository {
    private val notes = LinkedHashMap<String, NoteItem>()
    private val tasks = LinkedHashMap<String, TaskItem>()

    fun upsertNote(
        id: String,
        rawTitle: String,
        rawBody: String,
        tags: List<String> = emptyList()
    ): NoteItem? {
        val cleanId = id.trim()
        val cleanTitle = SecretRedactor.redact(rawTitle.trim())
        if (cleanId.isEmpty() || cleanTitle.isEmpty()) return null
        val item = NoteItem(
            id = cleanId,
            title = cleanTitle,
            body = SecretRedactor.redact(rawBody.trim()),
            tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        )
        notes[cleanId] = item
        return item
    }

    fun searchNotes(query: String): List<NoteItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return notes.values.toList()
        return notes.values.filter {
            it.title.lowercase().contains(q) ||
                it.body.lowercase().contains(q) ||
                it.tags.any { tag -> tag.lowercase().contains(q) }
        }
    }

    fun addTask(id: String, rawTitle: String, priority: Int = 2): TaskItem? {
        val cleanId = id.trim()
        val cleanTitle = SecretRedactor.redact(rawTitle.trim())
        if (cleanId.isEmpty() || cleanTitle.isEmpty()) return null
        val item = TaskItem(
            id = cleanId,
            title = cleanTitle,
            completed = false,
            priority = priority.coerceIn(1, 5)
        )
        tasks[cleanId] = item
        return item
    }

    fun toggleTask(id: String): TaskItem? {
        val existing = tasks[id.trim()] ?: return null
        val updated = existing.copy(completed = !existing.completed)
        tasks[existing.id] = updated
        return updated
    }

    fun listTasks(includeCompleted: Boolean = true): List<TaskItem> =
        tasks.values
            .filter { includeCompleted || !it.completed }
            .sortedBy { it.priority }
}

object SafeCalculator {
    private val allowedExprRegex = Regex("""^[0-9+\-*/().\s]+$""")

    fun evaluateBasic(expr: String): Double? {
        val trimmed = expr.trim()
        if (trimmed.isEmpty() || trimmed.length > 120 || !allowedExprRegex.matches(trimmed)) {
            return null
        }
        return try {
            val tokens = tokenize(trimmed) ?: return null
            val parser = ExpressionParser(tokens)
            val value = parser.parseExpression()
            if (!parser.isAtEnd() || value.isNaN() || value.isInfinite()) null else value
        } catch (_: Exception) {
            null
        }
    }

    private sealed class Token {
        data class Num(val value: Double) : Token()
        data class Op(val ch: Char) : Token()
        data object LParen : Token()
        data object RParen : Token()
    }

    private fun tokenize(input: String): List<Token>? {
        val out = ArrayList<Token>()
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || c == '.' -> {
                    val start = i
                    var dots = 0
                    while (i < input.length && (input[i].isDigit() || input[i] == '.')) {
                        if (input[i] == '.') dots++
                        if (dots > 1) return null
                        i++
                    }
                    val num = input.substring(start, i).toDoubleOrNull() ?: return null
                    out.add(Token.Num(num))
                }
                c == '(' -> {
                    out.add(Token.LParen)
                    i++
                }
                c == ')' -> {
                    out.add(Token.RParen)
                    i++
                }
                c in listOf('+', '-', '*', '/') -> {
                    out.add(Token.Op(c))
                    i++
                }
                else -> return null
            }
        }
        return out
    }

    private class ExpressionParser(private val tokens: List<Token>) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= tokens.size

        fun parseExpression(): Double {
            var result = parseTerm()
            while (!isAtEnd()) {
                val tok = tokens[pos]
                if (tok is Token.Op && (tok.ch == '+' || tok.ch == '-')) {
                    pos++
                    val rhs = parseTerm()
                    result = if (tok.ch == '+') result + rhs else result - rhs
                } else {
                    break
                }
            }
            return result
        }

        private fun parseTerm(): Double {
            var result = parseFactor()
            while (!isAtEnd()) {
                val tok = tokens[pos]
                if (tok is Token.Op && (tok.ch == '*' || tok.ch == '/')) {
                    pos++
                    val rhs = parseFactor()
                    if (tok.ch == '/' && rhs == 0.0) throw ArithmeticException("Division by zero")
                    result = if (tok.ch == '*') result * rhs else result / rhs
                } else {
                    break
                }
            }
            return result
        }

        private fun parseFactor(): Double {
            if (isAtEnd()) throw IllegalArgumentException("Unexpected end")
            val tok = tokens[pos]
            if (tok is Token.Op && tok.ch == '-') {
                pos++
                return -parseFactor()
            }
            if (tok is Token.Op && tok.ch == '+') {
                pos++
                return parseFactor()
            }
            if (tok is Token.Num) {
                pos++
                return tok.value
            }
            if (tok is Token.LParen) {
                pos++
                val inner = parseExpression()
                if (isAtEnd() || tokens[pos] !is Token.RParen) {
                    throw IllegalArgumentException("Missing closing parenthesis")
                }
                pos++
                return inner
            }
            throw IllegalArgumentException("Unexpected token")
        }
    }
}

enum class FocusPhase {
    IDLE,
    FOCUS,
    BREAK
}

data class FocusTimerState(
    val phase: FocusPhase = FocusPhase.IDLE,
    val remainingSeconds: Int = 0,
    val completedFocusBlocks: Int = 0
)

class FocusTimerController(
    private val focusSeconds: Int = 25 * 60,
    private val shortBreakSeconds: Int = 5 * 60
) {
    private var state = FocusTimerState()

    fun currentState(): FocusTimerState = state

    fun startFocus(): FocusTimerState {
        state = state.copy(phase = FocusPhase.FOCUS, remainingSeconds = focusSeconds.coerceAtLeast(1))
        return state
    }

    fun reset(): FocusTimerState {
        state = FocusTimerState(phase = FocusPhase.IDLE, remainingSeconds = 0, completedFocusBlocks = state.completedFocusBlocks)
        return state
    }

    fun tick(elapsedSeconds: Int): FocusTimerState {
        val delta = elapsedSeconds.coerceAtLeast(0)
        if (state.phase == FocusPhase.IDLE || delta == 0) return state

        val nextRemaining = state.remainingSeconds - delta
        if (nextRemaining > 0) {
            state = state.copy(remainingSeconds = nextRemaining)
            return state
        }

        state = when (state.phase) {
            FocusPhase.FOCUS -> FocusTimerState(
                phase = FocusPhase.BREAK,
                remainingSeconds = shortBreakSeconds.coerceAtLeast(1),
                completedFocusBlocks = state.completedFocusBlocks + 1
            )
            FocusPhase.BREAK -> FocusTimerState(
                phase = FocusPhase.IDLE,
                remainingSeconds = 0,
                completedFocusBlocks = state.completedFocusBlocks
            )
            FocusPhase.IDLE -> state
        }
        return state
    }
}
