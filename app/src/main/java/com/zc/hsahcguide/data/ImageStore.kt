package com.zc.hsahcguide.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

class ImageStore(
    private val context: android.content.Context,
    private val db: DemoDb
) {
    private val resolver: ContentResolver get() = context.contentResolver
    private val imageDir: File get() = File(context.filesDir, "images").apply { mkdirs() }

    fun fileFor(id: String): File? {
        listOf("webp", "jpg").forEach { ext ->
            val f = File(imageDir, "$id.$ext")
            if (f.exists()) return f
        }
        return null
    }

    fun clearFiles() {
        imageDir.listFiles()?.forEach { it.delete() }
    }

    fun decode(id: String, maxPx: Int = 1200): Bitmap? {
        val file = fileFor(id) ?: return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            var longest = maxOf(bounds.outWidth, bounds.outHeight)
            while (longest / sample > maxPx * 2) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    suspend fun import(uri: Uri): GuideImage? = withContext(Dispatchers.IO) {
        runCatching { importInternal(uri) }.getOrNull()
    }

    /** 把 APK assets 里的内置图鉴图标复制到本机图片库，按 SHA-256 去重。 */
    fun importAsset(assetPath: String): GuideImage? = runCatching {
        val bytes = context.assets.open(assetPath).use { it.readBytes() }
        if (bytes.isEmpty()) return@runCatching null
        val id = sha256(bytes)
        val ext = assetPath.substringAfterLast('.', "webp").lowercase()
        val file = File(imageDir, "$id.$ext")
        if (!file.exists()) file.writeBytes(bytes)
        GuideImage(
            id = id,
            mime = if (ext == "webp") "image/webp" else "image/jpeg",
            width = 0,
            height = 0,
            bytes = bytes.size.toLong(),
            createdAt = System.currentTimeMillis()
        )
    }.getOrNull()

    private fun importInternal(uri: Uri): GuideImage? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        if (bounds.outWidth.toLong() * bounds.outHeight > 80_000_000L) return null

        var sample = 1
        var longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / sample > 2048) sample *= 2

        val orientation = runCatching {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return null

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        }
        if (!matrix.isIdentity) {
            bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }

        longest = maxOf(bitmap.width, bitmap.height)
        if (longest > 1600) {
            val scale = 1600f / longest
            bitmap = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        }

        var format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        var ext = "webp"
        var bytes = compress(bitmap, format, 82)
        if (bytes == null) {
            format = Bitmap.CompressFormat.JPEG
            ext = "jpg"
            bytes = compress(bitmap, format, 85)
        }
        if (bytes == null) return null

        val id = sha256(bytes)
        val file = File(imageDir, "$id.$ext")
        if (!file.exists()) file.writeBytes(bytes)
        val image = GuideImage(
            id = id,
            mime = if (ext == "webp") "image/webp" else "image/jpeg",
            width = bitmap.width,
            height = bitmap.height,
            bytes = bytes.size.toLong(),
            createdAt = System.currentTimeMillis()
        )
        db.insertImage(image)
        return image
    }

    private fun compress(bitmap: Bitmap, format: Bitmap.CompressFormat, quality: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        return if (bitmap.compress(format, quality, out)) out.toByteArray() else null
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}