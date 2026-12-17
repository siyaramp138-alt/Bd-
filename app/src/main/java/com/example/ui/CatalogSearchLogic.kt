package com.example.ui

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class CatalogSortMode {
    NAME_ASC,
    NAME_DESC,
    DATE_DESC,
    DATE_ASC,
    SIZE_ASC,
    SIZE_DESC
}

enum class CatalogDateRange {
    ALL,
    TODAY,
    LAST_7_DAYS,
    THIS_MONTH,
    CUSTOM_DAY
}

data class CatalogFilterState(
    val query: String = "",
    val sortMode: CatalogSortMode = CatalogSortMode.NAME_ASC,
    val dateRange: CatalogDateRange = CatalogDateRange.ALL,
    val customDateMillis: Long? = null,
    val sizeQuery: String = ""
) {
    val hasActiveFilter: Boolean
        get() = query.isNotBlank() || sizeQuery.isNotBlank() || dateRange != CatalogDateRange.ALL

    val hasAnyCustomState: Boolean
        get() = hasActiveFilter || sortMode != CatalogSortMode.NAME_ASC
}

object CatalogFilterEngine {

    private val dateTimeFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH)
    private val shortDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    private val numericDateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH)
    private val dashDateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.ENGLISH)

    private val dimensionPairRegex = Regex(
        """\b(\d+(?:\.\d+)?)\s*[xX×*]\s*(\d+(?:\.\d+)?)(?:\s*(mm|cm|m|in|inch|ft|"))?\b""",
        RegexOption.IGNORE_CASE
    )
    private val fractionInchRegex = Regex(
        """\b(\d+)\s*/\s*(\d+)\s*(?:"|in|inch|inches)\b""",
        RegexOption.IGNORE_CASE
    )
    private val measuredUnitRegex = Regex(
        """\b(\d+(?:\.\d+)?)\s*(mm|cm|mtr|meter|m|inch|inches|in|ft|feet|gm|g|gram|kg|ml|ltr|litre|liter|l|oz|pcs|pc|no|gauge|")\b""",
        RegexOption.IGNORE_CASE
    )
    private val apparelSizeRegex = Regex(
        """\b(XXXL|XXL|XL|XS|SMALL|MEDIUM|LARGE)\b""",
        RegexOption.IGNORE_CASE
    )
    private val numberPrefixSizeRegex = Regex(
        """\b(?:no\.?|size|#)\s*(\d+(?:\.\d+)?)\b""",
        RegexOption.IGNORE_CASE
    )

    fun formatDateTime(millis: Long?): String {
        if (millis == null || millis <= 0L) return ""
        return synchronized(dateTimeFormat) { dateTimeFormat.format(Date(millis)) }
    }

    fun formatShortDate(millis: Long?): String {
        if (millis == null || millis <= 0L) return ""
        return synchronized(shortDateFormat) { shortDateFormat.format(Date(millis)) }
    }

    private fun compactText(raw: String): String =
        raw.lowercase(Locale.ROOT).replace(Regex("""[\s\-_]+"""), "")

    fun extractSizeTokens(fields: List<String>, unit: String = ""): List<String> {
        val found = LinkedHashSet<String>()
        val joined = fields.joinToString(" ")
        for (match in dimensionPairRegex.findAll(joined)) {
            found.add(match.value.trim().replace(Regex("""\s+"""), ""))
        }
        for (match in fractionInchRegex.findAll(joined)) {
            found.add(match.value.trim().replace(Regex("""\s+"""), ""))
        }
        for (match in measuredUnitRegex.findAll(joined)) {
            val num = match.groupValues[1]
            val u = match.groupValues[2].lowercase(Locale.ROOT)
            found.add("$num$u")
        }
        for (match in numberPrefixSizeRegex.findAll(joined)) {
            found.add("No.${match.groupValues[1]}")
        }
        for (match in apparelSizeRegex.findAll(joined)) {
            found.add(match.groupValues[1].uppercase(Locale.ROOT))
        }
        val cleanUnit = unit.trim()
        if (cleanUnit.isNotEmpty() && found.isEmpty()) {
            found.add(cleanUnit)
        }
        return found.toList()
    }

    fun collectCatalogSizeChips(itemFieldsWithUnit: List<Pair<List<String>, String>>): List<String> {
        val counts = LinkedHashMap<String, Int>()
        val display = LinkedHashMap<String, String>()
        for ((fields, unit) in itemFieldsWithUnit) {
            val tokens = extractSizeTokens(fields, unit)
            for (tok in tokens) {
                val key = tok.lowercase(Locale.ROOT)
                counts[key] = (counts[key] ?: 0) + 1
                if (!display.containsKey(key)) display[key] = tok
            }
            val cleanUnit = unit.trim()
            if (cleanUnit.isNotEmpty()) {
                val uKey = cleanUnit.lowercase(Locale.ROOT)
                counts[uKey] = (counts[uKey] ?: 0) + 1
                if (!display.containsKey(uKey)) display[uKey] = cleanUnit
            }
        }
        return counts.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenBy { sizeSortWeight(listOf(display[it.key].orEmpty()), "") }
                    .thenBy { it.key }
            )
            .take(18)
            .mapNotNull { display[it.key] }
    }

    fun sizeSortWeight(fields: List<String>, unit: String = ""): Double {
        val joined = fields.joinToString(" ")
        fractionInchRegex.find(joined)?.let { m ->
            val num = m.groupValues[1].toDoubleOrNull() ?: 0.0
            val den = m.groupValues[2].toDoubleOrNull() ?: 1.0
            if (den > 0.0) return (num / den) * 25.4
        }
        dimensionPairRegex.find(joined)?.let { m ->
            val a = m.groupValues[1].toDoubleOrNull() ?: 0.0
            val b = m.groupValues[2].toDoubleOrNull() ?: 0.0
            val mult = unitFactor(m.groupValues[3])
            if (a > 0.0 && b > 0.0) return a * b * mult
        }
        measuredUnitRegex.find(joined)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: 0.0
            return v * unitFactor(m.groupValues[2])
        }
        numberPrefixSizeRegex.find(joined)?.let { m ->
            m.groupValues[1].toDoubleOrNull()?.let { return it }
        }
        apparelSizeRegex.find(joined)?.let { m ->
            return when (m.groupValues[1].uppercase(Locale.ROOT)) {
                "XS" -> 1.0
                "SMALL" -> 2.0
                "MEDIUM" -> 3.0
                "LARGE" -> 4.0
                "XL" -> 5.0
                "XXL" -> 6.0
                "XXXL" -> 7.0
                else -> 50.0
            }
        }
        Regex("""\b(\d+(?:\.\d+)?)\b""").find(joined)?.groupValues?.get(1)?.toDoubleOrNull()?.let {
            return it
        }
        return if (unit.isNotBlank()) 1_000_000.0 + unit.lowercase(Locale.ROOT).hashCode().and(0xFFFF) else Double.MAX_VALUE
    }

    private fun unitFactor(rawUnit: String): Double = when (rawUnit.lowercase(Locale.ROOT)) {
        "mm" -> 1.0
        "cm" -> 10.0
        "in", "inch", "inches", "\"" -> 25.4
        "ft", "feet" -> 304.8
        "m", "mtr", "meter" -> 1000.0
        "g", "gm", "gram" -> 1.0
        "kg" -> 1000.0
        "ml" -> 1.0
        "l", "ltr", "litre", "liter" -> 1000.0
        "oz" -> 28.35
        else -> 1.0
    }

    fun matchesQuery(
        query: String,
        fields: List<String>,
        timestampMillis: Long?
    ): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        val lower = trimmed.lowercase(Locale.ROOT)
        val compactQ = compactText(trimmed)

        if (fields.any { it.lowercase(Locale.ROOT).contains(lower) }) return true
        if (compactQ.length >= 2 && fields.any { compactText(it).contains(compactQ) }) return true

        if (timestampMillis != null && timestampMillis > 0L) {
            val d = Date(timestampMillis)
            val dateCandidates = listOf(
                synchronized(dateTimeFormat) { dateTimeFormat.format(d) },
                synchronized(shortDateFormat) { shortDateFormat.format(d) },
                synchronized(numericDateFormat) { numericDateFormat.format(d) },
                synchronized(dashDateFormat) { dashDateFormat.format(d) }
            )
            if (dateCandidates.any { it.lowercase(Locale.ROOT).contains(lower) }) return true
        }
        return false
    }

    fun matchesSize(sizeQuery: String, fields: List<String>, unit: String): Boolean {
        val trimmed = sizeQuery.trim()
        if (trimmed.isEmpty()) return true
        val lower = trimmed.lowercase(Locale.ROOT)
        val compactQ = compactText(trimmed)
        if (unit.lowercase(Locale.ROOT).contains(lower)) return true
        if (fields.any { it.lowercase(Locale.ROOT).contains(lower) }) return true
        if (compactQ.isNotEmpty() && fields.any { compactText(it).contains(compactQ) }) return true
        return extractSizeTokens(fields, unit).any {
            it.lowercase(Locale.ROOT).contains(lower) || compactText(it).contains(compactQ)
        }
    }

    fun matchesDateRange(
        timestampMillis: Long?,
        range: CatalogDateRange,
        customUtcDateMillis: Long?
    ): Boolean {
        if (range == CatalogDateRange.ALL) return true
        val ts = timestampMillis ?: return false
        if (ts <= 0L) return false

        val now = Calendar.getInstance()
        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        return when (range) {
            CatalogDateRange.ALL -> true
            CatalogDateRange.TODAY -> ts >= startOfToday
            CatalogDateRange.LAST_7_DAYS -> ts >= (startOfToday - 6L * 24L * 60L * 60L * 1000L)
            CatalogDateRange.THIS_MONTH -> {
                val itemCal = Calendar.getInstance().apply { timeInMillis = ts }
                itemCal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                    itemCal.get(Calendar.MONTH) == now.get(Calendar.MONTH)
            }
            CatalogDateRange.CUSTOM_DAY -> {
                val pickedUtc = customUtcDateMillis ?: return true
                val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                    timeInMillis = pickedUtc
                }
                val targetStart = Calendar.getInstance().apply {
                    set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                    set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                    set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val targetEnd = targetStart + 24L * 60L * 60L * 1000L
                ts in targetStart until targetEnd
            }
        }
    }

    fun <T> sortItems(
        items: List<T>,
        sortMode: CatalogSortMode,
        nameOf: (T) -> String,
        timestampOf: (T) -> Long,
        sizeWeightOf: (T) -> Double
    ): List<T> = when (sortMode) {
        CatalogSortMode.NAME_ASC -> items.sortedBy { nameOf(it).lowercase(Locale.ROOT) }
        CatalogSortMode.NAME_DESC -> items.sortedByDescending { nameOf(it).lowercase(Locale.ROOT) }
        CatalogSortMode.DATE_DESC -> items.sortedWith(
            compareByDescending<T> { timestampOf(it) }.thenBy { nameOf(it).lowercase(Locale.ROOT) }
        )
        CatalogSortMode.DATE_ASC -> items.sortedWith(
            compareBy<T> { val t = timestampOf(it); if (t <= 0L) Long.MAX_VALUE else t }
                .thenBy { nameOf(it).lowercase(Locale.ROOT) }
        )
        CatalogSortMode.SIZE_ASC -> items.sortedWith(
            compareBy<T> { sizeWeightOf(it) }.thenBy { nameOf(it).lowercase(Locale.ROOT) }
        )
        CatalogSortMode.SIZE_DESC -> items.sortedWith(
            compareBy<T> { sizeWeightOf(it) == Double.MAX_VALUE }
                .thenByDescending { val w = sizeWeightOf(it); if (w == Double.MAX_VALUE) -1.0 else w }
                .thenBy { nameOf(it).lowercase(Locale.ROOT) }
        )
    }

    fun <T> sortGroupBuckets(
        buckets: List<Pair<String, List<T>>>,
        sortMode: CatalogSortMode,
        groupRank: (String) -> Int,
        timestampOf: (T) -> Long
    ): List<Pair<String, List<T>>> = when (sortMode) {
        CatalogSortMode.NAME_ASC -> buckets.sortedWith(
            compareBy<Pair<String, List<T>>> { groupRank(it.first) }
                .thenBy { it.first.lowercase(Locale.ROOT) }
        )
        CatalogSortMode.NAME_DESC -> buckets.sortedWith(
            compareBy<Pair<String, List<T>>> { groupRank(it.first) }
                .thenByDescending { it.first.lowercase(Locale.ROOT) }
        )
        CatalogSortMode.DATE_DESC -> buckets.sortedWith(
            compareBy<Pair<String, List<T>>> { groupRank(it.first) }
                .thenByDescending { (_, list) ->
                    list.maxOfOrNull { timestampOf(it) } ?: 0L
                }
                .thenBy { it.first.lowercase(Locale.ROOT) }
        )
        CatalogSortMode.DATE_ASC -> buckets.sortedWith(
            compareBy<Pair<String, List<T>>> { groupRank(it.first) }
                .thenBy { (_, list) ->
                    val oldest = list.map { timestampOf(it) }.filter { it > 0L }.minOrNull()
                    oldest ?: Long.MAX_VALUE
                }
                .thenBy { it.first.lowercase(Locale.ROOT) }
        )
        CatalogSortMode.SIZE_ASC -> buckets.sortedWith(
            compareBy<Pair<String, List<T>>> { groupRank(it.first) }
                .thenBy { it.second.size }
                .thenBy { it.first.lowercase(Locale.ROOT) }
        )
        CatalogSortMode.SIZE_DESC -> buckets.sortedWith(
            compareBy<Pair<String, List<T>>> { groupRank(it.first) }
                .thenByDescending { it.second.size }
                .thenBy { it.first.lowercase(Locale.ROOT) }
        )
    }
}
