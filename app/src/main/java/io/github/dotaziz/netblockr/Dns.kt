package io.github.dotaziz.netblockr

import java.io.ByteArrayOutputStream
import kotlin.random.Random

/** Minimal DNS message handling: read the question, build answers, parse upstream replies. */
object Dns {
    const val TYPE_A = 1
    const val TYPE_AAAA = 28
    const val RCODE_OK = 0

    class Question(val name: String, val type: Int, val end: Int)

    private fun u16(b: ByteArray, i: Int) = ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)

    fun question(msg: ByteArray): Question? {
        if (msg.size < 12 || u16(msg, 4) != 1) return null
        val name = StringBuilder()
        var i = 12
        while (true) {
            if (i >= msg.size) return null
            val len = msg[i].toInt() and 0xFF
            if (len == 0) { i++; break }
            if (len and 0xC0 != 0 || i + 1 + len > msg.size) return null
            if (name.isNotEmpty()) name.append('.')
            for (k in i + 1..i + len) name.append((msg[k].toInt() and 0xFF).toChar().lowercaseChar())
            i += 1 + len
        }
        if (i + 4 > msg.size) return null
        return Question(name.toString(), u16(msg, i), i + 4)
    }

    /** A reply to [query] carrying [rdatas] as records of the question's own name and type. */
    fun reply(query: ByteArray, q: Question, rcode: Int, rdatas: List<ByteArray> = emptyList()): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(query, 0, 2)
        out.write(0x80 or (query[2].toInt() and 0x79)) // QR, keep opcode and RD
        out.write(0x80 or rcode) // RA
        out.write(byteArrayOf(0, 1, 0, rdatas.size.toByte(), 0, 0, 0, 0))
        out.write(query, 12, q.end - 12)
        for (rdata in rdatas) {
            out.write(byteArrayOf(0xC0.toByte(), 12, (q.type shr 8).toByte(), q.type.toByte(), 0, 1, 0, 0, 1, 44))
            out.write(rdata.size shr 8)
            out.write(rdata.size)
            out.write(rdata)
        }
        return out.toByteArray()
    }

    fun query(name: String, type: Int): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(Random.nextBytes(2))
        out.write(byteArrayOf(1, 0, 0, 1, 0, 0, 0, 0, 0, 0))
        for (label in name.split('.')) {
            out.write(label.length)
            out.write(label.toByteArray())
        }
        out.write(byteArrayOf(0, (type shr 8).toByte(), type.toByte(), 0, 1))
        return out.toByteArray()
    }

    /** Record data of every answer of [type] in an upstream reply. */
    fun answers(msg: ByteArray, type: Int): List<ByteArray> {
        if (msg.size < 12) return emptyList()
        var i = 12
        repeat(u16(msg, 4)) { i = skipName(msg, i) + 4 }
        val found = mutableListOf<ByteArray>()
        repeat(u16(msg, 6)) {
            i = skipName(msg, i)
            if (i + 10 > msg.size) return found
            val recordType = u16(msg, i)
            val length = u16(msg, i + 8)
            i += 10
            if (i + length > msg.size) return found
            if (recordType == type) found += msg.copyOfRange(i, i + length)
            i += length
        }
        return found
    }

    private fun skipName(msg: ByteArray, start: Int): Int {
        var i = start
        while (i < msg.size) {
            val len = msg[i].toInt() and 0xFF
            if (len == 0) return i + 1
            if (len and 0xC0 == 0xC0) return i + 2
            i += 1 + len
        }
        return i
    }
}
