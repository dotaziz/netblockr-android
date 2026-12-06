package io.github.dotaziz.netblockr

import java.nio.ByteBuffer

/** A UDP datagram to port 53 read from the tunnel, and the IP packet that answers it. */
class DnsDatagram(
    private val ipv6: Boolean,
    private val src: ByteArray,
    private val dst: ByteArray,
    private val srcPort: Int,
    val payload: ByteArray,
) {
    fun reply(dns: ByteArray): ByteArray {
        val udpLength = 8 + dns.size
        val udp = ByteBuffer.allocate(udpLength)
            .putShort(53).putShort(srcPort.toShort()).putShort(udpLength.toShort()).putShort(0).put(dns)
            .array()
        return if (ipv6) {
            val checksum = checksum(dst + src + int32(udpLength) + int32(17) + udp).let { if (it == 0) 0xFFFF else it }
            udp[6] = (checksum shr 8).toByte()
            udp[7] = checksum.toByte()
            ByteBuffer.allocate(40 + udpLength)
                .putInt(0x60000000).putShort(udpLength.toShort()).put(17).put(64).put(dst).put(src).put(udp)
                .array()
        } else {
            val header = ByteBuffer.allocate(20)
                .put(0x45).put(0).putShort((20 + udpLength).toShort()).putInt(0x4000)
                .put(64).put(17).putShort(0).put(dst).put(src)
                .array()
            val checksum = checksum(header)
            header[10] = (checksum shr 8).toByte()
            header[11] = checksum.toByte()
            header + udp
        }
    }

    companion object {
        private fun u16(b: ByteArray, i: Int) = ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)

        private fun int32(v: Int) = ByteBuffer.allocate(4).putInt(v).array()

        private fun checksum(data: ByteArray): Int {
            var sum = 0L
            var i = 0
            while (i + 1 < data.size) { sum += u16(data, i); i += 2 }
            if (i < data.size) sum += (data[i].toInt() and 0xFF) shl 8
            while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
            return sum.inv().toInt() and 0xFFFF
        }

        fun parse(packet: ByteArray, length: Int): DnsDatagram? {
            if (length < 28) return null
            val ipv6 = packet[0].toInt() ushr 4 == 6
            val udp: Int
            val src: ByteArray
            val dst: ByteArray
            if (ipv6) {
                if (length < 48 || packet[6].toInt() != 17) return null
                udp = 40
                src = packet.copyOfRange(8, 24)
                dst = packet.copyOfRange(24, 40)
            } else {
                if (packet[9].toInt() != 17) return null
                udp = (packet[0].toInt() and 0xF) * 4
                src = packet.copyOfRange(12, 16)
                dst = packet.copyOfRange(16, 20)
            }
            if (udp + 8 > length || u16(packet, udp + 2) != 53) return null
            val end = minOf(length, udp + u16(packet, udp + 4))
            return DnsDatagram(ipv6, src, dst, u16(packet, udp), packet.copyOfRange(udp + 8, end))
        }
    }
}
