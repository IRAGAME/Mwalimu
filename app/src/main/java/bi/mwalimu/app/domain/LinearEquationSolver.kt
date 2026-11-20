package bi.mwalimu.app.domain

import java.util.Locale
import kotlin.math.abs

data class EquationSolution(
    val equation: String,
    val steps: List<String>,
    val answer: String,
)

/**
 * Résolveur d'équations linéaires du type ax + b = cx + d.
 * Il sert de "calculateur fiable" : l'IA ne doit jamais inventer un résultat
 * quand une règle mathématique exacte peut être appliquée.
 */
object LinearEquationSolver {

    private val equationPattern =
        Regex("""[-+]?[0-9xX.,\s*/×÷]+=[-+]?[0-9xX.,\s*/×÷]+""")

    fun solveFromQuestion(question: String): EquationSolution? {
        val candidate = equationPattern.find(question)?.value?.trim() ?: return null
        if (!candidate.contains('x', ignoreCase = true)) return null
        return solve(candidate)
    }

    fun solve(rawEquation: String): EquationSolution? {
        val sides = rawEquation.split("=")
        if (sides.size != 2) return null
        val left = parseSide(sides[0]) ?: return null
        val right = parseSide(sides[1]) ?: return null

        val a = left.first - right.first
        val b = right.second - left.second
        val equation = "${clean(sides[0])} = ${clean(sides[1])}"

        if (abs(a) < 1e-9) {
            return if (abs(b) < 1e-9) {
                EquationSolution(
                    equation = equation,
                    steps = listOf(
                        "Équation : $equation",
                        "Les deux membres sont équivalents : l'équation est toujours vraie.",
                    ),
                    answer = "Une infinité de solutions.",
                )
            } else {
                EquationSolution(
                    equation = equation,
                    steps = listOf(
                        "Équation : $equation",
                        "Les x s'annulent et il reste une égalité fausse.",
                    ),
                    answer = "Aucune solution.",
                )
            }
        }

        val x = b / a
        val steps = buildList {
            add("Équation : $equation")
            if (abs(right.first) > 1e-9) {
                add("On regroupe les x dans le membre de gauche : ${fmt(a)}x = ${fmt(b)}")
            } else {
                add("On isole le terme en x : ${fmt(a)}x = ${fmt(b)}")
            }
            add("On divise les deux membres par ${fmt(a)} : x = ${fmt(b)} ÷ ${fmt(a)}")
            add("x = ${fmt(x)}")
            add("Vérifie en remplaçant x par ${fmt(x)} dans l'équation de départ.")
        }

        return EquationSolution(
            equation = equation,
            steps = steps,
            answer = "x = ${fmt(x)}",
        )
    }

    /** Retourne (coefficient de x, constante). */
    private fun parseSide(rawSide: String): Pair<Double, Double>? {
        var side = clean(rawSide).replace(" ", "")
        if (side.isEmpty()) return null
        if (side.first() != '+' && side.first() != '-') side = "+$side"

        val terms = side.split(Regex("(?=[+-])")).filter { it.isNotBlank() }
        var coefficient = 0.0
        var constant = 0.0

        for (rawTerm in terms) {
            var term = rawTerm
            val sign = if (term.startsWith("-")) -1.0 else 1.0
            if (term.startsWith("+") || term.startsWith("-")) term = term.drop(1)
            if (term.isBlank()) return null

            val xCount = term.count { it == 'x' || it == 'X' }
            if (xCount > 1) return null

            if (xCount == 1) {
                val before = term.substringBefore('x').substringBefore('X')
                val after = term.substringAfter('x').substringAfter('X')
                var value = when (before) {
                    "", "*" -> 1.0
                    else -> evalNumber(before.removeSuffix("*")) ?: return null
                }
                if (after.isNotBlank()) {
                    if (!after.startsWith("/")) return null
                    val divisor = evalNumber(after.drop(1)) ?: return null
                    if (abs(divisor) < 1e-9) return null
                    value /= divisor
                }
                coefficient += sign * value
            } else {
                val value = evalNumber(term) ?: return null
                constant += sign * value
            }
        }
        return coefficient to constant
    }

    /** Évalue une suite de nombres séparés par * ou / (sans parenthèses). */
    private fun evalNumber(expression: String): Double? {
        if (expression.isBlank()) return null
        val parts = expression.split(Regex("(?=[*/])|(?<=[*/])"))
            .filter { it.isNotBlank() }
        if (parts.isEmpty()) return null

        var value = parts.first().toDoubleOrNull() ?: return null
        var i = 1
        while (i < parts.size) {
            val operator = parts[i]
            val operand = parts.getOrNull(i + 1)?.toDoubleOrNull() ?: return null
            value = when (operator) {
                "*" -> value * operand
                "/" -> {
                    if (abs(operand) < 1e-9) return null
                    value / operand
                }
                else -> return null
            }
            i += 2
        }
        return value
    }

    private fun clean(value: String): String =
        value.trim()
            .replace('×', '*')
            .replace('÷', '/')
            .replace(',', '.')
            .replace(Regex("\\s+"), " ")

    private fun fmt(value: Double): String {
        val rounded = Math.round(value * 100.0) / 100.0
        return if (abs(rounded - rounded.toLong()) < 1e-9) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.FRANCE, "%.2f", rounded).trimEnd('0').trimEnd('.')
        }
    }
}
