package com.example.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Pure-Kotlin chronological folder ordering and path helpers for Collections.
 *
 * Ordering rules:
 * 1. Camera folder (`DCIM/Camera`) is always placed first.
 * 2. Folders that have timestamps (either parsed from date/year patterns in their name
 *    such as "Photos from 2026" / "2025-08-14 Trip" OR from their newest media item)
 *    are organized strictly from newest to oldest.
 * 3. Untimestamped folders appear after timestamped folders, sorted alphabetically.
 */
object CollectionFolderSorter {

    data class ParsedNameTimestamp(
        val periodStartMillis: Long,
        val periodEndMillis: Long,
        val displayLabel: String
    )

    private val FULL_DATE_SEPARATED_REGEX = Regex(
        """(?<!\d)((?:19|20)\d{2})[-_.\s/](0?[1-9]|1[0-2])[-_.\s/](0?[1-9]|[12]\d|3[01])(?!\d)"""
    )
    private val COMPACT_DATE_REGEX = Regex(
        """(?<!\d)((?:19|20)\d{2})(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])(?!\d)"""
    )
    private val YEAR_MONTH_SEPARATED_REGEX = Regex(
        """(?<!\d)((?:19|20)\d{2})[-_.\s/](0?[1-9]|1[0-2])(?!\d)"""
    )
    private val MONTH_NAME_YEAR_REGEX = Regex(
        """\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s*[-_,.\s]\s*((?:19|20)\d{2})\b""",
        RegexOption.IGNORE_CASE
    )
    private val YEAR_ONLY_REGEX = Regex(
        """(?<!\d)((?:19|20)\d{2})(?!\d)"""
    )

    private val SHORT_MONTH_NAMES = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    fun parseNameTimestamp(folderName: String): ParsedNameTimestamp? {
        val trimmed = folderName.trim()
        if (trimmed.isEmpty()) return null

        FULL_DATE_SEPARATED_REGEX.find(trimmed)?.let { match ->
            val year = match.groupValues[1].toIntOrNull()
            val month = match.groupValues[2].toIntOrNull()
            val day = match.groupValues[3].toIntOrNull()
            if (year != null && month != null && day != null && isValidCalendarDate(year, month, day)) {
                return buildDayRange(year, month, day)
            }
        }

        COMPACT_DATE_REGEX.find(trimmed)?.let { match ->
            val year = match.groupValues[1].toIntOrNull()
            val month = match.groupValues[2].toIntOrNull()
            val day = match.groupValues[3].toIntOrNull()
            if (year != null && month != null && day != null && isValidCalendarDate(year, month, day)) {
                return buildDayRange(year, month, day)
            }
        }

        YEAR_MONTH_SEPARATED_REGEX.find(trimmed)?.let { match ->
            val year = match.groupValues[1].toIntOrNull()
            val month = match.groupValues[2].toIntOrNull()
            if (year != null && month != null && year in 1970..2099 && month in 1..12) {
                return buildMonthRange(year, month)
            }
        }

        MONTH_NAME_YEAR_REGEX.find(trimmed)?.let { match ->
            val month = parseMonthToken(match.groupValues[1])
            val year = match.groupValues[2].toIntOrNull()
            if (year != null && month != null && year in 1970..2099) {
                return buildMonthRange(year, month)
            }
        }

        YEAR_ONLY_REGEX.find(trimmed)?.let { match ->
            val year = match.groupValues[1].toIntOrNull()
            if (year != null && year in 1970..2099) {
                return buildYearRange(year)
            }
        }

        return null
    }

    /**
     * Resolves the effective timestamp used to sort a collection newest-to-oldest.
     *
     * When a folder name contains an explicit date/year (e.g., "Photos from 2024", "2025-08 Trip"),
     * if the folder's latest media timestamp falls inside that period we keep the exact media
     * timestamp for fine-grained ordering; otherwise (for example when files were unzipped/copied
     * recently with a 2026 file mtime), we anchor to the named period's end so older year/date
     * folders never jump ahead of newer folders.
     */
    fun effectiveTimestampMillis(folder: ScannedFolder): Long {
        val mediaTs = folder.lastModifiedMillis.coerceAtLeast(0L)
        val parsedName = parseNameTimestamp(folder.name)
        if (parsedName != null) {
            return if (mediaTs in parsedName.periodStartMillis..parsedName.periodEndMillis) {
                mediaTs
            } else {
                parsedName.periodEndMillis
            }
        }
        return mediaTs
    }

    fun hasTimestamp(folder: ScannedFolder): Boolean = effectiveTimestampMillis(folder) > 0L

    fun sortCollections(folders: List<ScannedFolder>): List<ScannedFolder> {
        if (folders.size <= 1) return folders
        return folders.sortedWith(
            compareByDescending<ScannedFolder> { it.isDefaultCameraRoot }
                .thenByDescending { hasTimestamp(it) }
                .thenByDescending { effectiveTimestampMillis(it) }
                .thenBy { it.name.lowercase(Locale.US) }
                .thenBy { it.path.lowercase(Locale.US) }
        )
    }

    /**
     * Applies a persisted user-defined folder order on top of the canonical Camera-first
     * timestamp order. Any newly discovered folders not yet present in [customOrder] are
     * appended after the pinned custom sequence in their canonical newest-to-oldest order.
     */
    fun applyCustomOrder(
        folders: List<ScannedFolder>,
        customOrder: List<String>
    ): List<ScannedFolder> {
        val defaultSorted = sortCollections(folders)
        if (customOrder.isEmpty() || defaultSorted.size <= 1) return defaultSorted

        val rankByPath = HashMap<String, Int>(customOrder.size * 2)
        customOrder.forEachIndexed { index, path ->
            if (path.isNotBlank() && !rankByPath.containsKey(path)) {
                rankByPath[path] = index
            }
        }
        if (rankByPath.isEmpty()) return defaultSorted

        val pinned = ArrayList<ScannedFolder>(defaultSorted.size)
        val unpinned = ArrayList<ScannedFolder>()
        for (folder in defaultSorted) {
            if (rankByPath.containsKey(folder.path)) {
                pinned += folder
            } else {
                unpinned += folder
            }
        }
        if (pinned.isEmpty()) return defaultSorted
        pinned.sortBy { rankByPath[it.path] ?: Int.MAX_VALUE }
        return pinned + unpinned
    }

    fun moveFolderInOrder(
        orderedPaths: List<String>,
        fromIndex: Int,
        toIndex: Int
    ): List<String> {
        if (orderedPaths.size <= 1) return orderedPaths
        if (fromIndex !in orderedPaths.indices || toIndex !in orderedPaths.indices || fromIndex == toIndex) {
            return orderedPaths
        }
        val mutable = orderedPaths.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        return mutable
    }

    /**
     * Builds the sibling destination path when renaming a folder in place,
     * e.g. `Pictures/Summer` + `Beach Trip` -> `Pictures/Beach Trip`.
     */
    fun buildSiblingRenamedPath(
        currentFolderPath: String,
        newFolderName: String,
        hasAnyVideo: Boolean
    ): String? {
        val sanitizedName = newFolderName
            .trim()
            .replace('/', ' ')
            .replace('\\', ' ')
            .replace(Regex("[^A-Za-z0-9._ -]"), "")
            .trim()
        if (sanitizedName.isEmpty() || sanitizedName == "." || sanitizedName == "..") {
            return null
        }
        val cleanedCurrent = currentFolderPath.trim().trim('/')
        val parent = if ('/' in cleanedCurrent) {
            cleanedCurrent.substringBeforeLast('/')
        } else {
            ""
        }
        val candidate = if (parent.isNotEmpty()) "$parent/$sanitizedName" else sanitizedName
        val normalized = MediaFolderPathUtils
            .normalizeDestinationRelativePath(candidate, isVideo = hasAnyVideo)
            .trimEnd('/')
        if (normalized.equals(cleanedCurrent, ignoreCase = true)) {
            return null
        }
        return normalized
    }

    private fun parseMonthToken(token: String): Int? = when (token.lowercase(Locale.US).take(3)) {
        "jan" -> 1
        "feb" -> 2
        "mar" -> 3
        "apr" -> 4
        "may" -> 5
        "jun" -> 6
        "jul" -> 7
        "aug" -> 8
        "sep" -> 9
        "oct" -> 10
        "nov" -> 11
        "dec" -> 12
        else -> null
    }

    private fun isValidCalendarDate(year: Int, month: Int, day: Int): Boolean {
        if (year !in 1970..2099 || month !in 1..12 || day < 1) return false
        val cal = utcCalendar(year, month, 1)
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return day <= maxDay
    }

    private fun buildDayRange(year: Int, month: Int, day: Int): ParsedNameTimestamp {
        val start = utcCalendar(year, month, day, 0, 0, 0, 0).timeInMillis
        val end = utcCalendar(year, month, day, 23, 59, 59, 999).timeInMillis
        val label = "${SHORT_MONTH_NAMES[month - 1]} $day, $year"
        return ParsedNameTimestamp(start, end, label)
    }

    private fun buildMonthRange(year: Int, month: Int): ParsedNameTimestamp {
        val startCal = utcCalendar(year, month, 1, 0, 0, 0, 0)
        val lastDay = startCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val endCal = utcCalendar(year, month, lastDay, 23, 59, 59, 999)
        val label = "${SHORT_MONTH_NAMES[month - 1]} $year"
        return ParsedNameTimestamp(startCal.timeInMillis, endCal.timeInMillis, label)
    }

    private fun buildYearRange(year: Int): ParsedNameTimestamp {
        val start = utcCalendar(year, 1, 1, 0, 0, 0, 0).timeInMillis
        val end = utcCalendar(year, 12, 31, 23, 59, 59, 999).timeInMillis
        return ParsedNameTimestamp(start, end, year.toString())
    }

    private fun utcCalendar(
        year: Int,
        month1Based: Int,
        day: Int,
        hour: Int = 0,
        minute: Int = 0,
        second: Int = 0,
        millis: Int = 0
    ): Calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
        clear()
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month1Based - 1)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, second)
        set(Calendar.MILLISECOND, millis)
    }
}
