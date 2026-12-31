package app.gamenative.ai

import app.gamenative.PrefManager
import app.gamenative.utils.DebugReportUtils
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object CustomAiReportHelper {

    private const val MAX_HEADER_CHARS = 4_000
    private const val MAX_PERF_CHARS = 2_000
    private const val MAX_EXIT_TRACE_CHARS = 3_000
    private const val MAX_WINE_LOG_BYTES = 12_000
    private const val MAX_LOGCAT_BYTES = 6_000

    fun isReady(): Boolean {
        if (!PrefManager.customAiEnabled) return false
        val provider = activeProvider()
        return PrefManager.getCustomAiApiKey(provider.id).isNotBlank()
    }

    fun activeProvider(): CustomAiProvider = CustomAiProvider.fromId(PrefManager.customAiProvider)

    fun activeModel(provider: CustomAiProvider = activeProvider()): String =
        PrefManager.getCustomAiModel(provider.id).ifBlank { provider.defaultModel }

    suspend fun buildReportPrompt(
        reportDir: File,
        issueText: String,
        gameName: String,
        deviceName: String,
    ): String = withContext(Dispatchers.IO) {
        val header = readTextSafe(DebugReportUtils.headerFile(reportDir), MAX_HEADER_CHARS)
        val perf = readTextSafe(DebugReportUtils.perfFile(reportDir), MAX_PERF_CHARS)
        val exitTrace = readTextTailSafe(DebugReportUtils.exitTraceFile(reportDir), MAX_EXIT_TRACE_CHARS)
        val wineLog = readGzipTailSafe(DebugReportUtils.logFile(reportDir), MAX_WINE_LOG_BYTES)
        val logcat = readGzipTailSafe(DebugReportUtils.logcatFile(reportDir), MAX_LOGCAT_BYTES)

        buildString {
            appendLine("Analyze this GameNative (Android Wine/Proton) debug report and suggest concrete fixes.")
            if (gameName.isNotBlank()) appendLine("Game: $gameName")
            if (deviceName.isNotBlank()) appendLine("Device: $deviceName")
            if (issueText.isNotBlank()) {
                appendLine()
                appendLine("=== User Description ===")
                appendLine(issueText.trim())
            }
            if (!header.isNullOrBlank()) {
                appendLine()
                appendLine("=== header.json ===")
                appendLine(header)
            }
            if (!perf.isNullOrBlank()) {
                appendLine()
                appendLine("=== perf.json ===")
                appendLine(perf)
            }
            if (!exitTrace.isNullOrBlank()) {
                appendLine()
                appendLine("=== exit_trace.txt (tail) ===")
                appendLine(exitTrace)
            }
            if (!wineLog.isNullOrBlank()) {
                appendLine()
                appendLine("=== wine_log (tail) ===")
                appendLine(wineLog)
            }
            if (!logcat.isNullOrBlank()) {
                appendLine()
                appendLine("=== logcat (tail) ===")
                appendLine(logcat)
            }
            appendLine()
            appendLine("Give: (1) likely root cause, (2) step-by-step GameNative container/driver/Wine/DXVK/Box64/FEX settings to try, (3) any missing dependency or Steam launch option.")
        }
    }

    suspend fun analyzeReport(
        prompt: String,
    ): Result<String> {
        val provider = activeProvider()
        val apiKey = PrefManager.getCustomAiApiKey(provider.id)
        val model = activeModel(provider)
        return CustomAiClient.sendPrompt(
            provider = provider,
            apiKey = apiKey,
            model = model,
            userPrompt = prompt,
        )
    }

    private fun readTextSafe(file: File, maxChars: Int): String? = runCatching {
        if (!file.isFile) return@runCatching null
        val text = file.readText()
        if (text.length <= maxChars) text else text.take(maxChars) + "\n...[truncated]"
    }.getOrNull()

    private fun readTextTailSafe(file: File, maxChars: Int): String? = runCatching {
        if (!file.isFile) return@runCatching null
        val text = file.readText()
        if (text.length <= maxChars) text else "...[truncated]\n" + text.takeLast(maxChars)
    }.getOrNull()

    private fun readGzipTailSafe(file: File, maxBytes: Int): String? = runCatching {
        if (!file.isFile) return@runCatching null
        val ring = ByteArrayOutputStream()
        GZIPInputStream(file.inputStream().buffered()).use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                ring.write(buf, 0, n)
                if (ring.size() > maxBytes * 2) {
                    val bytes = ring.toByteArray()
                    ring.reset()
                    ring.write(bytes, bytes.size - maxBytes, maxBytes)
                }
            }
        }
        val bytes = ring.toByteArray()
        val slice = if (bytes.size <= maxBytes) {
            bytes.decodeToString()
        } else {
            "...[truncated]\n" + bytes.copyOfRange(bytes.size - maxBytes, bytes.size).decodeToString()
        }
        slice.ifBlank { null }
    }.getOrNull()
}
