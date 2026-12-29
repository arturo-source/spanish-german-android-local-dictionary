package io.github.arturosource.esde

import android.content.Context
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.github.arturosource.esde.core.Dictionary
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream

/**
 * SQLite needs a real file, so the database is unpacked from the APK once per dictionary version.
 *
 * The version is the CRC in the gzip trailer: 8 bytes read straight from the (uncompressed) asset, so
 * checking that everything is in place costs nothing at start-up.
 */
class DictionaryFile(private val context: Context) {
    private val directory: File = context.noBackupFilesDir

    /** Returns the ready-to-open file; [onProgress] receives 0..1 only if it has to be unpacked. */
    fun prepare(onProgress: (Float) -> Unit): File {
        val (crc, size) = trailer()
        val target = File(directory, "dictionary-%08x-$INDEX_VERSION.db".format(crc))
        if (target.length() >= size) return target // the rename below is the last step

        directory.listFiles { file -> file.name.startsWith("dictionary-") }?.forEach { it.delete() }
        val partial = File(directory, "dictionary-partial")
        onProgress(0f)
        GZIPInputStream(context.assets.open(ASSET), 1 shl 16).use { input ->
            FileOutputStream(partial).use { output ->
                val buffer = ByteArray(1 shl 18)
                var written = 0L
                while (true) {
                    val n = input.read(buffer) // the CRC is verified at the end of the stream
                    if (n < 0) break
                    output.write(buffer, 0, n)
                    written += n
                    onProgress(written.toFloat() / size)
                }
                output.fd.sync()
            }
        }
        BundledSQLiteDriver().open(partial.path).use(Dictionary::indexSentences)
        check(partial.renameTo(target)) { "Cannot create ${target.name}" }
        return target
    }

    private fun trailer(): Pair<Int, Long> = context.assets.openFd(ASSET).use { fd ->
        val bytes = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        FileInputStream(fd.fileDescriptor).channel.read(bytes, fd.startOffset + fd.length - 8)
        bytes.flip()
        bytes.getInt() to (bytes.getInt().toLong() and 0xFFFFFFFFL)
    }

    private companion object {
        const val ASSET = "dictionary.bin"

        /** Change it when `Dictionary.indexSentences` changes, so that installed copies are rebuilt. */
        const val INDEX_VERSION = 2
    }
}
