package ai.nexus.mobile

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/**
 * Imports a user-selected GGUF into private app storage.
 * Streaming copy avoids loading multi-gigabyte model files into memory.
 */
object ModelStorage {
    suspend fun importModel(
        context: Context,
        uri: Uri,
        onProgress: (copiedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): File = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val displayName = resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: "local-model.gguf"

        if (!displayName.lowercase().endsWith(".gguf")) {
            throw IllegalArgumentException("Выбранный файл не имеет расширение .gguf")
        }

        val expectedSize = resolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else -1L
        } ?: -1L

        val modelDir = File(context.filesDir, "models").apply { mkdirs() }
        val available = StatFs(modelDir.absolutePath).availableBytes
        if (expectedSize > 0 && available < expectedSize + 32L * 1024L * 1024L) {
            throw IllegalStateException("Недостаточно свободного места для копирования модели")
        }

        val safeBase = displayName.substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(48)
            .ifBlank { "model" }
        val target = File(modelDir, "$safeBase-\${UUID.randomUUID()}.gguf")
        val temporary = File(modelDir, "\${target.name}.partial")

        try {
            val input = resolver.openInputStream(uri)
                ?: throw IllegalStateException("Не удалось открыть выбранный файл")
            input.use { source ->
                val output = FileOutputStream(temporary)
                output.use { sink ->
                    val header = ByteArray(4)
                    var headerRead = 0
                    while (headerRead < header.size) {
                        val count = source.read(header, headerRead, header.size - headerRead)
                        if (count < 0) break
                        if (count == 0) continue
                        headerRead += count
                    }
                    if (headerRead != 4 || !hasGgufMagic(header)) {
                        throw IllegalArgumentException("Файл не прошёл проверку заголовка GGUF")
                    }
                    if (!hasSpaceForChunk(StatFs(modelDir.absolutePath).availableBytes, headerRead)) {
                        throw IllegalStateException("Недостаточно свободного места для заголовка модели")
                    }
                    sink.write(header)
                    var copiedBytes = header.size.toLong()
                    var lastReportedBytes = 0L
                    val buffer = ByteArray(1024 * 1024)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        // Check the bytes actually read, not before reading: EOF must not
                        // fail just because free space is below an arbitrary reserve.
                        if (!hasSpaceForChunk(StatFs(modelDir.absolutePath).availableBytes, count)) {
                            throw IllegalStateException("Недостаточно места: импорт остановлен до заполнения памяти")
                        }
                        sink.write(buffer, 0, count)
                        copiedBytes += count
                        if (copiedBytes - lastReportedBytes >= 16L * 1024L * 1024L) {
                            withContext(Dispatchers.Main) { onProgress(copiedBytes, expectedSize) }
                            lastReportedBytes = copiedBytes
                        }
                    }
                    if (!matchesExpectedSize(expectedSize, copiedBytes)) {
                        throw IOException(
                            "Размер GGUF не совпал: ожидалось $expectedSize байт, скопировано $copiedBytes"
                        )
                    }
                    withContext(Dispatchers.Main) { onProgress(copiedBytes, expectedSize) }
                    sink.fd.sync()
                }
            }
            if (!temporary.renameTo(target)) {
                throw IllegalStateException("Не удалось завершить импорт модели")
            }
            target
        } catch (error: Throwable) {
            temporary.delete()
            target.delete()
            throw error
        }
    }

    internal fun hasGgufMagic(header: ByteArray): Boolean =
        header.size >= 4 &&
            header[0] == 'G'.code.toByte() &&
            header[1] == 'G'.code.toByte() &&
            header[2] == 'U'.code.toByte() &&
            header[3] == 'F'.code.toByte()

    internal fun hasSpaceForChunk(availableBytes: Long, chunkBytes: Int): Boolean =
        chunkBytes >= 0 && availableBytes >= chunkBytes.toLong()

    internal fun matchesExpectedSize(expectedSize: Long, actualSize: Long): Boolean =
        expectedSize <= 0L || expectedSize == actualSize

    /**
     * Remove stale model copies only after a replacement has loaded successfully.
     * This keeps one active GGUF and avoids silently deleting the previous model
     * when an import or native load fails.
     */
    fun removeOtherModels(context: Context, keep: File) {
        val modelDir = File(context.filesDir, "models")
        val keepPath = keep.canonicalFile
        modelDir.listFiles()
            ?.filter { it.isFile && it.extension.equals("gguf", ignoreCase = true) && it.canonicalFile != keepPath }
            ?.forEach { stale -> runCatching { stale.delete() } }
    }

    fun listModels(context: Context): List<File> =
        File(context.filesDir, "models").listFiles()
            ?.filter { it.isFile && it.canRead() && it.extension.equals("gguf", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
}