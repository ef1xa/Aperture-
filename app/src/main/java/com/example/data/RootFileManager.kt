package com.example.data

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import android.provider.MediaStore
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

enum class RootAccessStatus(val label: String) {
    UNCHECKED("Not checked"),
    CHECKING("Checking…"),
    GRANTED("Root granted (uid=0)"),
    DENIED("Root denied"),
    UNAVAILABLE("No root binary")
}

data class RootStatusInfo(
    val status: RootAccessStatus = RootAccessStatus.UNCHECKED,
    val suBinaryPath: String? = null,
    val uidOutput: String? = null,
    val detailMessage: String = "Root mode is off. Enable it to run file operations with superuser access."
) {
    val isGranted: Boolean
        get() = status == RootAccessStatus.GRANTED
}

data class RootFileEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val isSymlink: Boolean = false,
    val symlinkTarget: String? = null,
    val permissions: String = "----------",
    val octalMode: String = "0644",
    val owner: String = "root",
    val group: String = "root",
    val sizeBytes: Long = 0L,
    val modifiedLabel: String = "",
    val isHidden: Boolean = name.startsWith(".")
) {
    val isImageOrVideo: Boolean
        get() {
            if (isDirectory) return false
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in MEDIA_EXTENSIONS
        }

    companion object {
        private val MEDIA_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp", "dng", "avif",
            "mp4", "mkv", "mov", "webm", "3gp", "avi", "m4v"
        )
    }
}

data class ChmodPermissions(
    val ownerRead: Boolean = true,
    val ownerWrite: Boolean = true,
    val ownerExec: Boolean = false,
    val groupRead: Boolean = true,
    val groupWrite: Boolean = false,
    val groupExec: Boolean = false,
    val otherRead: Boolean = true,
    val otherWrite: Boolean = false,
    val otherExec: Boolean = false
) {
    fun toOctalString(): String {
        val owner = (if (ownerRead) 4 else 0) + (if (ownerWrite) 2 else 0) + (if (ownerExec) 1 else 0)
        val group = (if (groupRead) 4 else 0) + (if (groupWrite) 2 else 0) + (if (groupExec) 1 else 0)
        val other = (if (otherRead) 4 else 0) + (if (otherWrite) 2 else 0) + (if (otherExec) 1 else 0)
        return "0$owner$group$other"
    }

    fun toSymbolicString(isDirectory: Boolean = false): String {
        val prefix = if (isDirectory) "d" else "-"
        return buildString {
            append(prefix)
            append(if (ownerRead) 'r' else '-')
            append(if (ownerWrite) 'w' else '-')
            append(if (ownerExec) 'x' else '-')
            append(if (groupRead) 'r' else '-')
            append(if (groupWrite) 'w' else '-')
            append(if (groupExec) 'x' else '-')
            append(if (otherRead) 'r' else '-')
            append(if (otherWrite) 'w' else '-')
            append(if (otherExec) 'x' else '-')
        }
    }

    companion object {
        fun fromOctal(rawOctal: String): ChmodPermissions {
            val normalized = RootShellSanitizer.validateChmodMode(rawOctal) ?: return ChmodPermissions()
            val digits = normalized.takeLast(3)
            val owner = digits[0].digitToInt()
            val group = digits[1].digitToInt()
            val other = digits[2].digitToInt()
            return ChmodPermissions(
                ownerRead = (owner and 4) != 0,
                ownerWrite = (owner and 2) != 0,
                ownerExec = (owner and 1) != 0,
                groupRead = (group and 4) != 0,
                groupWrite = (group and 2) != 0,
                groupExec = (group and 1) != 0,
                otherRead = (other and 4) != 0,
                otherWrite = (other and 2) != 0,
                otherExec = (other and 1) != 0
            )
        }
    }
}

data class RootOperationResult(
    val success: Boolean,
    val message: String,
    val output: String = "",
    val exitCode: Int = 0
)

/**
 * Pure-Kotlin shell sanitization, POSIX path validation, and output parsing utilities
 * used by [RootFileManager]. Fully unit-testable on JVM.
 */
object RootShellSanitizer {

    private val CHMOD_PATTERN = Regex("^[0-7]{3,4}$")

    private val PROTECTED_SYSTEM_PATHS = setOf(
        "/",
        "/system",
        "/system_ext",
        "/vendor",
        "/product",
        "/odm",
        "/apex",
        "/proc",
        "/sys",
        "/dev",
        "/boot",
        "/recovery",
        "/data",
        "/data/data",
        "/data/user",
        "/data/user/0",
        "/data/adb",
        "/storage",
        "/storage/emulated",
        "/storage/emulated/0",
        "/sdcard"
    )

    /**
     * Validates and normalizes an absolute POSIX path.
     * Rejects relative paths, NUL/newline/control chars, and `..` traversal segments.
     */
    fun validateAbsolutePath(rawPath: String): String? {
        val trimmed = rawPath.trim()
        if (trimmed.isEmpty() || !trimmed.startsWith("/")) return null
        if (trimmed.any { it == '\u0000' || it == '\n' || it == '\r' || it.code < 0x20 }) return null

        val rawSegments = trimmed.split('/')
        val cleanSegments = mutableListOf<String>()
        for (segment in rawSegments) {
            when (segment) {
                "", "." -> continue
                ".." -> return null
                else -> cleanSegments.add(segment)
            }
        }
        return if (cleanSegments.isEmpty()) "/" else "/" + cleanSegments.joinToString("/")
    }

    /**
     * Validates a single file or directory name (not a path).
     */
    fun validateEntryName(rawName: String): String? {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty() || trimmed.length > 255) return null
        if (trimmed == "." || trimmed == "..") return null
        if (trimmed.any {
                it == '/' || it == '\\' || it == '\u0000' || it == '\n' || it == '\r' || it.code < 0x20
            }
        ) {
            return null
        }
        return trimmed
    }

    /**
     * Validates an octal chmod mode (e.g. `755` or `0755`) and returns a normalized 4-digit string.
     */
    fun validateChmodMode(rawMode: String): String? {
        val trimmed = rawMode.trim()
        if (!CHMOD_PATTERN.matches(trimmed)) return null
        return if (trimmed.length == 3) "0$trimmed" else trimmed
    }

    /**
     * Safely quotes any argument for POSIX `sh` using single-quote escaping so shell
     * metacharacters (`;`, `|`, `&`, `$()`, backticks, globs, spaces) cannot be interpreted.
     */
    fun shellQuote(arg: String): String {
        require(!arg.contains('\u0000') && !arg.contains('\n') && !arg.contains('\r')) {
            "Shell argument contains disallowed control characters"
        }
        return "'" + arg.replace("'", "'\\''") + "'"
    }

    /**
     * Returns true if [normalizedPath] is a critical OS/mount root that must never be
     * deleted, moved, or renamed.
     */
    fun isProtectedSystemPath(normalizedPath: String): Boolean {
        val clean = validateAbsolutePath(normalizedPath) ?: return true
        return clean in PROTECTED_SYSTEM_PATHS
    }

    fun parentPathOf(path: String): String {
        val normalized = validateAbsolutePath(path) ?: return "/"
        if (normalized == "/") return "/"
        val idx = normalized.lastIndexOf('/')
        return if (idx <= 0) "/" else normalized.substring(0, idx)
    }

    fun joinPath(parentDir: String, childName: String): String? {
        val cleanParent = validateAbsolutePath(parentDir) ?: return null
        val cleanChild = validateEntryName(childName) ?: return null
        return if (cleanParent == "/") "/$cleanChild" else "$cleanParent/$cleanChild"
    }

    fun symbolicPermissionsToOctal(permissions: String): String {
        if (permissions.length < 10) return "0644"
        val p = permissions.substring(1, 10)
        var special = 0
        var owner = 0
        var group = 0
        var other = 0

        if (p[0] == 'r') owner += 4
        if (p[1] == 'w') owner += 2
        when (p[2]) {
            'x' -> owner += 1
            's' -> { owner += 1; special += 4 }
            'S' -> special += 4
        }

        if (p[3] == 'r') group += 4
        if (p[4] == 'w') group += 2
        when (p[5]) {
            'x' -> group += 1
            's' -> { group += 1; special += 2 }
            'S' -> special += 2
        }

        if (p[6] == 'r') other += 4
        if (p[7] == 'w') other += 2
        when (p[8]) {
            'x' -> other += 1
            't' -> { other += 1; special += 1 }
            'T' -> special += 1
        }
        return "$special$owner$group$other"
    }

    /**
     * Resolves a unique destination path inside [destDir] without overwriting an existing entry.
     */
    fun resolveUniqueFileName(fileName: String, existingNames: Set<String>): String {
        val clean = validateEntryName(fileName) ?: "file"
        if (clean !in existingNames) return clean
        val dotIdx = clean.lastIndexOf('.')
        val base = if (dotIdx > 0) clean.substring(0, dotIdx) else clean
        val ext = if (dotIdx > 0) clean.substring(dotIdx) else ""
        var counter = 1
        while (counter < 10_000) {
            val candidate = "$base ($counter)$ext"
            if (candidate !in existingNames) return candidate
            counter++
        }
        return "${base}_${System.currentTimeMillis()}$ext"
    }

    /**
     * Parses Toybox / BusyBox / GNU `ls -la` output into structured [RootFileEntry] items.
     */
    fun parseLsOutput(rawOutput: String, parentDir: String): List<RootFileEntry> {
        val cleanParent = validateAbsolutePath(parentDir) ?: "/"
        val results = mutableListOf<RootFileEntry>()

        // Standard POSIX/Toybox ls -la line patterns:
        // drwxrwx--x 4 root sdcard_rw 4096 2026-12-05 15:52 Camera
        // lrwxrwxrwx 1 root root 21 2026-01-01 00:00 sdcard -> /storage/self/primary
        // -rw-rw---- 1 u0_a214 media_rw 1843200 Dec  5 15:52 My Photo 01.jpg
        val isoDateRegex = Regex(
            """^([\-dlcbps][rwxstST\-]{9}[.+@]?)\s+\d+\s+(\S+)\s+(\S+)\s+(\d+(?:,\s*\d+)?)\s+(\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2}(?::\d{2}(?:\.\d+)?)?(?:\s+[+-]\d{4})?)\s+(.+)$"""
        )
        val traditionalDateRegex = Regex(
            """^([\-dlcbps][rwxstST\-]{9}[.+@]?)\s+\d+\s+(\S+)\s+(\S+)\s+(\d+(?:,\s*\d+)?)\s+([A-Z][a-z]{2}\s+\d{1,2}\s+(?:\d{2}:\d{2}|\d{4}))\s+(.+)$"""
        )

        for (rawLine in rawOutput.lineSequence()) {
            val line = rawLine.trimEnd('\r')
            if (line.isBlank() || line.startsWith("total ")) continue

            val match = isoDateRegex.matchEntire(line) ?: traditionalDateRegex.matchEntire(line) ?: continue
            val permsRaw = match.groupValues[1]
            val perms = permsRaw.take(10)
            val owner = match.groupValues[2]
            val group = match.groupValues[3]
            val sizeToken = match.groupValues[4].trim()
            val sizeBytes = if (sizeToken.contains(',')) 0L else sizeToken.toLongOrNull() ?: 0L
            val dateLabel = match.groupValues[5].trim()
            val nameAndLink = match.groupValues[6]

            val isSymlink = perms.startsWith('l')
            val (name, symlinkTarget) = if (isSymlink && nameAndLink.contains(" -> ")) {
                val idx = nameAndLink.indexOf(" -> ")
                nameAndLink.substring(0, idx) to nameAndLink.substring(idx + 4)
            } else {
                nameAndLink to null
            }

            if (name == "." || name == ".." || name.isBlank()) continue
            val entryPath = joinPath(cleanParent, name) ?: continue
            val isDir = perms.startsWith('d')

            results.add(
                RootFileEntry(
                    name = name,
                    path = entryPath,
                    isDirectory = isDir,
                    isSymlink = isSymlink,
                    symlinkTarget = symlinkTarget,
                    permissions = perms,
                    octalMode = symbolicPermissionsToOctal(perms),
                    owner = owner,
                    group = group,
                    sizeBytes = sizeBytes,
                    modifiedLabel = dateLabel,
                    isHidden = name.startsWith(".")
                )
            )
        }

        return results.sortedWith(
            compareByDescending<RootFileEntry> { it.isDirectory }
                .thenBy { it.name.lowercase() }
        )
    }
}

/**
 * Executes real Android superuser (`su`) shell operations for the file manager
 * and bridges root-accelerated media file operations back into Android's MediaStore.
 */
class RootFileManager(private val context: Context) {

    companion object {
        const val DEFAULT_START_PATH = "/storage/emulated/0"

        private val KNOWN_SU_PATHS = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/vendor/bin/su",
            "/data/adb/magisk/su",
            "/data/adb/ksu/bin/su",
            "/data/adb/ap/bin/su"
        )
    }

    fun detectSuBinary(): String? {
        for (candidate in KNOWN_SU_PATHS) {
            val file = File(candidate)
            if (file.exists() && file.canExecute()) return candidate
        }
        val pathEnv = System.getenv("PATH").orEmpty()
        for (dir in pathEnv.split(':')) {
            if (dir.isBlank()) continue
            val candidate = File(dir, "su")
            if (candidate.exists() && candidate.canExecute()) {
                return candidate.absolutePath
            }
        }
        return null
    }

    suspend fun checkRootAccess(timeoutMs: Long = 5_000L): RootStatusInfo = withContext(Dispatchers.IO) {
        val detectedPath = detectSuBinary()
        val idResult = executeRootCommand("id", timeoutMs = timeoutMs, suBinaryHint = detectedPath)
        val output = idResult.output.trim()
        when {
            idResult.success && output.contains("uid=0") -> {
                AppLogger.i(AppLogCategory.MEDIA, "RootFileManager", "Root access granted: $output")
                RootStatusInfo(
                    status = RootAccessStatus.GRANTED,
                    suBinaryPath = detectedPath ?: "su",
                    uidOutput = output,
                    detailMessage = "Superuser active ($output). File operations run with root privileges."
                )
            }
            detectedPath != null || idResult.exitCode == 1 || idResult.exitCode == 13 ||
                output.contains("permission denied", ignoreCase = true) ||
                idResult.message.contains("denied", ignoreCase = true) -> {
                AppLogger.w(AppLogCategory.MEDIA, "RootFileManager", "Root access denied (exit=${idResult.exitCode}): ${idResult.message}")
                RootStatusInfo(
                    status = RootAccessStatus.DENIED,
                    suBinaryPath = detectedPath,
                    uidOutput = output.ifBlank { null },
                    detailMessage = "Superuser request was denied. Grant access in Magisk, KernelSU, or APatch and tap Test Root."
                )
            }
            else -> {
                AppLogger.i(AppLogCategory.MEDIA, "RootFileManager", "No su binary detected on device")
                RootStatusInfo(
                    status = RootAccessStatus.UNAVAILABLE,
                    suBinaryPath = null,
                    uidOutput = null,
                    detailMessage = "No su binary detected on this device. Standard file operations remain active."
                )
            }
        }
    }

    suspend fun executeRootCommand(
        command: String,
        timeoutMs: Long = 15_000L,
        suBinaryHint: String? = null
    ): RootOperationResult = withContext(Dispatchers.IO) {
        val suExecutable = suBinaryHint ?: detectSuBinary() ?: "su"
        var process: Process? = null
        try {
            process = ProcessBuilder(suExecutable, "-c", command)
                .redirectErrorStream(true)
                .start()

            val outputBuilder = StringBuilder()
            val readerThread = Thread {
                runCatching {
                    process.inputStream.bufferedReader().use { reader ->
                        val buffer = CharArray(4096)
                        var read = reader.read(buffer)
                        while (read >= 0) {
                            outputBuilder.append(buffer, 0, read)
                            read = reader.read(buffer)
                        }
                    }
                }
            }
            readerThread.start()

            val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                readerThread.join(500L)
                return@withContext RootOperationResult(
                    success = false,
                    message = "Root command timed out after ${timeoutMs / 1000}s",
                    output = outputBuilder.toString().trim(),
                    exitCode = -1
                )
            }
            readerThread.join(1_000L)
            val exitCode = process.exitValue()
            val combinedOutput = outputBuilder.toString().trim()
            if (exitCode == 0) {
                RootOperationResult(
                    success = true,
                    message = "Command succeeded",
                    output = combinedOutput,
                    exitCode = 0
                )
            } else {
                RootOperationResult(
                    success = false,
                    message = combinedOutput.ifBlank { "Root command failed (exit $exitCode)" },
                    output = combinedOutput,
                    exitCode = exitCode
                )
            }
        } catch (err: Exception) {
            RootOperationResult(
                success = false,
                message = err.message ?: "Unable to launch su binary",
                output = "",
                exitCode = -1
            )
        } finally {
            runCatching { process?.destroy() }
        }
    }

    suspend fun listDirectory(
        rawPath: String,
        useRoot: Boolean
    ): Result<List<RootFileEntry>> = withContext(Dispatchers.IO) {
        val normalized = RootShellSanitizer.validateAbsolutePath(rawPath)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid directory path"))

        if (!useRoot) {
            return@withContext listDirectoryStandard(normalized)
        }

        val quoted = RootShellSanitizer.shellQuote(normalized)
        // Use -laL-safe listing: `ls -la <dir>` works consistently across Android toybox & busybox.
        val result = executeRootCommand("ls -la $quoted")
        if (!result.success) {
            // Fallback to standard Java File listing if root failed on a user-readable folder
            val fallback = listDirectoryStandard(normalized)
            if (fallback.isSuccess) return@withContext fallback
            return@withContext Result.failure(IllegalStateException(result.message))
        }
        Result.success(RootShellSanitizer.parseLsOutput(result.output, normalized))
    }

    private fun listDirectoryStandard(normalizedPath: String): Result<List<RootFileEntry>> {
        val dir = File(normalizedPath)
        if (!dir.exists()) {
            return Result.failure(IllegalStateException("Directory does not exist: $normalizedPath"))
        }
        if (!dir.isDirectory) {
            return Result.failure(IllegalStateException("Not a directory: $normalizedPath"))
        }
        val children = dir.listFiles()
            ?: return Result.failure(IllegalStateException("Permission denied reading $normalizedPath"))

        val entries = children.map { child ->
            val perms = buildString {
                append(if (child.isDirectory) 'd' else '-')
                append(if (child.canRead()) 'r' else '-')
                append(if (child.canWrite()) 'w' else '-')
                append(if (child.canExecute()) 'x' else '-')
                append("------")
            }
            RootFileEntry(
                name = child.name,
                path = child.absolutePath,
                isDirectory = child.isDirectory,
                isSymlink = false,
                symlinkTarget = null,
                permissions = perms,
                octalMode = RootShellSanitizer.symbolicPermissionsToOctal(perms),
                owner = "app",
                group = "storage",
                sizeBytes = if (child.isDirectory) 0L else child.length().coerceAtLeast(0L),
                modifiedLabel = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                    .format(java.util.Date(child.lastModified())),
                isHidden = child.name.startsWith(".")
            )
        }.sortedWith(
            compareByDescending<RootFileEntry> { it.isDirectory }
                .thenBy { it.name.lowercase() }
        )
        return Result.success(entries)
    }

    suspend fun createDirectory(parentPath: String, folderName: String): RootOperationResult {
        val targetPath = RootShellSanitizer.joinPath(parentPath, folderName)
            ?: return RootOperationResult(false, "Invalid folder name or destination path")
        val quoted = RootShellSanitizer.shellQuote(targetPath)
        val result = executeRootCommand("mkdir -p $quoted")
        return if (result.success) {
            notifyMediaScanner(targetPath)
            RootOperationResult(true, "Created folder $folderName", result.output)
        } else {
            result
        }
    }

    suspend fun renameEntry(sourcePath: String, newName: String): RootOperationResult {
        val cleanSource = RootShellSanitizer.validateAbsolutePath(sourcePath)
            ?: return RootOperationResult(false, "Invalid source path")
        if (RootShellSanitizer.isProtectedSystemPath(cleanSource)) {
            return RootOperationResult(false, "Protected system path cannot be renamed")
        }
        val parent = RootShellSanitizer.parentPathOf(cleanSource)
        val cleanDest = RootShellSanitizer.joinPath(parent, newName)
            ?: return RootOperationResult(false, "Enter a valid name without slashes")
        if (cleanDest == cleanSource) {
            return RootOperationResult(false, "New name is identical to the current name")
        }
        val srcQ = RootShellSanitizer.shellQuote(cleanSource)
        val dstQ = RootShellSanitizer.shellQuote(cleanDest)
        val result = executeRootCommand("mv -f $srcQ $dstQ")
        return if (result.success) {
            notifyMediaScanner(cleanDest)
            RootOperationResult(true, "Renamed to $newName", result.output)
        } else {
            result
        }
    }

    suspend fun copyEntry(sourcePath: String, destinationDir: String): RootOperationResult {
        val cleanSource = RootShellSanitizer.validateAbsolutePath(sourcePath)
            ?: return RootOperationResult(false, "Invalid source path")
        val cleanDestDir = RootShellSanitizer.validateAbsolutePath(destinationDir)
            ?: return RootOperationResult(false, "Invalid destination folder")
        val entryName = cleanSource.substringAfterLast('/')
        val existingNames = listDirectory(cleanDestDir, useRoot = true)
            .getOrDefault(emptyList())
            .map { it.name }
            .toSet()
        val uniqueName = RootShellSanitizer.resolveUniqueFileName(entryName, existingNames)
        val targetPath = RootShellSanitizer.joinPath(cleanDestDir, uniqueName)
            ?: return RootOperationResult(false, "Invalid destination path")

        val dirQ = RootShellSanitizer.shellQuote(cleanDestDir)
        val srcQ = RootShellSanitizer.shellQuote(cleanSource)
        val dstQ = RootShellSanitizer.shellQuote(targetPath)
        val result = executeRootCommand("mkdir -p $dirQ && cp -rp $srcQ $dstQ")
        return if (result.success) {
            notifyMediaScanner(targetPath)
            RootOperationResult(true, "Copied $uniqueName", result.output)
        } else {
            result
        }
    }

    suspend fun moveEntry(sourcePath: String, destinationDir: String): RootOperationResult {
        val cleanSource = RootShellSanitizer.validateAbsolutePath(sourcePath)
            ?: return RootOperationResult(false, "Invalid source path")
        if (RootShellSanitizer.isProtectedSystemPath(cleanSource)) {
            return RootOperationResult(false, "Protected system path cannot be moved")
        }
        val cleanDestDir = RootShellSanitizer.validateAbsolutePath(destinationDir)
            ?: return RootOperationResult(false, "Invalid destination folder")
        val entryName = cleanSource.substringAfterLast('/')
        if (RootShellSanitizer.parentPathOf(cleanSource) == cleanDestDir) {
            return RootOperationResult(false, "Already in this folder")
        }
        val existingNames = listDirectory(cleanDestDir, useRoot = true)
            .getOrDefault(emptyList())
            .map { it.name }
            .toSet()
        val uniqueName = RootShellSanitizer.resolveUniqueFileName(entryName, existingNames)
        val targetPath = RootShellSanitizer.joinPath(cleanDestDir, uniqueName)
            ?: return RootOperationResult(false, "Invalid destination path")

        val dirQ = RootShellSanitizer.shellQuote(cleanDestDir)
        val srcQ = RootShellSanitizer.shellQuote(cleanSource)
        val dstQ = RootShellSanitizer.shellQuote(targetPath)
        val result = executeRootCommand("mkdir -p $dirQ && mv -f $srcQ $dstQ")
        return if (result.success) {
            notifyMediaScanner(targetPath)
            RootOperationResult(true, "Moved $uniqueName", result.output)
        } else {
            result
        }
    }

    suspend fun deleteEntry(targetPath: String): RootOperationResult {
        val cleanTarget = RootShellSanitizer.validateAbsolutePath(targetPath)
            ?: return RootOperationResult(false, "Invalid path")
        if (RootShellSanitizer.isProtectedSystemPath(cleanTarget)) {
            return RootOperationResult(false, "Protected system path cannot be deleted")
        }
        val targetQ = RootShellSanitizer.shellQuote(cleanTarget)
        val result = executeRootCommand("rm -rf $targetQ")
        return if (result.success) {
            notifyMediaScanner(RootShellSanitizer.parentPathOf(cleanTarget))
            RootOperationResult(true, "Deleted ${cleanTarget.substringAfterLast('/')}", result.output)
        } else {
            result
        }
    }

    suspend fun chmodEntry(targetPath: String, rawOctalMode: String): RootOperationResult {
        val cleanTarget = RootShellSanitizer.validateAbsolutePath(targetPath)
            ?: return RootOperationResult(false, "Invalid path")
        val cleanMode = RootShellSanitizer.validateChmodMode(rawOctalMode)
            ?: return RootOperationResult(false, "Invalid octal permission mode (use 0000–0777)")
        val targetQ = RootShellSanitizer.shellQuote(cleanTarget)
        val result = executeRootCommand("chmod $cleanMode $targetQ")
        return if (result.success) {
            RootOperationResult(true, "Permissions updated to $cleanMode", result.output)
        } else {
            result
        }
    }

    suspend fun readEntryDetails(targetPath: String): RootOperationResult {
        val cleanTarget = RootShellSanitizer.validateAbsolutePath(targetPath)
            ?: return RootOperationResult(false, "Invalid path")
        val targetQ = RootShellSanitizer.shellQuote(cleanTarget)
        return executeRootCommand("stat $targetQ 2>/dev/null || ls -laZ $targetQ")
    }

    // -------------------------------------------------------------------------
    // MediaStore Root Bridge (accelerates Gallery & Collections File Operations)
    // -------------------------------------------------------------------------

    fun resolveMediaStoreAbsolutePath(photo: PhotoItem): String? {
        if (photo.source != PhotoSource.MEDIA_STORE_CAMERA) return null
        val fromCursor = runCatching {
            context.contentResolver.query(
                photo.uri,
                arrayOf(MediaStore.MediaColumns.DATA),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()

        if (!fromCursor.isNullOrBlank()) {
            val validated = RootShellSanitizer.validateAbsolutePath(fromCursor)
            if (validated != null) return validated
        }

        val folderAbs = resolvePrimaryExternalFolderAbsolutePath(photo.folderPath) ?: return null
        return RootShellSanitizer.joinPath(folderAbs, photo.displayName)
    }

    fun resolvePrimaryExternalFolderAbsolutePath(relativeFolderPath: String): String? {
        val cleanedRel = relativeFolderPath.trim().trim('/')
        if (cleanedRel.isEmpty()) return null
        val rootPath = runCatching {
            Environment.getExternalStorageDirectory().absolutePath
        }.getOrDefault(DEFAULT_START_PATH)
        return RootShellSanitizer.validateAbsolutePath("$rootPath/$cleanedRel")
    }

    suspend fun copyPhotoAsRoot(
        photo: PhotoItem,
        destinationFolderPath: String
    ): String? {
        val sourcePath = resolveMediaStoreAbsolutePath(photo) ?: return null
        val normalizedRel = CameraFolderScanner
            .normalizeDestinationRelativePath(destinationFolderPath, photo.isVideo)
            .trimEnd('/')
        val destDir = resolvePrimaryExternalFolderAbsolutePath(normalizedRel) ?: return null
        val existingNames = listDirectory(destDir, useRoot = true)
            .getOrDefault(emptyList())
            .map { it.name }
            .toSet()
        val uniqueName = RootShellSanitizer.resolveUniqueFileName(photo.displayName, existingNames)
        val destPath = RootShellSanitizer.joinPath(destDir, uniqueName) ?: return null

        val dirQ = RootShellSanitizer.shellQuote(destDir)
        val srcQ = RootShellSanitizer.shellQuote(sourcePath)
        val dstQ = RootShellSanitizer.shellQuote(destPath)
        val res = executeRootCommand("mkdir -p $dirQ && cp -p $srcQ $dstQ")
        if (!res.success) return null
        notifyMediaScanner(destPath)
        return destPath
    }

    suspend fun movePhotoAsRoot(
        photo: PhotoItem,
        destinationFolderPath: String
    ): String? {
        val sourcePath = resolveMediaStoreAbsolutePath(photo) ?: return null
        if (RootShellSanitizer.isProtectedSystemPath(sourcePath)) return null
        val normalizedRel = CameraFolderScanner
            .normalizeDestinationRelativePath(destinationFolderPath, photo.isVideo)
            .trimEnd('/')
        val destDir = resolvePrimaryExternalFolderAbsolutePath(normalizedRel) ?: return null
        val existingNames = listDirectory(destDir, useRoot = true)
            .getOrDefault(emptyList())
            .map { it.name }
            .toSet()
        val uniqueName = RootShellSanitizer.resolveUniqueFileName(photo.displayName, existingNames)
        val destPath = RootShellSanitizer.joinPath(destDir, uniqueName) ?: return null

        val dirQ = RootShellSanitizer.shellQuote(destDir)
        val srcQ = RootShellSanitizer.shellQuote(sourcePath)
        val dstQ = RootShellSanitizer.shellQuote(destPath)
        val res = executeRootCommand("mkdir -p $dirQ && mv -f $srcQ $dstQ")
        if (!res.success) return null

        // Remove stale MediaStore row if possible and index the moved destination file
        runCatching { context.contentResolver.delete(photo.uri, null, null) }
        notifyMediaScanner(sourcePath)
        notifyMediaScanner(destPath)
        return destPath
    }

    suspend fun deletePhotoAsRoot(photo: PhotoItem): Boolean {
        val sourcePath = resolveMediaStoreAbsolutePath(photo) ?: return false
        if (RootShellSanitizer.isProtectedSystemPath(sourcePath)) return false
        val srcQ = RootShellSanitizer.shellQuote(sourcePath)
        val res = executeRootCommand("rm -f $srcQ")
        if (!res.success) return false
        runCatching { context.contentResolver.delete(photo.uri, null, null) }
        notifyMediaScanner(sourcePath)
        return true
    }

    suspend fun renameFolderAsRoot(
        oldRelativeFolderPath: String,
        newRelativeFolderPath: String
    ): Boolean {
        val oldAbs = resolvePrimaryExternalFolderAbsolutePath(oldRelativeFolderPath) ?: return false
        val newAbs = resolvePrimaryExternalFolderAbsolutePath(newRelativeFolderPath) ?: return false
        if (oldAbs == newAbs) return false
        if (RootShellSanitizer.isProtectedSystemPath(oldAbs) || RootShellSanitizer.isProtectedSystemPath(newAbs)) {
            return false
        }
        val parentNew = RootShellSanitizer.parentPathOf(newAbs)
        val parentQ = RootShellSanitizer.shellQuote(parentNew)
        val oldQ = RootShellSanitizer.shellQuote(oldAbs)
        val newQ = RootShellSanitizer.shellQuote(newAbs)
        // Only perform atomic rename if source directory exists and target directory does not exist yet
        val res = executeRootCommand(
            "test -d $oldQ && test ! -e $newQ && mkdir -p $parentQ && mv -f $oldQ $newQ"
        )
        if (!res.success) return false
        notifyMediaScanner(oldAbs)
        notifyMediaScanner(newAbs)
        return true
    }

    private fun notifyMediaScanner(path: String) {
        runCatching {
            MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
        }
    }
}
