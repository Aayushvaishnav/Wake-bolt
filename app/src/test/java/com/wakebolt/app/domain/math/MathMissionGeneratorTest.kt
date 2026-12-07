package com.wakebolt.app.domain.math

import com.wakebolt.app.domain.model.MathDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MathMissionGeneratorTest {

    @Test
    fun `generated problems always have non-negative integer answers matching expression`() {
        val rng = Random(12345)
        for (difficulty in MathDifficulty.entries) {
            val problems = MathMissionGenerator.generateSet(difficulty, 10, rng)
            assertEquals(10, problems.size)
            for (p in problems) {
                assertTrue("Expected non-negative answer for ${p.expression}, got ${p.answer}", p.answer >= 0)
                assertEquals(
                    "Evaluated answer mismatch for '${p.expression}'",
                    evaluateExpression(p.expression),
                    p.answer
                )
            }
        }
    }

    @Test
    fun `problem count is clamped between 1 and 10`() {
        assertEquals(1, MathMissionGenerator.generateSet(MathDifficulty.EASY, 0).size)
        assertEquals(10, MathMissionGenerator.generateSet(MathDifficulty.EXTREME, 99).size)
    }

    private fun evaluateExpression(expr: String): Int {
        val tokens = expr.split(" ")
        return when (tokens.size) {
            3 -> {
                val a = tokens[0].toInt()
                val b = tokens[2].toInt()
                when (tokens[1]) {
                    "+" -> a + b
                    "−" -> a - b
                    else -> error("Unknown op ${tokens[1]}")
                }
            }
            5 -> {
                val a = tokens[0].toInt()
                val op1 = tokens[1]
                val b = tokens[2].toInt()
                val op2 = tokens[3]
                val c = tokens[4].toInt()
                val first = when (op1) {
                    "×" -> a * b
                    "÷" -> a / b
                    else -> error("Unknown op1 $op1")
                }
                when (op2) {
                    "+" -> first + c
                    "−" -> first - c
                    else -> error("Unknown op2 $op2")
                }
            }
            else -> error("Unexpected token count in $expr")
        }
    }
}
