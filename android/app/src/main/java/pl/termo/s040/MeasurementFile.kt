package pl.termo.s040

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Caly pomiar w jednym pliku .termo: surowa klatka (uint16 LE) + znacznik + opis "klucz=wartosc". Czyta go web/core.js. */
object MeasurementFile {
    const val MAGIC = "\nTERMO1\n"
    fun pack(source: ShortArray, info: String): ByteArray {
        val tail = (MAGIC + info).toByteArray(Charsets.UTF_8)
        return ByteBuffer.allocate(source.size * 2 + tail.size).order(ByteOrder.LITTLE_ENDIAN).apply {
            for (v in source) putShort(v)
            put(tail)
        }.array()
    }
}
