package pl.termo.s040

import org.junit.Assert.*
import org.junit.Test

class ThermalMathTest {
    private val w = 256
    private val h = 192
    private val n = w * h
    private fun sample(): ShortArray {
        val a = ShortArray(w * (h + 4)) { 9000 }
        val base = n + w
        val user = base + 127
        fun put(i: Int, f: Float) {
            val bits = f.toRawBits()
            a[i] = bits.toShort()
            a[i + 1] = (bits ushr 16).toShort()
        }
        a[base] = 9000; a[base+1] = 3000; a[base+2] = 3010
        for (i in 0..4) put(base+3+i*2, if (i == 0 || i == 4) 1f else 0f)
        a[n+1] = 8617
        put(user,0f); put(user+2,20f); put(user+4,20f)
        put(user+6,0.5f); put(user+8,0.98f); a[user+10] = 1
        a[0] = 9100
        return a
    }

    @Test fun validFrameAndExtrema() {
        ThermalMath.setHighRange(false)
        val f = ThermalMath.decode(sample(),w,h)
        assertTrue(f.tMin.isFinite())
        assertTrue(f.tMax >= f.tMin)
        assertEquals(f.raw.map { f.lut[it] }.maxOrNull()!!, f.tMax, 0f)
        assertEquals(f.raw.map { f.lut[it] }.minOrNull()!!, f.tMin, 0f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidMetadata() { ThermalMath.decode(ShortArray(w*(h+4)),w,h) }

    @Test(expected = IllegalArgumentException::class)
    fun partialFrame() { ThermalMath.decode(sample().copyOf(n),w,h) }

    @Test fun correctionIsRecordedPerFrame() {
        ThermalMath.setHighRange(true)
        try {
            val f = ThermalMath.decode(sample(),w,h)
            ThermalMath.setHighRange(false)
            assertEquals(1.17, f.correctionM,0.0)
            assertEquals(-40.9, f.correctionB,0.0)
        } finally { ThermalMath.setHighRange(false) }
    }
}
