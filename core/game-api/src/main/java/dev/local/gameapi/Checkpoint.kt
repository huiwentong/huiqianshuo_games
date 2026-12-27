package dev.local.gameapi

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.util.Base64
import java.util.zip.CRC32

/** Small, versioned, per-game snapshots. Invalid data must never replace permanent records. */
object Checkpoint {
    fun encode(format: String, writeBody: DataOutputStream.() -> Unit): String {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use {
            it.writeUTF(format)
            it.writeBody()
            it.writeInt(CRC32().apply { update(bytes.toByteArray()) }.value.toInt())
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray())
    }

    fun <T> decode(value: String?, format: String, readBody: DataInputStream.() -> T): T? {
        if (value.isNullOrEmpty() || value.length > 262144) return null
        return try {
            val bytes = Base64.getDecoder().decode(value)
            require(bytes.size > 4)
            val crc = CRC32().apply { update(bytes, 0, bytes.size - 4) }.value.toInt()
            require(ByteBuffer.wrap(bytes).getInt(bytes.size - 4) == crc)
            DataInputStream(ByteArrayInputStream(bytes, 0, bytes.size - 4)).use {
                require(it.readUTF() == format)
                val result = it.readBody()
                require(it.available() == 0)
                result
            }
        } catch (_: Exception) {
            null
        }
    }
}

fun DataInputStream.intIn(range: IntRange) = readInt().also { require(it in range) }
fun DataInputStream.finite() = readFloat().also { require(it.isFinite()) }
