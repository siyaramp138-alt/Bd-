package com.example.data

import android.content.Context
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale

data class MasterImportParty(
    val docId: String?,
    val name: String,
    val city: String = "",
    val mobile: String = "",
    val gstOrAddress: String = "",
    val transportName: String = "",
    val partyType: PartyType = PartyType.CUSTOMER
)

object MasterPartyListImporter {
    const val BUNDLED_ASSET_NAME = "bd_ent_party_list.txt"
    const val BUNDLED_PARTY_COUNT_HINT = 5571

    private val serialPipeEntrySplitRegex = Regex("""(?m)^(?=\d+\s*\|)""")
    private val serialPipeLineRegex = Regex("""^(\d+)\s*\|\s*(.+)$""", RegexOption.DOT_MATCHES_ALL)
    private val tallyControlTokenRegex = Regex("""_x[0-9a-fA-F]{4}_""")
    private val controlCharRegex = Regex("""[\u0000-\u001F\u007F]+""")
    private val multiSpaceRegex = Regex("""\s+""")

    fun loadBundledMasterParties(context: Context): List<MasterImportParty> {
        val text = context.assets.open(BUNDLED_ASSET_NAME).use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        }
        return parsePartyListText(text, useDeterministicIds = true)
    }

    fun loadPartiesFromUri(context: Context, uri: Uri): List<MasterImportParty> {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        } ?: throw IllegalArgumentException("Could not read selected party file.")
        return parsePartyListText(text, useDeterministicIds = false)
    }

    fun parsePartyListText(
        rawText: String,
        useDeterministicIds: Boolean
    ): List<MasterImportParty> {
        val normalized = rawText
            .trimStart('\uFEFF')
            .replace("\r\n", "\n")
            .replace('\r', '\n')

        val isPipeSerialFormat = normalized.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(8)
            .count { serialPipeLineRegex.matches(it) } >= 2

        return if (isPipeSerialFormat) {
            parsePipeSerialFormat(normalized, useDeterministicIds)
        } else {
            parseDelimitedOrPlainFormat(normalized, useDeterministicIds)
        }
    }

    private fun parsePipeSerialFormat(
        text: String,
        useDeterministicIds: Boolean
    ): List<MasterImportParty> {
        val records = serialPipeEntrySplitRegex.split(text)
        val seenKeys = HashSet<String>(6000)
        val result = ArrayList<MasterImportParty>(6000)
        var serialIndex = 0

        for (rawRecord in records) {
            val trimmed = rawRecord.trim()
            if (trimmed.isEmpty()) continue
            val match = serialPipeLineRegex.matchEntire(trimmed) ?: continue
            val rawName = match.groupValues[2]
            val cleanName = sanitizeText(rawName, 120)
            if (cleanName.isBlank()) continue
            if (isHeaderName(cleanName)) continue

            val dedupeKey = normalizePriceListKey(cleanName)
            if (dedupeKey.isBlank() || !seenKeys.add(dedupeKey)) continue

            val detectedCity = PartyCityResolver.detectCity(
                address = "",
                partyName = cleanName,
                transportName = ""
            ).take(60)

            serialIndex += 1
            val docId = if (useDeterministicIds) {
                String.format(Locale.US, "pty_%04d", serialIndex)
            } else {
                null
            }

            result.add(
                MasterImportParty(
                    docId = docId,
                    name = cleanName,
                    city = detectedCity,
                    mobile = "",
                    gstOrAddress = "",
                    transportName = "",
                    partyType = PartyType.CUSTOMER
                )
            )
        }
        return result
    }

    private fun parseDelimitedOrPlainFormat(
        text: String,
        useDeterministicIds: Boolean
    ): List<MasterImportParty> {
        val seenKeys = HashSet<String>(2048)
        val result = ArrayList<MasterImportParty>(2048)
        var serialIndex = 0

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val cols = splitColumns(line)
            if (cols.isEmpty()) continue

            val firstCol = cols[0].trim()
            val firstIsSerial = firstCol.isNotEmpty() && firstCol.all { it.isDigit() }
            val startIdx = if (firstIsSerial && cols.size >= 2) 1 else 0

            val rawName = cols.getOrNull(startIdx).orEmpty()
            val cleanName = sanitizeText(rawName, 120)
            if (cleanName.isBlank() || isHeaderName(cleanName)) continue

            val dedupeKey = normalizePriceListKey(cleanName)
            if (dedupeKey.isBlank() || !seenKeys.add(dedupeKey)) continue

            val rawCity = sanitizeText(cols.getOrNull(startIdx + 1).orEmpty(), 60)
            val rawMobile = sanitizeText(cols.getOrNull(startIdx + 2).orEmpty(), 20)
            val rawAddress = sanitizeText(cols.getOrNull(startIdx + 3).orEmpty(), 300)
            val rawTransport = sanitizeText(cols.getOrNull(startIdx + 4).orEmpty(), 120)

            val resolvedCity = PartyCityResolver.normalizeCity(rawCity).ifBlank {
                PartyCityResolver.detectCity(
                    address = rawAddress,
                    partyName = cleanName,
                    transportName = rawTransport
                )
            }.take(60)

            serialIndex += 1
            val docId = if (useDeterministicIds) {
                String.format(Locale.US, "pty_%04d", serialIndex)
            } else {
                null
            }

            result.add(
                MasterImportParty(
                    docId = docId,
                    name = cleanName,
                    city = resolvedCity,
                    mobile = rawMobile,
                    gstOrAddress = rawAddress,
                    transportName = rawTransport,
                    partyType = PartyType.CUSTOMER
                )
            )
        }
        return result
    }

    private fun splitColumns(line: String): List<String> {
        if ('|' in line) return line.split('|')
        if ('\t' in line) return line.split('\t')
        if (',' in line) return parseCsvLine(line)
        return listOf(line)
    }

    private fun parseCsvLine(line: String): List<String> {
        val cols = ArrayList<String>(6)
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i += 1
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    cols.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i += 1
        }
        cols.add(current.toString())
        return cols
    }

    private fun isHeaderName(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return lower == "party name" ||
            lower == "name of party" ||
            lower == "ledger name" ||
            lower == "customer name" ||
            lower == "party" ||
            lower == "name"
    }

    private fun sanitizeText(raw: String, maxLen: Int): String {
        return raw
            .replace(tallyControlTokenRegex, " ")
            .replace(controlCharRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()
            .take(maxLen)
    }
}
