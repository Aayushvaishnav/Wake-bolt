package com.wakebolt.app.domain.math

import com.wakebolt.app.domain.model.MathDifficulty
import kotlin.random.Random

data class MathProblem(
    val expression: String,
    val answer: Int
)

object MathMissionGenerator {

    fun generateSet(
        difficulty: MathDifficulty,
        count: Int,
        random: Random = Random.Default
    ): List<MathProblem> {
        val safeCount = count.coerceIn(1, 10)
        return List(safeCount) { generateOne(difficulty, random) }
    }

    fun generateOne(
        difficulty: MathDifficulty,
        random: Random = Random.Default
    ): MathProblem = when (difficulty) {
        MathDifficulty.EASY -> generateEasy(random)
        MathDifficulty.NORMAL -> generateNormal(random)
        MathDifficulty.HARD -> generateHard(random)
        MathDifficulty.EXTREME -> generateExtreme(random)
    }

    private fun generateEasy(random: Random): MathProblem {
        val isAdd = random.nextBoolean()
        return if (isAdd) {
            val a = random.nextInt(2, 10)
            val b = random.nextInt(2, 10)
            MathProblem("$a + $b", a + b)
        } else {
            val b = random.nextInt(1, 9)
            val a = random.nextInt(b, 10)
            MathProblem("$a − $b", a - b)
        }
    }

    private fun generateNormal(random: Random): MathProblem {
        val isAdd = random.nextBoolean()
        return if (isAdd) {
            val a = random.nextInt(14, 99)
            val b = random.nextInt(12, 99)
            MathProblem("$a + $b", a + b)
        } else {
            val b = random.nextInt(12, 75)
            val a = random.nextInt(b + 5, 100)
            MathProblem("$a − $b", a - b)
        }
    }

    private fun generateHard(random: Random): MathProblem {
        val a = random.nextInt(6, 18)
        val b = random.nextInt(3, 10)
        val product = a * b
        val isAdd = random.nextBoolean()
        return if (isAdd) {
            val c = random.nextInt(7, 39)
            MathProblem("$a × $b + $c", product + c)
        } else {
            val maxSub = (product - 1).coerceAtLeast(1)
            val c = random.nextInt(1, minOf(39, maxSub) + 1)
            MathProblem("$a × $b − $c", product - c)
        }
    }

    private fun generateExtreme(random: Random): MathProblem {
        return if (random.nextBoolean()) {
            val a = random.nextInt(14, 38)
            val b = random.nextInt(4, 13)
            val product = a * b
            val isAdd = random.nextBoolean()
            if (isAdd) {
                val c = random.nextInt(15, 85)
                MathProblem("$a × $b + $c", product + c)
            } else {
                val c = random.nextInt(12, minOf(75, product - 1) + 1)
                MathProblem("$a × $b − $c", product - c)
            }
        } else {
            val divisor = random.nextInt(4, 13)
            val quotient = random.nextInt(12, 32)
            val dividend = divisor * quotient
            val c = random.nextInt(14, 68)
            if (random.nextBoolean()) {
                MathProblem("$dividend ÷ $divisor + $c", quotient + c)
            } else {
                val sub = random.nextInt(3, quotient)
                MathProblem("$dividend ÷ $divisor − $sub", quotient - sub)
            }
        }
    }
}
