package com.attendiq.core.data.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.MessageDigest
import kotlin.math.max

/**
 * Pure, testable helpers for safe upload validation, SHA-256 deduplication,
 * Firebase Storage path formatting, and readable image compression.
 */
object NoteFileUtils {
    val ALLOWED_MIME_TYPES = setOf(
        "application/pdf",
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "text/plain"
    )

    private val ALLOWED_EXTENSIONS = setOf(
        "pdf", "jpg", "jpeg", "png", "webp", "doc", "docx", "ppt", "pptx", "txt"
    )

    fun isSupportedFile(fileName: String, mimeType: String?): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val mimeOk = !mimeType.isNullOrBlank() && mimeType.lowercase() in ALLOWED_MIME_TYPES
        return mimeOk || ext in ALLOWED_EXTENSIONS
    }

    fun isWithinSizeLimit(
        sizeBytes: Long,
        maxBytes: Long = FirebaseConfigGuard.DEFAULT_MAX_FILE_BYTES
    ): Boolean = sizeBytes in 1L..maxBytes

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .replace(Regex("_+"), "_")
            .take(96)
        return cleaned.ifBlank { "note_${System.currentTimeMillis()}.pdf" }
    }

    fun buildStoragePath(
        visibility: NoteVisibility,
        userId: String,
        noteId: String,
        rawFileName: String
    ): String {
        val safeName = sanitizeFileName(rawFileName)
        val root = if (visibility == NoteVisibility.COMMUNITY) "community_notes" else "private_notes"
        return "$root/$userId/$noteId/$safeName"
    }

    fun sha256Hex(bytes: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(stream: InputStream): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        var read: Int
        while (stream.read(buffer).also { read = it } != -1) {
            md.update(buffer, 0, read)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun computeUriSha256(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { sha256Hex(it) }
    }.getOrNull()

    fun queryDisplayNameAndSize(context: Context, uri: Uri): Pair<String, Long> {
        var name = "document.pdf"
        var size = -1L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nIdx >= 0) cursor.getString(nIdx)?.let { name = it }
                        if (sIdx >= 0 && !cursor.isNull(sIdx)) size = cursor.getLong(sIdx)
                    }
                }
        }
        return name to size
    }

    fun resolveMimeType(context: Context, uri: Uri, fileName: String): String {
        val queried = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        if (!queried.isNullOrBlank() && queried != "application/octet-stream") return queried
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "ppt" -> "application/vnd.ms-powerpoint"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "txt" -> "text/plain"
            else -> "application/octet-stream"
        }
    }

    /**
     * Compresses handwritten note images cleanly (max 1920px longest edge, JPEG quality 82)
     * so notes remain crisp & legible while cutting Firebase Storage & bandwidth costs sharply.
     */
    fun compressImageIfApplicable(
        context: Context,
        uri: Uri,
        mimeType: String,
        maxDimension: Int = 1920,
        jpegQuality: Int = 82
    ): ByteArray? {
        if (!mimeType.startsWith("image/")) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val longest = max(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (longest / sample > maxDimension * 2) sample *= 2

            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null

            val scaled = if (max(decoded.width, decoded.height) > maxDimension) {
                val ratio = maxDimension.toFloat() / max(decoded.width, decoded.height).toFloat()
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).toInt().coerceAtLeast(1),
                    (decoded.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }

            ByteArrayOutputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
                if (scaled !== decoded) scaled.recycle()
                decoded.recycle()
                out.toByteArray()
            }
        }.getOrNull()
    }

    fun formatSize(bytes: Long): String = when {
        bytes <= 0L -> "0 B"
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format("%.1f KB", bytes / 1024.0)
        else -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
    }

    fun extensionBadge(fileName: String, mimeType: String): String = when {
        mimeType == "application/pdf" || fileName.endsWith(".pdf", true) -> "PDF"
        mimeType.startsWith("image/") -> "IMG"
        mimeType.contains("word") || fileName.endsWith(".doc", true) || fileName.endsWith(".docx", true) -> "DOC"
        mimeType.contains("presentation") || mimeType.contains("powerpoint") || fileName.endsWith(".ppt", true) || fileName.endsWith(".pptx", true) -> "PPT"
        mimeType == "text/plain" || fileName.endsWith(".txt", true) -> "TXT"
        else -> "FILE"
    }
}
