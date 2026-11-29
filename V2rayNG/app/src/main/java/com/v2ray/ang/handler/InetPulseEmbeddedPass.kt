package com.v2ray.ang.handler

import android.content.Context
import com.v2ray.ang.AppConfig
import com.v2ray.ang.util.LogUtil
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * InetPulse: the bot hands each friend an APK with their pass (subscription link) written into the
 * APK Signing Block as an extra ID-value pair. Signature schemes v2/v3 do not cover that block's
 * extra pairs, so the APK installs normally, and on the first start the app imports the pass by itself —
 * no «Вставить ссылку». The server side is `apk_with_pass()` in the bot's webapp.py.
 */
object InetPulseEmbeddedPass {
    /** Pair ID «IPPS»; must match INET_PASS_ID in webapp.py. */
    const val PASS_BLOCK_ID = 0x49505053

    private const val EOCD_SIGNATURE = 0x06054b50
    private const val EOCD_MIN_SIZE = 22
    private const val EOCD_MAX_SEARCH = EOCD_MIN_SIZE + 0xFFFF
    private const val FOOTER_SIZE = 24
    private const val MAX_BLOCK_SIZE = 16L * 1024 * 1024
    private val SIGNING_BLOCK_MAGIC = "APK Sig Block 42".toByteArray(Charsets.US_ASCII)

    /** The pass written into this app's own APK, or null for a plain APK. Reads the file — call off the main thread. */
    fun read(context: Context): String? = try {
        RandomAccessFile(context.applicationInfo.sourceDir, "r").use { find(it) }
    } catch (e: Exception) {
        LogUtil.w(AppConfig.TAG, "InetPulse: embedded pass not read from own APK", e)
        null
    }

    /** Parses the APK Signing Block of [apk] and returns the value of the [PASS_BLOCK_ID] pair. */
    internal fun find(apk: RandomAccessFile): String? {
        val length = apk.length()
        if (length < EOCD_MIN_SIZE) return null
        val tailSize = minOf(length, EOCD_MAX_SEARCH.toLong()).toInt()
        val tail = ByteArray(tailSize)
        apk.seek(length - tailSize)
        apk.readFully(tail)
        val tailBuf = ByteBuffer.wrap(tail).order(ByteOrder.LITTLE_ENDIAN)
        var eocd = -1
        for (i in tailSize - EOCD_MIN_SIZE downTo 0) {
            if (tailBuf.getInt(i) == EOCD_SIGNATURE) {
                eocd = i
                break
            }
        }
        if (eocd < 0) return null
        val centralDirOffset = tailBuf.getInt(eocd + 16).toLong() and 0xFFFFFFFFL
        if (centralDirOffset < FOOTER_SIZE + 8 || centralDirOffset > length) return null

        val footer = ByteArray(FOOTER_SIZE)
        apk.seek(centralDirOffset - FOOTER_SIZE)
        apk.readFully(footer)
        if (!footer.copyOfRange(8, FOOTER_SIZE).contentEquals(SIGNING_BLOCK_MAGIC)) return null
        val blockSize = ByteBuffer.wrap(footer).order(ByteOrder.LITTLE_ENDIAN).getLong(0)
        if (blockSize < FOOTER_SIZE || blockSize > MAX_BLOCK_SIZE || blockSize > centralDirOffset - 8) return null
        val blockStart = centralDirOffset - blockSize - 8

        val pairs = ByteArray((blockSize - FOOTER_SIZE + 8).toInt())
        apk.seek(blockStart)
        apk.readFully(pairs)
        val buf = ByteBuffer.wrap(pairs).order(ByteOrder.LITTLE_ENDIAN)
        if (buf.getLong() != blockSize) return null
        while (buf.remaining() >= 12) {
            val pairSize = buf.getLong()
            if (pairSize < 4 || pairSize > buf.remaining()) return null
            val id = buf.getInt()
            val valueSize = (pairSize - 4).toInt()
            if (id == PASS_BLOCK_ID) {
                val value = ByteArray(valueSize)
                buf.get(value)
                return String(value, Charsets.UTF_8).trim().ifEmpty { null }
            }
            buf.position(buf.position() + valueSize)
        }
        return null
    }
}
