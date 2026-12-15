package com.example.logging

import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class AppLogLevel(val priority: Int, val shortTag: String, val label: String) {
    VERBOSE(2, "V", "Verbose"),
    DEBUG(3, "D", "Debug"),
    INFO(4, "I", "Info"),
    WARN(5, "W", "Warn"),
    ERROR(6, "E", "Error")
}

enum class AppLogCategory(val label: String) {
    APP("App"),
    NAVIGATION("Navigation"),
    SCANNER("Scanner"),
    MEDIA("Media"),
    VIDEO("Video"),
    GOOGLE_PHOTOS("Google Photos"),
    PHOTO_EDITOR("Photo Editor"),
    UI("UI")
}

data class LoggerConfig(
    val enabled: Boolean = false,
    val minLevel: AppLogLevel = AppLogLevel.DEBUG,
    val persistToFile: Boolean = true,
    val mirrorToLogcat: Boolean = true,
    val captureUncaughtExceptions: Boolean = true,
    val maxBufferEntries: Int = 500,
    val enabledCategories: Set<AppLogCategory> = AppLogCategory.entries.toSet()
)

data class AppLogEntry(
    val id: Long,
    val timestampMillis: Long,
    val level: AppLogLevel,
    val category: AppLogCategory,
    val tag: String,
    val threadName: String,
    val message: String,
    val stackTrace: String? = null
)

/**
 * Redacts private/personal user information (URIs, storage paths, filenames,
 * email addresses, phone numbers, GPS coordinates, IP addresses, and secrets/PINs)
 * before any log entry is stored, mirrored to logcat, or exported.
 */
object LogPrivacySanitizer {

    private val uriRegex = Regex("""\b(?:content|file|geo|https?)://[^\s)\]}'",;]+""", RegexOption.IGNORE_CASE)
    private val emailRegex = Regex("""\b[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}\b""")
    private val storagePathRegex = Regex(
        """(?<![A-Za-z0-9_])(?:/(?:storage|sdcard|mnt|data|emulated|proc|system|vendor|product|apex)/[^\s)\]}'",;:]+|(?:DCIM|Pictures|Movies|Download|Downloads|Documents|Music|Recordings|WhatsApp|Telegram|Screenshots)/[^\s)\]}'",;:]+)""",
        RegexOption.IGNORE_CASE
    )
    private val mediaFilenameRegex = Regex(
        """(?<![A-Za-z0-9_])[A-Za-z0-9][A-Za-z0-9._\-]{0,120}\.(?:jpe?g|png|webp|heic|heif|dng|raw|cr2|nef|arw|gif|bmp|tiff?|mp4|mov|mkv|webm|3gp|avi|m4v|pdf|zip|rar|7z|jks|p12|pem|key)\b""",
        RegexOption.IGNORE_CASE
    )
    private val gpsPairRegex = Regex("""(?<![A-Za-z0-9_.])(-?\d{1,2}\.\d{4,8})\s*,\s*(-?\d{1,3}\.\d{4,8})(?![A-Za-z0-9_.])""")
    private val ipv4Regex = Regex("""\b(?:\d{1,3}\.){3}\d{1,3}\b""")
    private val phoneRegex = Regex("""(?<![A-Za-z0-9_])(?:\+\d{1,3}[\s.\-]?)?(?:\(\d{2,4}\)[\s.\-]?|\d{3}[\s.\-])\d{3}[\s.\-]\d{4}\b""")
    private val sensitiveKeyValueRegex = Regex(
        """\b(pin|pass(?:word)?|secret|token|auth(?:orization)?|cookie|session|uid|user(?:name)?|email|account|lat(?:itude)?|lon(?:gitude)?)\s*([=:])\s*[^\s,;)\]}]+""",
        RegexOption.IGNORE_CASE
    )

    fun sanitize(raw: String): String {
        if (raw.isBlank()) return raw
        var text = raw
        text = uriRegex.replace(text, "<redacted-uri>")
        text = emailRegex.replace(text, "<redacted-email>")
        text = storagePathRegex.replace(text, "<redacted-path>")
        text = mediaFilenameRegex.replace(text, "<redacted-file>")
        text = gpsPairRegex.replace(text, "<redacted-coords>")
        text = sensitiveKeyValueRegex.replace(text) { match ->
            "${match.groupValues[1]}${match.groupValues[2]}<redacted>"
        }
        text = ipv4Regex.replace(text, "<redacted-ip>")
        text = phoneRegex.replace(text, "<redacted-phone>")
        return text
    }

    fun sanitizeStackTrace(stackTrace: String?): String? {
        if (stackTrace.isNullOrBlank()) return stackTrace
        return stackTrace
            .lineSequence()
            .map { line ->
                // Preserve Kotlin/Java stack frames while scrubbing any paths, URIs, or PII in exception messages
                if (line.trimStart().startsWith("at ")) line else sanitize(line)
            }
            .joinToString("\n")
    }
}

object AppLogger {

    private const val LOG_DIR_NAME = "logs"
    private const val ACTIVE_LOG_FILE_NAME = "aperture_app.log"
    private const val ARCHIVE_LOG_FILE_NAME = "aperture_app.prev.log"
    private const val MAX_LOG_FILE_BYTES = 2L * 1024L * 1024L // 2 MB
    private const val LOGCAT_PREFIX = "Aperture"

    private val initialized = AtomicBoolean(false)
    private val persistedEntriesLoaded = AtomicBoolean(false)
    private val crashHandlerInstalled = AtomicBoolean(false)
    private val nextEntryId = AtomicLong(1L)
    private val fileLock = Any()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var currentConfig: LoggerConfig = LoggerConfig()

    private var previousUncaughtHandler: Thread.UncaughtExceptionHandler? = null

    private val _entries = MutableStateFlow<List<AppLogEntry>>(emptyList())
    val entries: StateFlow<List<AppLogEntry>> = _entries.asStateFlow()

    private val _logFileSizeBytes = MutableStateFlow(0L)
    val logFileSizeBytes: StateFlow<Long> = _logFileSizeBytes.asStateFlow()

    fun initialize(context: Context, initialConfig: LoggerConfig = LoggerConfig()) {
        appContext = context.applicationContext
        currentConfig = initialConfig

        if (initialized.compareAndSet(false, true)) {
            installCrashHandler()
            if (initialConfig.enabled) {
                loadPersistedEntriesOnce()
                i(
                    category = AppLogCategory.APP,
                    tag = "AppLogger",
                    message = "Logger initialized (v${BuildConfig.VERSION_NAME}, Android API ${Build.VERSION.SDK_INT})"
                )
            }
        }
    }

    fun updateConfig(config: LoggerConfig) {
        val prev = currentConfig
        currentConfig = config
        val maxEntries = config.maxBufferEntries.coerceIn(100, 5000)
        _entries.update { list ->
            if (list.size > maxEntries) list.takeLast(maxEntries) else list
        }
        if (initialized.get() && config.enabled) {
            loadPersistedEntriesOnce()
        }
        if (initialized.get() && prev != config && config.enabled) {
            d(
                category = AppLogCategory.APP,
                tag = "AppLogger",
                message = "Logger config updated: minLevel=${config.minLevel.label}, file=${config.persistToFile}, logcat=${config.mirrorToLogcat}, buffer=${config.maxBufferEntries}, categories=${config.enabledCategories.size}/${AppLogCategory.entries.size}"
            )
        }
    }

    private fun loadPersistedEntriesOnce() {
        if (persistedEntriesLoaded.compareAndSet(false, true)) {
            ioScope.launch {
                loadPersistedEntries()
                refreshLogFileSize()
            }
        }
    }

    fun v(category: AppLogCategory, tag: String, message: String, throwable: Throwable? = null) =
        log(AppLogLevel.VERBOSE, category, tag, message, throwable)

    fun d(category: AppLogCategory, tag: String, message: String, throwable: Throwable? = null) =
        log(AppLogLevel.DEBUG, category, tag, message, throwable)

    fun i(category: AppLogCategory, tag: String, message: String, throwable: Throwable? = null) =
        log(AppLogLevel.INFO, category, tag, message, throwable)

    fun w(category: AppLogCategory, tag: String, message: String, throwable: Throwable? = null) =
        log(AppLogLevel.WARN, category, tag, message, throwable)

    fun e(category: AppLogCategory, tag: String, message: String, throwable: Throwable? = null) =
        log(AppLogLevel.ERROR, category, tag, message, throwable)

    fun log(
        level: AppLogLevel,
        category: AppLogCategory,
        tag: String,
        message: String,
        throwable: Throwable? = null
    ) {
        val config = currentConfig
        if (!config.enabled) return
        if (level.priority < config.minLevel.priority) return
        if (category !in config.enabledCategories) return

        val safeMessage = LogPrivacySanitizer.sanitize(message)
        val stackTrace = LogPrivacySanitizer.sanitizeStackTrace(throwable?.let { formatThrowable(it) })
        val entry = AppLogEntry(
            id = nextEntryId.getAndIncrement(),
            timestampMillis = System.currentTimeMillis(),
            level = level,
            category = category,
            tag = tag,
            threadName = Thread.currentThread().name,
            message = safeMessage,
            stackTrace = stackTrace
        )

        if (config.mirrorToLogcat) {
            val logcatTag = "$LOGCAT_PREFIX/$tag"
            val formatted = "[${category.name}] $safeMessage"
            when (level) {
                AppLogLevel.VERBOSE -> if (stackTrace != null) Log.v(logcatTag, "$formatted\n$stackTrace") else Log.v(logcatTag, formatted)
                AppLogLevel.DEBUG -> if (stackTrace != null) Log.d(logcatTag, "$formatted\n$stackTrace") else Log.d(logcatTag, formatted)
                AppLogLevel.INFO -> if (stackTrace != null) Log.i(logcatTag, "$formatted\n$stackTrace") else Log.i(logcatTag, formatted)
                AppLogLevel.WARN -> if (stackTrace != null) Log.w(logcatTag, "$formatted\n$stackTrace") else Log.w(logcatTag, formatted)
                AppLogLevel.ERROR -> if (stackTrace != null) Log.e(logcatTag, "$formatted\n$stackTrace") else Log.e(logcatTag, formatted)
            }
        }

        val maxEntries = config.maxBufferEntries.coerceIn(100, 5000)
        _entries.update { current ->
            val appended = current + entry
            if (appended.size > maxEntries) appended.takeLast(maxEntries) else appended
        }

        if (config.persistToFile) {
            ioScope.launch {
                appendEntryToDisk(entry)
            }
        }
    }

    fun clearLogs() {
        _entries.value = emptyList()
        ioScope.launch {
            synchronized(fileLock) {
                getLogFile()?.let { runCatching { it.delete() } }
                getArchiveLogFile()?.let { runCatching { it.delete() } }
            }
            refreshLogFileSize()
        }
    }

    fun formatEntryLine(entry: AppLogEntry): String {
        val timeText = formatFullTimestamp(entry.timestampMillis)
        val base = "$timeText | ${entry.level.shortTag} | ${entry.category.name} | ${entry.tag} | [${entry.threadName}] ${entry.message}"
        return if (!entry.stackTrace.isNullOrBlank()) {
            "$base\n${entry.stackTrace}"
        } else {
            base
        }
    }

    fun formatLogsReport(entriesToExport: List<AppLogEntry> = _entries.value): String {
        val cfg = currentConfig
        return buildString {
            appendLine("=== Aperture Diagnostic Log Report ===")
            appendLine("Generated: ${formatFullTimestamp(System.currentTimeMillis())}")
            appendLine("App: ${BuildConfig.APPLICATION_ID} v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Platform: Android API ${Build.VERSION.SDK_INT}")
            appendLine("Privacy: Automatic redaction active (no personal paths, filenames, URIs, or device IDs)")
            appendLine("Logger Config: enabled=${cfg.enabled}, minLevel=${cfg.minLevel.label}, file=${cfg.persistToFile}, logcat=${cfg.mirrorToLogcat}, buffer=${cfg.maxBufferEntries}")
            appendLine("Entries: ${entriesToExport.size}")
            appendLine("======================================")
            appendLine()
            entriesToExport.forEach { entry ->
                appendLine(formatEntryLine(entry))
            }
        }
    }

    suspend fun exportLogsToShareableUri(
        context: Context,
        entriesToExport: List<AppLogEntry> = _entries.value
    ): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, LOG_DIR_NAME).apply { mkdirs() }
            // Prune older exported files beyond the latest 3
            dir.listFiles { f -> f.name.startsWith("aperture_logs_") && f.name.endsWith(".txt") }
                ?.sortedByDescending { it.lastModified() }
                ?.drop(3)
                ?.forEach { runCatching { it.delete() } }

            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val exportFile = File(dir, "aperture_logs_$stamp.txt")
            exportFile.writeText(formatLogsReport(entriesToExport))
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", exportFile)
        }.onFailure { err ->
            e(AppLogCategory.APP, "AppLogger", "Failed to export diagnostic log file", err)
        }.getOrNull()
    }

    fun formatShortTime(timestampMillis: Long): String {
        return SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(timestampMillis))
    }

    private fun formatFullTimestamp(timestampMillis: Long): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(timestampMillis))
    }

    private fun installCrashHandler() {
        if (!crashHandlerInstalled.compareAndSet(false, true)) return
        previousUncaughtHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val cfg = currentConfig
            if (cfg.enabled && cfg.captureUncaughtExceptions) {
                runCatching {
                    val safeMsg = LogPrivacySanitizer.sanitize(
                        "FATAL CRASH on thread ${thread.name}: ${throwable.message ?: throwable.javaClass.simpleName}"
                    )
                    val safeStack = LogPrivacySanitizer.sanitizeStackTrace(formatThrowable(throwable))
                    val crashEntry = AppLogEntry(
                        id = nextEntryId.getAndIncrement(),
                        timestampMillis = System.currentTimeMillis(),
                        level = AppLogLevel.ERROR,
                        category = AppLogCategory.APP,
                        tag = "UncaughtException",
                        threadName = thread.name,
                        message = safeMsg,
                        stackTrace = safeStack
                    )
                    if (cfg.persistToFile) {
                        appendEntryToDisk(crashEntry)
                    }
                    if (cfg.mirrorToLogcat) {
                        Log.e("$LOGCAT_PREFIX/UncaughtException", if (safeStack != null) "$safeMsg\n$safeStack" else safeMsg)
                    }
                }
            }
            previousUncaughtHandler?.uncaughtException(thread, throwable)
        }
    }

    private fun getLogDir(): File? {
        val ctx = appContext ?: return null
        return File(ctx.filesDir, LOG_DIR_NAME).apply { mkdirs() }
    }

    private fun getLogFile(): File? = getLogDir()?.let { File(it, ACTIVE_LOG_FILE_NAME) }
    private fun getArchiveLogFile(): File? = getLogDir()?.let { File(it, ARCHIVE_LOG_FILE_NAME) }

    private fun appendEntryToDisk(entry: AppLogEntry) {
        val file = getLogFile() ?: return
        synchronized(fileLock) {
            runCatching {
                if (file.exists() && file.length() >= MAX_LOG_FILE_BYTES) {
                    val archive = getArchiveLogFile()
                    if (archive != null) {
                        if (archive.exists()) archive.delete()
                        file.renameTo(archive)
                    }
                }
                val encodedStack = entry.stackTrace?.replace("\n", "\\n")?.replace("\r", "") ?: ""
                val safeMsg = entry.message.replace("\n", " ").replace("\r", "")
                val line = "${entry.timestampMillis}\t${entry.level.name}\t${entry.category.name}\t${entry.tag}\t${entry.threadName}\t$safeMsg\t$encodedStack\n"
                file.appendText(line)
            }
        }
        refreshLogFileSize()
    }

    private fun loadPersistedEntries() {
        val file = getLogFile() ?: return
        val maxEntries = currentConfig.maxBufferEntries.coerceIn(100, 5000)
        val loaded = synchronized(fileLock) {
            if (!file.exists()) return@synchronized emptyList()
            runCatching {
                file.readLines()
                    .takeLast(maxEntries)
                    .mapNotNull { line -> parsePersistedLine(line) }
            }.getOrDefault(emptyList())
        }
        if (loaded.isNotEmpty()) {
            _entries.update { existing ->
                val merged = (loaded + existing).sortedBy { it.timestampMillis }
                if (merged.size > maxEntries) merged.takeLast(maxEntries) else merged
            }
        }
    }

    private fun parsePersistedLine(line: String): AppLogEntry? {
        val parts = line.split('\t')
        if (parts.size < 6) return null
        val ts = parts[0].toLongOrNull() ?: return null
        val level = runCatching { AppLogLevel.valueOf(parts[1]) }.getOrNull() ?: AppLogLevel.INFO
        val category = when (parts[2]) {
            "AI_EDITOR" -> AppLogCategory.PHOTO_EDITOR
            else -> runCatching { AppLogCategory.valueOf(parts[2]) }.getOrNull() ?: AppLogCategory.APP
        }
        val tag = parts[3]
        val thread = parts[4]
        val message = LogPrivacySanitizer.sanitize(parts[5])
        val stack = LogPrivacySanitizer.sanitizeStackTrace(
            parts.getOrNull(6)?.takeIf { it.isNotBlank() }?.replace("\\n", "\n")
        )
        return AppLogEntry(
            id = nextEntryId.getAndIncrement(),
            timestampMillis = ts,
            level = level,
            category = category,
            tag = tag,
            threadName = thread,
            message = message,
            stackTrace = stack
        )
    }

    private fun refreshLogFileSize() {
        val activeSize = getLogFile()?.takeIf { it.exists() }?.length() ?: 0L
        val archiveSize = getArchiveLogFile()?.takeIf { it.exists() }?.length() ?: 0L
        _logFileSizeBytes.value = activeSize + archiveSize
    }

    private fun formatThrowable(throwable: Throwable): String {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        return sw.toString().trim()
    }
}
