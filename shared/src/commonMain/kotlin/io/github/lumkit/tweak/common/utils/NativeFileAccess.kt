package io.github.lumkit.tweak.common.utils

import java.io.InputStream
import java.io.OutputStream

enum class NativeFileBackend {
    User,
    ROOT,
    SHIZUKU,
}

data class NativeFileError(
    val backend: NativeFileBackend,
    val operation: String,
    val primaryPath: String? = null,
    val secondaryPath: String? = null,
    val message: String,
)

/**
 * 压缩包中的单个条目元信息。
 *
 * 该模型由底层特权文件服务读取 ZIP central directory 后构造，
 * 用于在 shared 层统一承载压缩包 entry 的基础属性。
 *
 * @property name entry 在压缩包中的完整路径
 * @property isDirectory 当前 entry 是否为目录
 * @property size 解压后的原始大小，未知时可能为 `-1`
 * @property compressedSize 压缩后的大小，未知时可能为 `-1`
 * @property crc entry 的 CRC32 校验值，未知时可能为 `-1`
 * @property time entry 的最后修改时间戳，未知时可能为 `-1`
 * @property offset entry 对应 local file header 在 zip 文件中的字节偏移
 */
data class ZipEntry(
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val compressedSize: Long,
    val crc: Long,
    val time: Long,
    val offset: Long,
)

/**
 * 目录子项元信息。
 *
 * @property path 子项绝对路径
 * @property name 子项名称（不含父路径）
 * @property isDirectory 是否为目录
 */
data class FileEntry(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
)

sealed interface NativeFileResult<out T> {
    data class Success<T>(val value: T) : NativeFileResult<T>

    data class Failure(val error: NativeFileError) : NativeFileResult<Nothing>
}

interface NativeFileService {
    val backend: NativeFileBackend

    suspend fun exists(path: String): NativeFileResult<Boolean>

    suspend fun list(path: String): NativeFileResult<List<String>>

    suspend fun listEntries(path: String): NativeFileResult<List<FileEntry>>

    suspend fun zipEntries(path: String): NativeFileResult<List<ZipEntry>>

    suspend fun readBytes(path: String): NativeFileResult<ByteArray>

    suspend fun readText(path: String): NativeFileResult<String>

    suspend fun writeBytes(path: String, bytes: ByteArray): NativeFileResult<Unit>

    suspend fun writeText(path: String, text: String): NativeFileResult<Unit>

    /**
     * 打开只读流。调用方负责关闭。
     * 特权后端通过文件描述符读取，不会把整个文件读进内存。
     */
    suspend fun openRead(path: String): NativeFileResult<InputStream>

    /**
     * 打开只写流。调用方负责关闭。
     * [truncate] 为 true 时覆盖，为 false 时追加。
     */
    suspend fun openWrite(
        path: String,
        create: Boolean = true,
        truncate: Boolean = true,
    ): NativeFileResult<OutputStream>

    suspend fun delete(path: String, recursive: Boolean = false): NativeFileResult<Unit>

    suspend fun mkdirs(path: String): NativeFileResult<Unit>

    suspend fun copy(
        sourcePath: String,
        targetPath: String,
        overwrite: Boolean = false,
    ): NativeFileResult<Unit>

    suspend fun move(
        sourcePath: String,
        targetPath: String,
        overwrite: Boolean = false,
    ): NativeFileResult<Unit>

    suspend fun chmod(path: String, mode: String): NativeFileResult<Unit>

    /**
     * 获取文件或目录占用大小（字节）。
     *
     * - 普通文件：返回文件大小
     * - 目录：递归累加所有子项大小（不跟随符号链接）
     */
    suspend fun length(path: String): NativeFileResult<Long>

    suspend fun readCpuCycles(coreIndex: Int): NativeFileResult<Long>

    /**
     * 从 content:// URI 解压 ZIP 文件到指定目录。
     *
     * @param uriString content:// 或 file:// URI 字符串
     * @param targetDir 目标目录绝对路径，不存在时会自动创建
     * @return 成功时返回 [Unit]
     */
    suspend fun unzipFromUri(uriString: String, targetDir: String): NativeFileResult<Unit>

    /**
     * 从绝对路径解压 ZIP 到目标目录。
     */
    suspend fun unzipFromPath(sourcePath: String, targetDir: String): NativeFileResult<Unit>

    /**
     * 在特权进程内异步执行 shell 命令（不等待结束）。
     */
    suspend fun execDetached(command: String): NativeFileResult<Unit>

    /** 在特权进程内嵌入启动 TweakServer。 */
    suspend fun startTweakServerEmbedded(packageName: String): NativeFileResult<Unit>

    suspend fun stopTweakServerEmbedded(): NativeFileResult<Unit>
}

interface NativeFileServiceProvider {
    fun getOrNull(backend: NativeFileBackend): NativeFileService?
}

expect object PlatformNativeFileServices : NativeFileServiceProvider

class NativeFileRepository(
    private val provider: NativeFileServiceProvider = PlatformNativeFileServices,
) {
    fun getOrNull(backend: NativeFileBackend): NativeFileService? {
        return provider.getOrNull(backend)
    }

    fun require(backend: NativeFileBackend): NativeFileService {
        return getOrNull(backend)
            ?: error("Native file backend $backend is not available on this platform")
    }
}

object NativeFiles {
    val repository: NativeFileRepository = NativeFileRepository()
}

fun <T> NativeFileResult<T>.getOrNull(): T? {
    return (this as? NativeFileResult.Success<T>)?.value
}
