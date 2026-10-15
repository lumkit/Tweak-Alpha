package io.github.lumkit.tweak.model

import android.app.WallpaperManager
import android.net.Uri
import android.os.Process
import android.webkit.MimeTypeMap
import io.github.lumkit.tweak.application
import io.github.lumkit.tweak.common.feature.shellQuote
import io.github.lumkit.tweak.common.shell.ShellExecutor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

private const val WALLPAPER_DIR = "wallpapers"

private fun wallpaperDirectory(): File {
    return File(application.filesDir, WALLPAPER_DIR).apply { mkdirs() }
}

internal actual suspend fun copyGalleryWallpaper(uri: String, now: Long): String {
    return withContext(Dispatchers.IO) {
        val parsed = Uri.parse(uri)
        val resolver = application.contentResolver
        val extension = resolver.getType(parsed)
            ?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            ?.takeIf { it.isNotBlank() }
            ?: "jpg"
        val destination = File(wallpaperDirectory(), "$now.$extension")
        resolver.openInputStream(parsed)?.use { input ->
            FileOutputStream(destination).use { output -> input.copyTo(output) }
        } ?: error("unreadable wallpaper")
        if (destination.length() <= 0L) {
            destination.delete()
            error("empty wallpaper")
        }
        destination.absolutePath
    }
}

internal actual suspend fun copySystemWallpaper(now: Long): String {
    return withContext(Dispatchers.IO) {
        runCatching { copySystemWallpaperFromManager(now) }
            .getOrElse { copySystemWallpaperPrivileged(now) }
    }
}

private fun copySystemWallpaperFromManager(now: Long): String {
    val manager = WallpaperManager.getInstance(application)
    val descriptor = manager.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)
        ?: error("missing system wallpaper")
    return descriptor.use { parcel ->
        FileInputStream(parcel.fileDescriptor).use { input ->
            writeImage(input.readBytes(), now)
        }
    }
}

private fun copySystemWallpaperPrivileged(now: Long): String {
    val staged = File(wallpaperDirectory(), "$now.part")
    val copied = copyWithPrivilegedShell(staged)
    if (!copied) {
        staged.delete()
        error("missing system wallpaper")
    }
    return finalizeImage(staged, now)
}

private fun systemWallpaperCandidates(): List<String> {
    val userId = Process.myUid() / 100_000
    return listOf(
        "/data/system/users/$userId/wallpaper",
        "/data/system/users/$userId/wallpaper_orig",
        "/data/system/users/$userId/wallpaper_desktop",
        "/data/system/theme/wallpaper/default_wallpaper.jpg",
        "/data/system/theme/wallpaper/wallpaper.jpg",
        "/data/system/theme_magic/users/$userId/wallpaper",
        "/data/system/theme_magic/custom/wallpaper/default_wallpaper.jpg",
        "/data/system/users/$userId/wallpaper_lock",
    )
}

private fun copyWithPrivilegedShell(destination: File): Boolean {
    val uid = Process.myUid()
    val dest = shellQuote(destination.absolutePath)
    val script = buildString {
        append("src=\n")
        append("for p in")
        systemWallpaperCandidates().forEach { append(' ').append(shellQuote(it)) }
        append("; do if [ -s \"\$p\" ]; then src=\"\$p\"; break; fi; done\n")
        append("[ -n \"\$src\" ] || exit 2\n")
        append("cp -f \"\$src\" $dest\n")
        append("chmod 644 $dest\n")
        append("chown $uid:$uid $dest || chmod 666 $dest\n")
        append("restorecon $dest >/dev/null 2>&1 || true\n")
        append("exit\n")
    }
    val copied = runCatching {
        copyWithProcess(ShellExecutor.getSuperUserRuntime(redirectErrorStream = true), script, destination)
    }.getOrDefault(false)
    if (copied) return true
    destination.delete()
    return runCatching {
        copyWithProcess(ShellExecutor.getShizukuRuntime(), script, destination)
    }.getOrDefault(false)
}

private fun copyWithProcess(process: java.lang.Process, script: String, destination: File): Boolean {
    return try {
        process.outputStream.bufferedWriter().use { writer ->
            writer.write(script)
            writer.flush()
        }
        process.inputStream.bufferedReader().use { it.readText() }
        process.waitFor()
        looksLikeImage(destination)
    } catch (_: Exception) {
        false
    } finally {
        process.destroy()
    }
}

private fun writeImage(bytes: ByteArray, now: Long): String {
    if (bytes.isEmpty() || imageExtension(bytes, bytes.size.coerceAtMost(16)) == "bin") {
        error("empty system wallpaper")
    }
    val extension = imageExtension(bytes, bytes.size.coerceAtMost(16))
    val destination = File(wallpaperDirectory(), "$now.$extension")
    FileOutputStream(destination).use { it.write(bytes) }
    if (destination.length() <= 0L) {
        destination.delete()
        error("empty system wallpaper")
    }
    return destination.absolutePath
}

private fun finalizeImage(staged: File, now: Long): String {
    val header = ByteArray(16)
    val read = staged.inputStream().use { it.read(header) }
    val extension = imageExtension(header, read)
    val destination = File(wallpaperDirectory(), "$now.$extension")
    if (!staged.renameTo(destination)) {
        staged.copyTo(destination, overwrite = true)
        staged.delete()
    }
    return destination.absolutePath
}

private fun looksLikeImage(file: File): Boolean {
    if (!file.isFile || file.length() <= 0L) return false
    val header = ByteArray(16)
    val read = file.inputStream().use { it.read(header) }
    return imageExtension(header, read) != "bin"
}

internal actual fun deletePrivateWallpaper(path: String) {
    val directory = wallpaperDirectory().canonicalFile
    val file = File(path).canonicalFile
    if (file.isFile && file.path.startsWith(directory.path + File.separator)) {
        file.delete()
    }
}

private fun imageExtension(header: ByteArray, read: Int): String {
    if (read >= 4 &&
        header[0] == 0x89.toByte() &&
        header[1] == 0x50.toByte() &&
        header[2] == 0x4E.toByte() &&
        header[3] == 0x47.toByte()
    ) {
        return "png"
    }
    if (read >= 3 && header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte()) {
        return "jpg"
    }
    if (read >= 12 &&
        header[0] == 'R'.code.toByte() &&
        header[1] == 'I'.code.toByte() &&
        header[2] == 'F'.code.toByte() &&
        header[3] == 'F'.code.toByte()
    ) {
        return "webp"
    }
    if (read >= 6 &&
        header[0] == 'G'.code.toByte() &&
        header[1] == 'I'.code.toByte() &&
        header[2] == 'F'.code.toByte()
    ) {
        return "gif"
    }
    return "bin"
}
