package com.example.stonechat_ai.data.remote

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.stonechat_ai.domain.model.Attachment
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class EncodedAttachment(val mimeType: String, val base64: String)

class AttachmentEncoder @Inject constructor() {
    suspend fun encode(attachment: Attachment): EncodedAttachment = withContext(Dispatchers.IO) {
        val file = File(Uri.parse(attachment.uri).path ?: attachment.uri)
        require(file.exists()) { "Attachment ${attachment.fileName} is no longer available" }
        if (attachment.mimeType.startsWith("image/")) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val largestDimension = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (largestDimension / sample > MAX_IMAGE_DIMENSION) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = requireNotNull(BitmapFactory.decodeFile(file.absolutePath, options)) {
                "Could not decode ${attachment.fileName}"
            }
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output)
            if (bitmap.width > MAX_IMAGE_DIMENSION || bitmap.height > MAX_IMAGE_DIMENSION) {
                val scale = MAX_IMAGE_DIMENSION.toFloat() / max(bitmap.width, bitmap.height)
                val scaled = Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
                output.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, output)
                if (scaled != bitmap) scaled.recycle()
            }
            bitmap.recycle()
            EncodedAttachment("image/jpeg", Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP))
        } else {
            require(file.length() <= MAX_INLINE_BYTES) { "${attachment.fileName} exceeds the 20 MB inline attachment limit" }
            EncodedAttachment(
                attachment.mimeType,
                Base64.encodeToString(file.readBytes(), Base64.NO_WRAP),
            )
        }
    }

    private companion object {
        const val MAX_IMAGE_DIMENSION = 2048
        const val MAX_INLINE_BYTES = 20 * 1024 * 1024
    }
}
