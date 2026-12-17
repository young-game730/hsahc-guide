package com.zc.hsahcguide.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class VideoStore(private val context: Context) {
    private val videoDir: File get() = File(context.filesDir, "videos").apply { mkdirs() }

    fun fileFor(fileName: String): File? {
        if (fileName.isBlank()) return null
        val f = File(videoDir, File(fileName).name)
        return if (f.exists()) f else null
    }

    fun clearFiles() {
        videoDir.listFiles()?.forEach { it.delete() }
    }

    fun delete(fileName: String) {
        fileFor(fileName)?.delete()
    }

    fun import(uri: Uri, guideId: String): GuideVideo? = runCatching {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "video/mp4"
        if (!mime.startsWith("video/")) return@runCatching null
        val display = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: "手机视频"
        val ext = when {
            mime.contains("mp4") -> "mp4"
            mime.contains("webm") -> "webm"
            mime.contains("3gpp") -> "3gp"
            mime.contains("quicktime") || mime.contains("mov") -> "mov"
            else -> "mp4"
        }
        val id = "v_${System.currentTimeMillis()}_${(1000..9999).random()}"
        val file = File(videoDir, "$id.$ext")
        var bytes = 0L
        resolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { out ->
                val buf = ByteArray(128 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    bytes += n
                    if (bytes > 512L * 1024 * 1024) throw IllegalArgumentException("视频超过 512MB")
                    out.write(buf, 0, n)
                }
            }
        } ?: return@runCatching null
        if (bytes <= 0) return@runCatching null
        GuideVideo(
            id = id,
            guideId = guideId,
            file = file.name,
            mime = mime,
            title = display.substringBeforeLast('.').take(60).ifBlank { "手机视频" },
            bytes = bytes,
            createdAt = System.currentTimeMillis()
        )
    }.getOrNull()

    suspend fun importAsync(uri: Uri, guideId: String): GuideVideo? =
        withContext(Dispatchers.IO) { import(uri, guideId) }
}