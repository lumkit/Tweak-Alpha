package io.github.lumkit.tweak.server.fps

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.ComponentName
import android.os.Build
import android.os.IBinder
import io.github.lumkit.tweak.common.utils.fps.SurfaceFlingerLatencyParser
import android.os.ParcelFileDescriptor
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.IOException

/**
 * Hidden API + dumpAsync 采样 SurfaceFlinger latency。
 *
 * FPS 由 [SurfaceFlingerLatencyParser] 按帧时间戳的 1s 窗口计算：
 * 不受 dumpsys 耗时与轮询抖动影响，静止画面会自然衰减到 0。
 * latency 来源 1 = 第二列 desired present，来源 2 = 第三列 actual present；
 * 配置列整列为空时解析器自动换另一列。
 *
 * [shellExec] 仅用于 dumpAsync 失败时的 dumpsys 回退。
 */
@SuppressLint("PrivateApi")
class SurfaceFlingerFrameSampler(
    private val shellExec: ((String) -> String)? = null,
) {
    companion object {
        private const val SHELL_MARKER = "__SHELL_EOF_4f8c2a__"

        /** 图层列表缓存时长，避免解析失败时反复 dump --list。 */
        private const val LAYER_CACHE_NANOS = 500_000_000L

        private val focusInfoMethod by lazy {
            val atmInterface = Class.forName("android.app.IActivityTaskManager")
            runCatching { atmInterface.getMethod("getFocusedRootTaskInfo") }
                .getOrElse { atmInterface.getMethod("getFocusedStackInfo") }
        }
        private val atmService by lazy {
            Class.forName("android.app.ActivityTaskManager")
                .getMethod("getService")
                .invoke(null)
        }
        private val topActivityField by lazy {
            focusInfoMethod.returnType.getField("topActivity")
        }
        private val getTasksMethod by lazy {
            Class.forName("android.app.IActivityManager")
                .getMethod("getTasks", Int::class.javaPrimitiveType)
        }
        private val amService by lazy {
            runCatching {
                Class.forName("android.app.ActivityManager")
                    .getMethod("getService")
                    .invoke(null)
            }.getOrElse {
                Class.forName("android.app.ActivityManagerNative")
                    .getMethod("getDefault")
                    .invoke(null)
            }
        }
        private val getServiceMethod by lazy {
            Class.forName("android.os.ServiceManager")
                .getMethod("getService", String::class.java)
        }
        private val binderCache = HashMap<String, IBinder>()

        private val reSfModern = Regex("""RequestedLayerState\{(.+?)\s+parentId=""")
        private val noiseTokens = listOf(
            "Background for",
            "Bounds for",
            "ActivityRecord",
            "AtchDlg",
        )
        private val reHashSuffix = Regex("#(\\d+)")
        private val reAtSuffix = Regex("@(\\d+)")
        private val focusWindowPrefix = "mCurrentFocus=Window{"

        @Synchronized
        private fun getService(name: String): IBinder {
            return binderCache.getOrPut(name) {
                getServiceMethod.invoke(null, name) as? IBinder
                    ?: error("Could not get $name service")
            }
        }
    }

    private var shellProcess: Process? = null
    private var shellWriter: BufferedWriter? = null
    private var shellReader: BufferedReader? = null

    private var lastFocus = ""
    private var lastLayer = ""
    private var cachedLayers: List<String> = emptyList()
    private var cachedLayersAtNanos = 0L
    private var binderDumpUsable = true

    private val latencyParser = SurfaceFlingerLatencyParser()
    private val ioBuffer = ByteArray(64 * 1024)

    @Synchronized
    fun currentFps(latencySource: Int = 2): Float {
        val source = if (latencySource == 1) 1 else 2
        val focus = resolveFocus()
        if (focus.isEmpty()) {
            lastFocus = ""
            lastLayer = ""
            cachedLayers = emptyList()
            cachedLayersAtNanos = 0L
            return 0f
        }
        if (focus != lastFocus) {
            lastFocus = focus
            lastLayer = ""
            cachedLayers = emptyList()
            cachedLayersAtNanos = 0L
        }

        // 先复用上次命中的图层。0 帧可能只是静止，也可能是图层已换
        // （同一 Activity 内新建 SurfaceView），列表过期后再重扫候选。
        var cachedZeroRate = false
        if (lastLayer.isNotEmpty()) {
            val fps = scanLatencyFps(lastLayer, source)
            when {
                fps == null -> lastLayer = ""
                fps > 0f -> return fps
                else -> cachedZeroRate = true
            }
        }

        val now = System.nanoTime()
        val layersFresh = cachedLayers.isNotEmpty() && now - cachedLayersAtNanos < LAYER_CACHE_NANOS
        if (cachedZeroRate && layersFresh) return 0f
        val layers = if (layersFresh) {
            cachedLayers
        } else {
            currentLayer(focus).also {
                cachedLayers = it
                cachedLayersAtNanos = now
            }
        }
        // 首次选层时优先挑真正有帧的候选，避免命中同应用的旧图层后一直返回 0
        var zeroRate: Float? = null
        var zeroLayer: String? = null
        for (layer in layers) {
            val fps = scanLatencyFps(layer, source) ?: continue
            if (fps > 0f) {
                lastLayer = layer
                return fps
            }
            if (zeroRate == null) {
                zeroRate = fps
                zeroLayer = layer
            }
        }
        if (zeroLayer != null) {
            lastLayer = zeroLayer
        }
        return zeroRate ?: 0f
    }

    private fun resolveFocus(): String {
        binderFocus()?.let { return it }
        if (lastLayer.isNotEmpty()) return lastFocus
        return dumpsysFocus()
    }

    private fun dumpsysFocus(): String {
        val dump = runCatching {
            sh("""dumpsys window | grep -E "mCurrentFocus|mFocusedApp|mFocusedWindow"""")
        }.getOrDefault("")
        val line = dump.lineSequence().firstOrNull { it.contains("mCurrentFocus") } ?: dump
        if (!line.contains(focusWindowPrefix)) return ""
        return runCatching {
            line.substring(
                line.indexOf(focusWindowPrefix) + focusWindowPrefix.length,
                line.lastIndexOf('}'),
            ).trim().split(Regex("\\s+")).lastOrNull().orEmpty()
        }.getOrDefault("")
    }

    private fun binderFocus(): String? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val focusInfo = focusInfoMethod.invoke(atmService) ?: return@runCatching null
            (topActivityField.get(focusInfo) as? ComponentName)?.flattenToString()
        } else {
            val tasks = getTasksMethod.invoke(amService, 1) as? List<*>
            (tasks?.firstOrNull() as? ActivityManager.RunningTaskInfo)
                ?.topActivity
                ?.flattenToString()
        }
    }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun currentLayer(focus: String): List<String> {
        val layers = ArrayList<String>()
        // 部分设备的图层名用短类名（com.foo/.MainActivity），与 focus 全名不一致，再按包名匹配
        val packageName = focus.substringBefore('/').takeIf { it.isNotBlank() }
        fun consume(line: String) {
            if (!line.contains(focus) && (packageName == null || !line.contains(packageName))) return
            val layer = reSfModern.find(line)?.groupValues?.get(1)?.trim() ?: line.trim()
            if (layer.isEmpty()) return
            if (noiseTokens.none { layer.contains(it) }) layers += layer
        }

        val dumped = binderDumpUsable && runCatching {
            dumpSurfaceFlinger(arrayOf("--list")).use { pfd ->
                ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().use { reader ->
                    reader.forEachLine(::consume)
                }
            }
            true
        }.onFailure {
            binderDumpUsable = false
        }.getOrDefault(false)

        if (!dumped) {
            // 不再依赖 grep，按包名兜底匹配也能生效
            sh("dumpsys SurfaceFlinger --list")
                .lineSequence()
                .forEach(::consume)
        }

        layers.sortWith(
            compareByDescending<String> {
                if (it.contains("SurfaceView") && it.contains("BLAST")) 1 else 0
            }.thenByDescending { recencyOf(it) },
        )
        return layers
    }

    private fun recencyOf(layer: String): Int {
        val hash = reHashSuffix.find(layer)?.groupValues?.get(1)?.toIntOrNull() ?: -1
        val at = reAtSuffix.find(layer)?.groupValues?.get(1)?.toIntOrNull() ?: -1
        return hash + at
    }

    private fun scanLatencyFps(layer: String, latencySource: Int): Float? {
        if (binderDumpUsable) {
            val result = runCatching {
                val total = fillIoBuffer(arrayOf("--latency", layer))
                latencyParser.parse(ioBuffer, total, latencySource, System.nanoTime())
            }.onFailure {
                binderDumpUsable = false
            }
            if (result.isSuccess) return result.getOrNull()
        }
        val text = sh("dumpsys SurfaceFlinger --latency ${shellQuote(layer)}")
        if (text.isBlank()) return null
        val bytes = text.toByteArray()
        return latencyParser.parse(bytes, bytes.size, latencySource, System.nanoTime())
    }

    private fun dumpSurfaceFlinger(args: Array<String>): ParcelFileDescriptor {
        val service = getService("SurfaceFlinger")
        val pipe = ParcelFileDescriptor.createPipe()
        val readFd = pipe[0]
        val writeFd = pipe[1]
        try {
            service.dumpAsync(writeFd.fileDescriptor, args)
        } catch (e: Exception) {
            runCatching { readFd.close() }
            runCatching { writeFd.close() }
            throw e
        }
        runCatching { writeFd.close() }
        return readFd
    }

    private fun fillIoBuffer(args: Array<String>): Int {
        return ParcelFileDescriptor.AutoCloseInputStream(dumpSurfaceFlinger(args)).use { input ->
            var n = 0
            while (n < ioBuffer.size) {
                val r = input.read(ioBuffer, n, ioBuffer.size - n)
                if (r < 0) break
                n += r
            }
            n
        }
    }

    private fun sh(cmd: String): String {
        val injected = shellExec
        if (injected != null) return injected(cmd)
        return runCatching { shellExecOnce(cmd) }.getOrElse {
            shellStop()
            shellExecOnce(cmd)
        }
    }

    private fun shellStart() {
        val process = ProcessBuilder("/system/bin/sh").start()
        shellProcess = process
        shellWriter = process.outputStream.bufferedWriter()
        shellReader = process.inputStream.bufferedReader()
    }

    private fun shellStop() {
        runCatching { shellWriter?.close() }
        runCatching { shellReader?.close() }
        shellProcess?.destroy()
        shellProcess = null
        shellWriter = null
        shellReader = null
    }

    @Throws(IOException::class)
    private fun shellExecOnce(cmd: String): String {
        val isAlive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            shellProcess?.isAlive == true
        } else {
            shellProcess != null
        }
        if (!isAlive) shellStart()
        val writer = shellWriter!!
        val reader = shellReader!!
        writer.write(cmd)
        writer.newLine()
        writer.write("echo $SHELL_MARKER")
        writer.newLine()
        writer.flush()
        val sb = StringBuilder()
        while (true) {
            val line = reader.readLine() ?: throw IOException("shell exited")
            if (line == SHELL_MARKER) break
            sb.append(line).append('\n')
        }
        return sb.toString().trim()
    }

    private fun shellQuote(value: String): String = "'${value.replace("'", "'\\''")}'"
}
