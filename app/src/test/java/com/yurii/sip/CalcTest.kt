package com.yurii.sip
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class CalcTest {
    @Test fun target() {
        assertEquals(9, Calc.targetGlasses(35, 70))   // 2310 ml
        assertEquals(10, Calc.targetGlasses(25, 70))  // 2450 ml
        assertEquals(4, Calc.targetGlasses(70, 30))
        assertEquals(16, Calc.targetGlasses(20, 200))
    }
    @Test fun caffeine() {
        assertEquals(162, Calc.espressoMg(18f, 9f))
        assertEquals(0, Calc.espressoMg(-1f, 9f))
        assertEquals(400, Calc.ceilingMg(35, 70))
        assertEquals(100, Calc.ceilingMg(16, 60))
    }
    @Test fun schedule() {
        val p = Profile(target = 9, wake = 420, sleep = 1380, interval = 90)
        assertEquals(9, Calc.slots(p).size)
        assertEquals(720, Calc.slots(p).last())
        assertTrue(Calc.slots(p.copy(interval = 360)).last() < Calc.window(p))
        assertEquals(LocalDate.of(2026, 12, 30), Calc.day(LocalDateTime.of(2026, 12, 31, 1, 0), 420))
    }
}
