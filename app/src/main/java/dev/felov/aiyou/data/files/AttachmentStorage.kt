package dev.felov.aiyou.data.files

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import dev.felov.aiyou.domain.model.AiErrorType
import dev.felov.aiyou.domain.model.AiYouException
import dev.felov.aiyou.domain.model.AttachmentKind
import dev.felov.aiyou.domain.model.AttachmentLimits
import dev.felov.aiyou.domain.model.ChatAttachment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

interface AttachmentStorage {
    suspend fun importAttachments(uris: List<String>): List<ChatAttachment>

    suspend fun readBytes(attachment: ChatAttachment): ByteArray

    suspend fun deleteFiles(attachments: List<ChatAttachment>)

    suspend fun deletePaths(paths: List<String>)

    suspend fun cleanupOrphans(usedPaths: Set<String>)
}

/**
 * Хранит вложения в приватной папке filesDir/attachments и читает выбранные
 * пользователем документы через ContentResolver. В Room попадают только метаданные.
 */
class AndroidAttachmentStorage(context: Context) : AttachmentStorage {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val directory = File(appContext.filesDir, DIRECTORY_NAME)

    override suspend fun importAttachments(uris: List<String>): List<ChatAttachment> =
        withContext(Dispatchers.IO) {
            if (uris.isEmpty()) return@withContext emptyList()
            if (uris.size > AttachmentLimits.MAX_FILES_PER_MESSAGE) {
                throw AiYouException(
                    type = AiErrorType.ATTACHMENT_TOO_MANY,
                    detail = AttachmentLimits.MAX_FILES_PER_MESSAGE.toString(),
                )
            }

            directory.mkdirs()
            val imported = mutableListOf<ChatAttachment>()
            var totalBytes = 0L
            var currentFile: File? = null
            var currentName = ""

            try {
                for (uriString in uris) {
                    val uri = Uri.parse(uriString)
                    val meta = resolveMetadata(uri)
                    currentName = meta.name

                    val id = UUID.randomUUID().toString()
                    val extension = extensionFor(meta.name, meta.mimeType)
                    val target = File(
                        directory,
                        if (extension.isEmpty()) id else "$id.$extension",
                    )
                    currentFile = target

                    var bytesRead = 0L
                    val input = resolver.openInputStream(uri)
                        ?: throw AiYouException(
                            type = AiErrorType.ATTACHMENT_READ_FAILED,
                            detail = meta.name,
                        )
                    input.use { source ->
                        target.outputStream().use { sink ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            while (true) {
                                val count = source.read(buffer)
                                if (count < 0) break
                                bytesRead += count
                                if (bytesRead > AttachmentLimits.MAX_FILE_BYTES) {
                                    throw AiYouException(
                                        type = AiErrorType.ATTACHMENT_TOO_LARGE,
                                        detail = meta.name,
                                    )
                                }
                                if (totalBytes + bytesRead > AttachmentLimits.MAX_TOTAL_BYTES) {
                                    throw AiYouException(
                                        type = AiErrorType.ATTACHMENT_TOTAL_TOO_LARGE,
                                    )
                                }
                                sink.write(buffer, 0, count)
                            }
                        }
                    }

                    if (bytesRead <= 0L) {
                        target.delete()
                        throw AiYouException(
                            type = AiErrorType.ATTACHMENT_READ_FAILED,
                            detail = meta.name,
                        )
                    }

                    val kind = kindFor(meta.mimeType)
                    var finalFile = target
                    var finalMimeType = meta.mimeType
                    var finalSize = bytesRead
                    if (kind == AttachmentKind.IMAGE &&
                        meta.mimeType.lowercase() !in NON_COMPRESSIBLE_IMAGE_MIMES
                    ) {
                        val compressed = runCatching { compressImageIfNeeded(target, id) }.getOrNull()
                        if (compressed != null) {
                            target.delete()
                            finalFile = compressed
                            finalMimeType = "image/jpeg"
                            finalSize = compressed.length()
                            currentFile = compressed
                        }
                    }
                    totalBytes += finalSize
                    imported += ChatAttachment(
                        id = id,
                        fileName = meta.name,
                        mimeType = finalMimeType,
                        sizeBytes = finalSize,
                        kind = kind,
                        localPath = finalFile.absolutePath,
                    )
                    currentFile = null
                }
                imported
            } catch (error: Throwable) {
                runCatching { currentFile?.delete() }
                imported.forEach { attachment ->
                    runCatching { File(attachment.localPath).delete() }
                }
                throw when (error) {
                    is AiYouException, is CancellationException -> error
                    else -> AiYouException(
                        type = AiErrorType.ATTACHMENT_READ_FAILED,
                        detail = currentName.takeIf { it.isNotBlank() },
                        cause = error,
                    )
                }
            }
        }

    override suspend fun readBytes(attachment: ChatAttachment): ByteArray =
        withContext(Dispatchers.IO) {
            val file = File(attachment.localPath)
            if (!file.isFile) {
                throw AiYouException(
                    type = AiErrorType.ATTACHMENT_READ_FAILED,
                    detail = attachment.fileName,
                )
            }
            try {
                file.readBytes()
            } catch (error: IOException) {
                throw AiYouException(
                    type = AiErrorType.ATTACHMENT_READ_FAILED,
                    detail = attachment.fileName,
                    cause = error,
                )
            }
        }

    override suspend fun deleteFiles(attachments: List<ChatAttachment>) {
        deletePaths(attachments.map { it.localPath })
    }

    override suspend fun deletePaths(paths: List<String>) {
        withContext(Dispatchers.IO) {
            paths.forEach { path ->
                runCatching { File(path).delete() }
            }
        }
    }

    override suspend fun cleanupOrphans(usedPaths: Set<String>) {
        withContext(Dispatchers.IO) {
            directory.listFiles()?.forEach { file ->
                if (file.isFile && file.absolutePath !in usedPaths) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    private fun resolveMetadata(uri: Uri): SourceMetadata {
        var displayName: String? = null
        runCatching {
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (column >= 0) displayName = cursor.getString(column)
                }
            }
        }
        val rawName = displayName
            ?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "file"
        val name = sanitizeName(rawName)
        val resolvedMime = resolver.getType(uri)
            ?.lowercase()
            ?.takeIf { it.isNotBlank() && it !in GENERIC_MIME_TYPES && !it.contains('*') }
        val mimeType = resolvedMime ?: mimeTypeFromName(name)
        return SourceMetadata(name = name, mimeType = mimeType)
    }

    private fun sanitizeName(raw: String): String {
        val cleaned = raw
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[\\u0000-\\u001F\\u007F]"), "_")
            .trim()
            .take(180)
        return cleaned.ifBlank { "file" }
    }

    private fun extensionFor(name: String, mimeType: String): String {
        val fromName = name.substringAfterLast('.', "")
            .lowercase()
            .filter { it in 'a'..'z' || it in '0'..'9' }
            .take(8)
        if (fromName.isNotEmpty()) return fromName
        return MimeTypeMap.getSingleton()
            .getExtensionFromMimeType(mimeType)
            ?.lowercase()
            ?.filter { it in 'a'..'z' || it in '0'..'9' }
            ?.take(8)
            .orEmpty()
    }

    private fun mimeTypeFromName(name: String): String {
        val extension = name.substringAfterLast('.', "").lowercase()
        if (extension.isEmpty()) return "application/octet-stream"
        return MEDIA_MIME_BY_EXTENSION[extension]
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: "application/octet-stream"
    }

    private fun kindFor(mimeType: String): AttachmentKind = when {
        mimeType.lowercase().startsWith("image/") -> AttachmentKind.IMAGE
        mimeType.lowercase().startsWith("audio/") -> AttachmentKind.AUDIO
        mimeType.lowercase().startsWith("video/") -> AttachmentKind.VIDEO
        else -> AttachmentKind.FILE
    }

    /**
     * Большие изображения (например, с камеры) пережимаются в JPEG до 2048 px
     * по длинной стороне. Это уменьшает base64-тело запроса и снижает риск
     * ошибок 413/503 у провайдеров. Маленькие картинки и GIF/SVG не трогаем.
     */
    private fun compressImageIfNeeded(source: File, id: String): File? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        if (bounds.outWidth <= MAX_IMAGE_DIMENSION &&
            bounds.outHeight <= MAX_IMAGE_DIMENSION &&
            source.length() <= IMAGE_COMPRESS_THRESHOLD_BYTES
        ) {
            return null
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bitmap = BitmapFactory.decodeFile(source.absolutePath, options) ?: return null
        bitmap = applyExifOrientation(bitmap, source)
        bitmap = scaleDown(bitmap, MAX_IMAGE_DIMENSION)

        val output = File(source.parentFile, "$id.jpg")
        val saved = runCatching {
            FileOutputStream(output).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
            }
        }.getOrDefault(false)
        bitmap.recycle()
        if (!saved || !output.isFile || output.length() <= 0L || output.length() >= source.length()) {
            output.delete()
            return null
        }
        return output
    }

    private fun sampleSize(width: Int, height: Int): Int {
        var sample = 1
        while (max(width, height) / (sample * 2) >= MAX_IMAGE_DIMENSION) {
            sample *= 2
        }
        return sample
    }

    private fun applyExifOrientation(bitmap: Bitmap, source: File): Bitmap {
        val orientation = runCatching {
            ExifInterface(source.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }

        val transformed = runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrNull() ?: return bitmap
        if (transformed !== bitmap) bitmap.recycle()
        return transformed
    }

    private fun scaleDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap
        val scale = maxDimension.toFloat() / longest.toFloat()
        val targetWidth = max(1, (bitmap.width * scale).roundToInt())
        val targetHeight = max(1, (bitmap.height * scale).roundToInt())
        val scaled = runCatching {
            Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        }.getOrNull() ?: return bitmap
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    private data class SourceMetadata(
        val name: String,
        val mimeType: String,
    )

    private companion object {
        const val DIRECTORY_NAME = "attachments"
        const val MAX_IMAGE_DIMENSION = 2048
        const val JPEG_QUALITY = 85
        const val IMAGE_COMPRESS_THRESHOLD_BYTES = 1_500_000L
        val NON_COMPRESSIBLE_IMAGE_MIMES = setOf("image/gif", "image/svg+xml")
        val GENERIC_MIME_TYPES = setOf(
            "application/octet-stream",
            "binary/octet-stream",
            "application/unknown",
            "*/*",
        )
        val MEDIA_MIME_BY_EXTENSION = mapOf(
            "jpg" to "image/jpeg",
            "jpeg" to "image/jpeg",
            "png" to "image/png",
            "gif" to "image/gif",
            "webp" to "image/webp",
            "bmp" to "image/bmp",
            "heic" to "image/heic",
            "heif" to "image/heif",
            "svg" to "image/svg+xml",
            "mp3" to "audio/mpeg",
            "wav" to "audio/wav",
            "m4a" to "audio/mp4",
            "aac" to "audio/aac",
            "ogg" to "audio/ogg",
            "oga" to "audio/ogg",
            "opus" to "audio/ogg",
            "flac" to "audio/flac",
            "mp4" to "video/mp4",
            "m4v" to "video/mp4",
            "mov" to "video/quicktime",
            "webm" to "video/webm",
            "mkv" to "video/x-matroska",
            "3gp" to "video/3gpp",
            "pdf" to "application/pdf",
        )
    }
}
