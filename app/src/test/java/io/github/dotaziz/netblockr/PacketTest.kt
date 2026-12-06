package io.github.dotaziz.netblockr

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.nio.ByteBuffer
import kotlin.random.Random

class PacketTest {
    private val query = Dns.query("facebook.com", Dns.TYPE_A)

    private fun u16(b: ByteArray, i: Int) = ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)

    /** One's-complement sum; a correct checksum makes the covered bytes sum to 0xFFFF. */
    private fun onesSum(data: ByteArray): Int {
        var sum = 0L
        var i = 0
        while (i + 1 < data.size) { sum += u16(data, i); i += 2 }
        if (i < data.size) sum += (data[i].toInt() and 0xFF) shl 8
        while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
        return sum.toInt()
    }

    private fun udp(srcPort: Int, payload: ByteArray) =
        ByteBuffer.allocate(8 + payload.size).putShort(srcPort.toShort()).putShort(53)
            .putShort((8 + payload.size).toShort()).putShort(0).put(payload).array()

    private val client4 = byteArrayOf(10, 111, 222.toByte(), 1)
    private val server4 = byteArrayOf(10, 111, 222.toByte(), 2)

    private fun ipv4(payload: ByteArray): ByteArray {
        val u = udp(40000, payload)
        return ByteBuffer.allocate(20 + u.size).put(0x45).put(0).putShort((20 + u.size).toShort()).putInt(0)
            .put(64).put(17).putShort(0).put(client4).put(server4).put(u).array()
    }

    private val client6 = ByteArray(16) { if (it == 15) 1 else 0 }.also { it[0] = 0xfd.toByte() }
    private val server6 = ByteArray(16) { if (it == 15) 2 else 0 }.also { it[0] = 0xfd.toByte() }

    private fun ipv6(payload: ByteArray): ByteArray {
        val u = udp(40000, payload)
        return ByteBuffer.allocate(40 + u.size).putInt(0x60000000).putShort(u.size.toShort()).put(17).put(64)
            .put(client6).put(server6).put(u).array()
    }

    @Test
    fun readsTheQuestion() {
        val q = assertNotNull(Dns.question(query)).let { Dns.question(query)!! }
        assertEquals("facebook.com", q.name)
        assertEquals(Dns.TYPE_A, q.type)
    }

    @Test
    fun ipv4ReplyHasValidChecksumAndSwappedEndpoints() {
        val packet = ipv4(query)
        val datagram = DnsDatagram.parse(packet, packet.size)!!
        assertArrayEquals(query, datagram.payload)
        val reply = datagram.reply(Dns.reply(query, Dns.question(query)!!, Dns.RCODE_OK, listOf(ByteArray(4))))
        assertEquals(0xFFFF, onesSum(reply.copyOfRange(0, 20)))
        assertArrayEquals(server4, reply.copyOfRange(12, 16))
        assertArrayEquals(client4, reply.copyOfRange(16, 20))
        assertEquals(53, u16(reply, 20))
        assertEquals(40000, u16(reply, 22))
        assertEquals(reply.size, u16(reply, 2))
        val answer = Dns.answers(reply.copyOfRange(28, reply.size), Dns.TYPE_A)
        assertArrayEquals(ByteArray(4), answer.single())
    }

    @Test
    fun ipv6ReplyHasValidUdpChecksum() {
        val packet = ipv6(query)
        val datagram = DnsDatagram.parse(packet, packet.size)!!
        val reply = datagram.reply(Dns.reply(query, Dns.question(query)!!, Dns.RCODE_OK))
        val udpPart = reply.copyOfRange(40, reply.size)
        val pseudo = reply.copyOfRange(8, 40) + ByteBuffer.allocate(8).putInt(udpPart.size).putInt(17).array()
        assertEquals(0xFFFF, onesSum(pseudo + udpPart))
        assertArrayEquals(server6, reply.copyOfRange(8, 24))
    }

    @Test
    fun replyKeepsIdAndQuestion() {
        val reply = Dns.reply(query, Dns.question(query)!!, Dns.RCODE_OK)
        assertArrayEquals(query.copyOfRange(0, 2), reply.copyOfRange(0, 2))
        assertEquals("facebook.com", Dns.question(reply)!!.name)
        assertEquals(0x80, reply[2].toInt() and 0x80)
    }

    @Test
    fun parsesCompressedUpstreamAnswers() {
        val q = Dns.query("forcesafesearch.google.com", Dns.TYPE_A)
        val record = byteArrayOf(0xC0.toByte(), 12, 0, 1, 0, 1, 0, 0, 0, 60, 0, 4, 216.toByte(), 239.toByte(), 38, 120)
        val response = q.copyOf().also { it[2] = 0x81.toByte(); it[3] = 0x80.toByte(); it[7] = 1 } + record
        assertArrayEquals(byteArrayOf(216.toByte(), 239.toByte(), 38, 120), Dns.answers(response, Dns.TYPE_A).single())
        assertEquals(0, Dns.answers(response, Dns.TYPE_AAAA).size)
    }

    @Test
    fun malformedInputNeverThrows() {
        val random = Random(42)
        repeat(20_000) {
            val bytes = random.nextBytes(random.nextInt(0, 120))
            DnsDatagram.parse(bytes, bytes.size)?.let { Dns.question(it.payload) }
            Dns.question(bytes)
            Dns.answers(bytes, Dns.TYPE_A)
        }
        // Valid headers with garbage after them.
        repeat(5_000) {
            val packet = ipv4(random.nextBytes(random.nextInt(0, 60)))
            DnsDatagram.parse(packet, packet.size)?.let { Dns.question(it.payload) }
        }
    }
}
