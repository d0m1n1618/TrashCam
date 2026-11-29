package pl.trashcam.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** Stabilizacja wyniku: uśrednianie w czasie i próg pewności z histerezą. */
class StabilityTest {

    @Test
    fun smootherIsTimeBased() {
        // po jednej stałej czasowej wynik przechodzi ok. 63% drogi, niezależnie od liczby klatek na sekundę
        val s30 = ProbabilitySmoother(timeConstantSec = 0.6f)
        s30.update(floatArrayOf(1f, 0f), nowNanos = 0L)
        var out30 = floatArrayOf()
        for (i in 1..18) out30 = s30.update(floatArrayOf(0f, 1f), nowNanos = i * 33_333_333L) // 30 kl./s
        assertEquals(0.632f, out30[1], 0.01f)

        val s10 = ProbabilitySmoother(timeConstantSec = 0.6f)
        s10.update(floatArrayOf(1f, 0f), nowNanos = 0L)
        var out10 = floatArrayOf()
        for (i in 1..6) out10 = s10.update(floatArrayOf(0f, 1f), nowNanos = i * 100_000_000L) // 10 kl./s
        assertEquals(out30[1], out10[1], 0.01f)
    }

    @Test
    fun gateHasHysteresis() {
        val g = ConfidenceGate(enter = 0.9f, exit = 0.85f)
        assertEquals(false, g.update(0.88f))
        assertEquals(true, g.update(0.91f))
        assertEquals(true, g.update(0.87f)) // między 85% a 90%: zostaje rozpoznane
        assertEquals(false, g.update(0.84f))
        assertEquals(false, g.update(0.89f)) // znowu potrzeba 90%
        assertEquals(true, g.update(0.95f))
    }
}
