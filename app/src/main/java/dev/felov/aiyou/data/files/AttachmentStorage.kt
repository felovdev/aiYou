package dev.felov.aiyou.data.files

import android.content.Context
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
import java.io.IOException
import java.util.UUID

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

                    totalBytes += bytesRead
                    imported += ChatAttachment(
                        id = id,
                        fileName = meta.name,
                        mimeType = meta.mimeType,
                        sizeBytes = bytesRead,
                        kind = kindFor(meta.mimeType),
                        localPath = target.absolutePath,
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
        val mimeType = resolver.getType(uri)
            ?.takeIf { it.isNotBlank() }
            ?: mimeTypeFromName(name)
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
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: "application/octet-stream"
    }

    private fun kindFor(mimeType: String): AttachmentKind = when {
        mimeType.startsWith("image/") -> AttachmentKind.IMAGE
        mimeType.startsWith("audio/") -> AttachmentKind.AUDIO
        mimeType.startsWith("video/") -> AttachmentKind.VIDEO
        else -> AttachmentKind.FILE
    }

    private data class SourceMetadata(
        val name: String,
        val mimeType: String,
    )

    private companion object {
        const val DIRECTORY_NAME = "attachments"
    }
}
