package com.jarvis.os.modules.daily

enum class FocusPhase {
    IDLE,
    FOCUS,
    SHORT_BREAK,
    LONG_BREAK
}

data class FocusSessionState(
    val phase: FocusPhase = FocusPhase.IDLE,
    val remainingSeconds: Int = 0,
    val completedFocusBlocks: Int = 0
)

class FocusTimerController(
    private val focusSeconds: Int = 25 * 60,
    private val shortBreakSeconds: Int = 5 * 60,
    private val longBreakSeconds: Int = 15 * 60
) {
    private var state = FocusSessionState()

    fun currentState(): FocusSessionState = state

    fun startFocus(): FocusSessionState {
        state = state.copy(
            phase = FocusPhase.FOCUS,
            remainingSeconds = focusSeconds.coerceAtLeast(10)
        )
        return state
    }

    fun tick(elapsedSeconds: Int = 1): FocusSessionState {
        if (state.phase == FocusPhase.IDLE) return state
        val step = elapsedSeconds.coerceAtLeast(1)
        val nextRem = state.remainingSeconds - step
        if (nextRem > 0) {
            state = state.copy(remainingSeconds = nextRem)
            return state
        }
        state = when (state.phase) {
            FocusPhase.FOCUS -> {
                val blocks = state.completedFocusBlocks + 1
                val nextPhase = if (blocks % 4 == 0) FocusPhase.LONG_BREAK else FocusPhase.SHORT_BREAK
                val nextDuration = if (nextPhase == FocusPhase.LONG_BREAK) longBreakSeconds else shortBreakSeconds
                FocusSessionState(
                    phase = nextPhase,
                    remainingSeconds = nextDuration.coerceAtLeast(10),
                    completedFocusBlocks = blocks
                )
            }
            FocusPhase.SHORT_BREAK, FocusPhase.LONG_BREAK -> {
                FocusSessionState(
                    phase = FocusPhase.IDLE,
                    remainingSeconds = 0,
                    completedFocusBlocks = state.completedFocusBlocks
                )
            }
            FocusPhase.IDLE -> state
        }
        return state
    }

    fun reset(): FocusSessionState {
        state = FocusSessionState(
            phase = FocusPhase.IDLE,
            remainingSeconds = 0,
            completedFocusBlocks = state.completedFocusBlocks
        )
        return state
    }
}

object SafeCalculator {
    private val allowedCharsRegex = Regex("""^[0-9+\-*/().\s]+$""")

    fun evaluateBasic(rawExpr: String): Double? {
        val expr = rawExpr.trim()
        if (expr.isEmpty() || expr.length > 120 || !allowedCharsRegex.matches(expr)) {
            return null
        }
        return try {
            val tokens = tokenize(expr) ?: return null
            val parser = Parser(tokens)
            val value = parser.parseExpression()
            if (parser.hasRemaining() || value.isNaN() || value.isInfinite()) null else value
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
                c == '+' || c == '-' || c == '*' || c == '/' -> {
                    out.add(Token.Op(c))
                    i++
                }
                c == '(' -> {
                    out.add(Token.LParen)
                    i++
                }
                c == ')' -> {
                    out.add(Token.RParen)
                    i++
                }
                else -> return null
            }
        }
        return out
    }

    private class Parser(private val tokens: List<Token>) {
        private var pos = 0

        fun hasRemaining(): Boolean = pos < tokens.size

        fun parseExpression(): Double {
            var acc = parseTerm()
            while (pos < tokens.size) {
                val t = tokens[pos]
                if (t is Token.Op && (t.ch == '+' || t.ch == '-')) {
                    pos++
                    val rhs = parseTerm()
                    acc = if (t.ch == '+') acc + rhs else acc - rhs
                } else {
                    break
                }
            }
            return acc
        }

        private fun parseTerm(): Double {
            var acc = parseFactor()
            while (pos < tokens.size) {
                val t = tokens[pos]
                if (t is Token.Op && (t.ch == '*' || t.ch == '/')) {
                    pos++
                    val rhs = parseFactor()
                    if (t.ch == '/') {
                        if (rhs == 0.0) throw ArithmeticException("Division by zero")
                        acc /= rhs
                    } else {
                        acc *= rhs
                    }
                } else {
                    break
                }
            }
            return acc
        }

        private fun parseFactor(): Double {
            if (pos >= tokens.size) throw IllegalArgumentException("Unexpected end")
            val t = tokens[pos]
            if (t is Token.Op && (t.ch == '+' || t.ch == '-')) {
                pos++
                val v = parseFactor()
                return if (t.ch == '-') -v else v
            }
            if (t is Token.Num) {
                pos++
                return t.value
            }
            if (t is Token.LParen) {
                pos++
                val inside = parseExpression()
                if (pos >= tokens.size || tokens[pos] !is Token.RParen) {
                    throw IllegalArgumentException("Missing closing parenthesis")
                }
                pos++
                return inside
            }
            throw IllegalArgumentException("Unexpected token")
        }
    }
}
