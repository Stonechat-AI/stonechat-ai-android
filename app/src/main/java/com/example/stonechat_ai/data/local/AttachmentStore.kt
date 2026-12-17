package com.example.stonechat_ai.data.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.net.toFile
import com.example.stonechat_ai.domain.model.Attachment
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class AttachmentStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val directory by lazy { File(context.filesDir, "attachments").apply { mkdirs() } }

    suspend fun import(uri: Uri): Attachment = withContext(Dispatchers.IO) {
        val mimeType = context.contentResolver.getType(uri)
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(uri.lastPathSegment?.substringAfterLast('.', ""))
            ?: "application/octet-stream"
        require(mimeType.startsWith("image/") || mimeType.startsWith("video/")) {
            "Only image and video attachments are supported"
        }
        val name = displayName(uri) ?: "attachment"
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
            ?: name.substringAfterLast('.', "bin")
        val destination = File(directory, "${UUID.randomUUID()}.$extension")
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Could not open attachment" }
            destination.outputStream().use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_ATTACHMENT_BYTES) { "Attachments must be smaller than 50 MB" }
                    output.write(buffer, 0, count)
                }
            }
        }
        Attachment(Uri.fromFile(destination).toString(), mimeType, name)
    }

    private fun displayName(uri: Uri): String? = context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null,
    )?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }

    private companion object {
        const val MAX_ATTACHMENT_BYTES = 50 * 1024 * 1024
    }
}
