package com.v2ray.ang.handler

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The pass the bot writes into the APK Signing Block (webapp.py apk_with_pass) is read back on the phone. */
class InetPulseEmbeddedPassTest {
    @TempDir
    lateinit var dir: File

    private fun le(size: Int, fill: ByteBuffer.() -> Unit): ByteArray =
        ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN).apply(fill).array()

    private fun pair(id: Int, value: ByteArray) = le(12 + value.size) {
        putLong(4L + value.size); putInt(id); put(value)
    }

    /** Minimal APK layout: entries, signing block with [pairs], central directory, end of central directory. */
    private fun apk(vararg pairs: ByteArray, withBlock: Boolean = true): File {
        val out = ByteArrayOutputStream()
        out.write(ByteArray(100) { 0x41 })                       // «local file entries»
        if (withBlock) {
            val body = pairs.fold(ByteArray(0)) { acc, p -> acc + p }
            val size = body.size + 24L
            out.write(le(8) { putLong(size) })
            out.write(body)
            out.write(le(8) { putLong(size) })
            out.write("APK Sig Block 42".toByteArray(Charsets.US_ASCII))
        }
        val cdOffset = out.size()
        val cd = ByteArray(46) { 0x43 }                          // «central directory»
        out.write(cd)
        out.write(le(22) {
            putInt(0x06054b50); putShort(0); putShort(0); putShort(1); putShort(1)
            putInt(cd.size); putInt(cdOffset); putShort(0)
        })
        return File(dir, "t${System.nanoTime()}.apk").apply { writeBytes(out.toByteArray()) }
    }

    private fun read(file: File) = RandomAccessFile(file, "r").use { InetPulseEmbeddedPass.find(it) }

    @Test
    fun findsPassNextToSignature() {
        val link = "https://inzuba.top:2096/f20t0y4cj3ivvtdi/abc123"
        val file = apk(
            pair(0x7109871a, ByteArray(40) { 1 }),               // v2 signature
            pair(InetPulseEmbeddedPass.PASS_BLOCK_ID, link.toByteArray()),
            pair(0x42726577, ByteArray(16)),                     // verity padding
        )
        assertEquals(link, read(file))
    }

    @Test
    fun plainApkHasNoPass() {
        assertNull(read(apk(pair(0x7109871a, ByteArray(40) { 1 }))))
        assertNull(read(apk(withBlock = false)))
        assertNull(read(File(dir, "junk.apk").apply { writeBytes(ByteArray(10)) }))
    }

    @Test
    fun brokenPairIsIgnored() {
        val broken = le(12) { putLong(1_000_000L); putInt(InetPulseEmbeddedPass.PASS_BLOCK_ID) }
        assertNull(read(apk(broken)))
    }
}
