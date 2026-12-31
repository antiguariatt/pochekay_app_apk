package com.yurii.sip
import java.time.*
import kotlin.math.roundToInt

data class Profile(
    val onboarded: Boolean = false, val age: Int = 30, val weight: Int = 70, val target: Int = 9,
    val wake: Int = 7 * 60, val sleep: Int = 23 * 60, val interval: Int = 90,
    val mgPerG: Float = 9f, val teaMl: Int = 200, val teaMg: Int = 40,
)

object Calc {
    const val GLASS_ML = 250
    /** General heuristic (ml per kg by age), not a clinical formula. */
    fun targetGlasses(age: Int, kg: Int): Int {
        val mlPerKg = when { age < 31 -> 35; age <= 55 -> 33; else -> 30 }
        return (kg * mlPerKg / GLASS_ML.toFloat()).roundToInt().coerceIn(4, 16)
    }
    fun espressoMg(doseG: Float, mgPerG: Float) = (doseG.coerceAtLeast(0f) * mgPerG).roundToInt()
    /** Adults: 400 mg. Under 18: 2.5 mg/kg, capped at 100 mg. */
    fun ceilingMg(age: Int, kg: Int) = if (age >= 18) 400 else minOf(100, (kg * 2.5f).roundToInt())
    fun window(p: Profile) = (p.sleep - p.wake + 1440) % 1440
    /** Slot offsets after wake: spread evenly, last glass 2 h before sleep. */
    fun slots(p: Profile): List<Int> {
        val span = window(p) - 120
        return List(p.target) { it * span / (p.target - 1).coerceAtLeast(1) }
    }
    const val TEA_ML = 200
    const val TEA_MG = 40
    /** The hydration day starts at wake time, so 01:00 still counts as yesterday. */
    fun day(now: LocalDateTime, wake: Int): LocalDate = now.minusMinutes(wake.toLong()).toLocalDate()
    fun sinceWake(now: LocalDateTime, wake: Int) = (now.hour * 60 + now.minute - wake + 1440) % 1440
    fun clock(min: Int) = "%02d:%02d".format(min / 60 % 24, min % 60)
    fun streak(met: Set<LocalDate>, today: LocalDate): Int {
        var d = if (today in met) today else today.minusDays(1)
        var n = 0
        while (d in met) { n++; d = d.minusDays(1) }
        return n
    }
}
