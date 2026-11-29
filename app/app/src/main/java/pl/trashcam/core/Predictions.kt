package pl.trashcam.core

import kotlin.math.exp

object Predictions {
    fun argmax(p: FloatArray): Int {
        var best = 0
        for (i in 1 until p.size) if (p[i] > p[best]) best = i
        return best
    }
}

/**
 * Wygładzanie prawdopodobieństw w czasie (średnia wykładnicza ze stałą czasową [timeConstantSec]),
 * żeby wynik nie skakał z klatki na klatkę. Działa tak samo przy 10 i przy 30 klatkach na sekundę.
 */
class ProbabilitySmoother(private val timeConstantSec: Float) {
    private var state: FloatArray? = null
    private var lastNanos = 0L

    fun update(p: FloatArray, nowNanos: Long): FloatArray {
        val s = state
        if (s == null || s.size != p.size) {
            state = p.copyOf()
            lastNanos = nowNanos
            return p.copyOf()
        }
        val dt = ((nowNanos - lastNanos) / 1e9f).coerceIn(0f, 1f)
        lastNanos = nowNanos
        val a = 1f - exp(-dt / timeConstantSec)
        for (i in p.indices) s[i] += a * (p[i] - s[i])
        return s.copyOf()
    }
}

/**
 * Próg pewności z histerezą: "rozpoznano" dopiero od [enter], a z powrotem "nie rozpoznano"
 * dopiero poniżej [exit]. Bez tego przy pewności ok. progu napis przeskakiwałby co chwilę.
 */
class ConfidenceGate(private val enter: Float, private val exit: Float) {
    private var recognized = false

    fun update(confidence: Float): Boolean {
        recognized = if (recognized) confidence >= exit else confidence >= enter
        return recognized
    }
}

/** Liczba analizowanych klatek na sekundę w przesuwnym oknie czasu. */
class FpsMeter(private val windowNanos: Long = 1_500_000_000L) {
    private val stamps = ArrayDeque<Long>()

    fun tick(nowNanos: Long): Float {
        stamps.addLast(nowNanos)
        while (stamps.size > 2 && nowNanos - stamps.first() > windowNanos) stamps.removeFirst()
        if (stamps.size < 2) return 0f
        val span = stamps.last() - stamps.first()
        return if (span > 0) (stamps.size - 1) * 1e9f / span else 0f
    }
}
