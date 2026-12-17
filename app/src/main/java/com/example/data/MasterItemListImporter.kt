package com.example.data

import android.content.Context
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale

data class MasterImportItem(
    val docId: String?,
    val name: String,
    val sku: String,
    val unit: String,
    val category: String,
    val description: String = ""
)

data class BulkImportSummary(
    val totalParsed: Int,
    val newlyImported: Int,
    val skippedExisting: Int
)

object MasterItemListImporter {
    const val BUNDLED_ASSET_NAME = "bd_ent_item_list.tsv"
    const val BUNDLED_ITEM_COUNT_HINT = 1074
    const val CATALOG_VERSION = "v3_20261214"

    fun isLegacyRetiredProductId(productId: String): Boolean {
        val clean = productId.trim().lowercase(Locale.ROOT)
        return clean.startsWith("imp_") || clean.startsWith("master_v1_")
    }

    private val leadingCodeRegex = Regex("""^(\d{1,6})\s*\((.+)\)$""")
    private val controlCharRegex = Regex("""[\u0000-\u001F\u007F]+""")
    private val tallyControlTokenRegex = Regex("""_x[0-9a-fA-F]{4}_""")
    private val multiSpaceRegex = Regex("""\s+""")
    private val packSizeRegex = Regex(
        """(?i)\b(\d+(?:\.\d+)?\s*(?:kg|kgs|gm|gms|g|mg|ltr|ltrs|lt|l|ml|mm|cm|m|ft|inch|inches|in|pcs|pc|nos|no|pkt|pkts|oz|lb|lbs)|no\.?\s*\d+|\d+(?:\.\d+)?\s*[x×]\s*\d+(?:\.\d+)?(?:\s*(?:mm|cm|inch|in|ft))?)\b"""
    )

    fun loadBundledMasterItems(context: Context): List<MasterImportItem> {
        val text = context.assets.open(BUNDLED_ASSET_NAME).use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        }
        return parseItemListText(text, useDeterministicIds = true)
    }

    fun loadItemsFromUri(context: Context, uri: Uri): List<MasterImportItem> {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        } ?: throw IllegalArgumentException("Could not read selected file.")
        return parseItemListText(text, useDeterministicIds = false)
    }

    fun parseItemListText(
        rawText: String,
        useDeterministicIds: Boolean
    ): List<MasterImportItem> {
        val lines = rawText.lineSequence()
        val seenKeys = HashSet<String>(6000)
        val result = ArrayList<MasterImportItem>(6000)
        var serialIndex = 0

        for (rawLine in lines) {
            val cleanedLine = rawLine.trim('\r', '\n', '\uFEFF')
            if (cleanedLine.isBlank()) continue

            val parts = splitColumns(cleanedLine)
            if (parts.isEmpty()) continue

            // Skip header row
            val firstCol = parts.first().trim().lowercase(Locale.ROOT)
            val secondCol = parts.getOrNull(1)?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (
                firstCol.startsWith("sl") && (secondCol.contains("name") || secondCol.contains("item")) ||
                firstCol == "name" || firstCol == "item name" || firstCol == "name of item"
            ) {
                continue
            }

            val parsedRow = extractRowFields(parts) ?: continue
            val cleanName = sanitizeName(parsedRow.name)
            if (cleanName.isBlank()) continue

            val dedupeKey = normalizePriceListKey(cleanName)
            if (dedupeKey.isBlank() || !seenKeys.add(dedupeKey)) continue

            val cleanUnit = normalizeUnit(parsedRow.unit)
            val explicitGroup = sanitizeGroup(parsedRow.group)
            val explicitDescription = sanitizeDescription(parsedRow.description)
            val (extractedSku, innerNameForGroup) = extractSkuAndGroupSubject(cleanName)
            val resolvedCategory = explicitGroup.ifBlank { inferItemGroup(innerNameForGroup) }
            val resolvedDescription = explicitDescription

            serialIndex += 1
            val docId = if (useDeterministicIds) {
                String.format(Locale.US, "imp2_%04d", serialIndex)
            } else {
                null
            }

            result.add(
                MasterImportItem(
                    docId = docId,
                    name = cleanName,
                    sku = extractedSku,
                    unit = cleanUnit,
                    category = resolvedCategory,
                    description = resolvedDescription
                )
            )
        }
        return result
    }

    /**
     * Generates a clean, item-wise specification description based on the item's
     * name, detected product type/form, pack/size dimensions, brand/group, SKU, and billing unit.
     */
    fun generateItemDescription(
        name: String,
        category: String = "",
        subGroup: String = "",
        sku: String = "",
        unit: String = "Pcs"
    ): String {
        val cleanName = sanitizeName(name)
        if (cleanName.isBlank()) return ""
        val (parsedSku, innerSubject) = extractSkuAndGroupSubject(cleanName)
        val effectiveSku = sku.trim().ifBlank { parsedSku }
        val subject = innerSubject.ifBlank { cleanName }
        val lower = subject.lowercase(Locale.ROOT)
        val effectiveGroup = category.trim().ifBlank { inferItemGroup(subject) }

        val segments = ArrayList<String>(6)

        // 1. Product Type / Usage Classification
        val typeLabel = inferProductTypeLabel(lower)
        if (typeLabel.isNotBlank()) {
            segments.add(typeLabel)
        }

        // 2. Variant / Form tags (Concentrate, Liquid, Powder, Water/Oil Soluble, Eggless, etc.)
        val variantTags = buildList {
            if (Regex("""(?i)\(\s*c\s*\)|\bconc(?:entrate|entrated)?\b""").containsMatchIn(subject)) add("Concentrate")
            if (Regex("""(?i)\(\s*l\s*\)|\bliquid\b""").containsMatchIn(subject)) add("Liquid")
            if (Regex("""(?i)\bpowder\b|\bpwd\b""").containsMatchIn(subject)) add("Powder")
            if (Regex("""(?i)\bw\.?s\.?\b|water\s+soluble""").containsMatchIn(subject)) add("Water Soluble")
            if (Regex("""(?i)\bo\.?s\.?\b|oil\s+soluble""").containsMatchIn(subject)) add("Oil Soluble")
            if (lower.contains("gel ")) add("Gel")
            if (lower.contains("eggless")) add("Eggless")
            if (lower.contains("sugar free") || lower.contains("sugarfree")) add("Sugar Free")
        }.distinct()
        if (variantTags.isNotEmpty()) {
            segments.add("Form: ${variantTags.joinToString(", ")}")
        }

        // 3. Pack / Size / Dimension tokens extracted from the item name
        val detectedSizes = packSizeRegex.findAll(subject)
            .map { it.value.replace(multiSpaceRegex, " ").trim() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(3)
            .toList()
        if (detectedSizes.isNotEmpty()) {
            segments.add("Pack/Size: ${detectedSizes.joinToString(" / ")}")
        }

        // 4. Brand / Item Group & Sub Group
        if (effectiveGroup.isNotBlank() && !effectiveGroup.equals("General", ignoreCase = true)) {
            if (subGroup.isNotBlank()) {
                segments.add("Group: $effectiveGroup › ${subGroup.trim()}")
            } else {
                segments.add("Group: $effectiveGroup")
            }
        } else if (subGroup.isNotBlank()) {
            segments.add("Sub Group: ${subGroup.trim()}")
        }

        // 5. Item Code / SKU
        if (effectiveSku.isNotBlank()) {
            segments.add("Code: $effectiveSku")
        }

        // 6. Billing Unit
        val cleanUnit = normalizeUnit(unit)
        segments.add("Unit: $cleanUnit")

        return segments.joinToString(" • ").take(500)
    }

    private fun inferProductTypeLabel(lower: String): String = when {
        lower.contains("essence") || lower.contains("flavour") || lower.contains("flavor") || lower.contains("emulsion") || lower.contains("extract") ->
            "Flavour & Essence"
        lower.contains("compound") || lower.contains("choco") || lower.contains("cocoa") || lower.contains("truffle") || lower.contains("ganache") ->
            "Chocolate & Cocoa"
        lower.contains("color") || lower.contains("colour") || lower.contains("glaze") || lower.contains("shimmer") || lower.contains("sprinkle") || lower.contains("luster") || lower.contains("dust") ->
            "Food Color & Decor"
        lower.contains("crush") || lower.contains("syrup") || lower.contains("topping") || lower.contains("filling") || lower.contains("sauce") || lower.contains("pulp") || lower.contains("jam") ->
            "Crush, Syrup & Topping"
        lower.contains("whip") || lower.contains("cream") || lower.contains("butter") || lower.contains("cheese") || lower.contains("milk") || lower.contains("paneer") || lower.contains("ghee") ->
            "Dairy & Cream"
        lower.contains("cone") || lower.contains("sleeve") || lower.contains("wafer") ->
            "Ice Cream Cone & Wafer"
        lower.contains("wooden") || lower.contains("bamboo") || lower.contains("stick") || lower.contains("spoon") || lower.contains("fork") || lower.contains("skewer") ->
            "Wooden Stick & Cutlery"
        lower.contains("tub") || lower.contains("cup") || lower.contains("box") || lower.contains("tray") || lower.contains("container") || lower.contains("jar") || lower.contains("bottle") || lower.contains("lid") ->
            "Packaging & Container"
        lower.contains("pouch") || lower.contains("wrapper") || lower.contains("foil") || lower.contains("paper") || lower.contains("liner") || lower.contains("bag") || lower.contains("mould") || lower.contains("mold") ->
            "Bakery & Food Packaging"
        lower.contains("stabilizer") || lower.contains("emulsifier") || lower.contains("gum") || lower.contains("acid") || lower.contains("pectin") || lower.contains("gelatin") || lower.contains("agar") || lower.contains("glucose") || lower.contains("premix") || lower.contains("starch") ->
            "Bakery & Ice Cream Ingredient"
        else -> "Catalog Item"
    }

    private data class ParsedRow(
        val name: String,
        val unit: String,
        val group: String,
        val description: String
    )

    private fun splitColumns(line: String): List<String> {
        if ('\t' in line) {
            return line.split('\t')
        }
        if (',' in line) {
            return parseCsvLine(line)
        }
        return listOf(line)
    }

    private fun parseCsvLine(line: String): List<String> {
        val cols = ArrayList<String>(5)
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

    /**
     * Handles:
     * - 3+ cols starting with serial number: Sl.No | Name | Unit [| Group [| Description]]
     * - 2+ cols without serial number: Name | Unit [| Group [| Description]]
     * - 1 col: Name
     */
    private fun extractRowFields(parts: List<String>): ParsedRow? {
        val c0 = parts.getOrNull(0)?.trim().orEmpty()
        val c1 = parts.getOrNull(1)?.trim().orEmpty()
        val c2 = parts.getOrNull(2)?.trim().orEmpty()
        val c3 = parts.getOrNull(3)?.trim().orEmpty()
        val c4 = parts.getOrNull(4)?.trim().orEmpty()

        val firstIsSerial = c0.isNotEmpty() && c0.all { it.isDigit() }
        return when {
            parts.size >= 3 && firstIsSerial -> ParsedRow(c1, c2, c3, c4)
            parts.size == 2 && firstIsSerial -> ParsedRow(c1, "", "", "")
            parts.size >= 3 -> ParsedRow(c0, c1, c2, c3)
            parts.size == 2 -> ParsedRow(c0, c1, "", "")
            c0.isNotEmpty() -> ParsedRow(c0, "", "", "")
            else -> null
        }
    }

    private fun sanitizeName(raw: String): String {
        val stripped = raw
            .replace(tallyControlTokenRegex, "")
            .replace(controlCharRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()
        return stripped.take(120)
    }

    private fun sanitizeGroup(raw: String): String {
        val stripped = raw
            .replace(tallyControlTokenRegex, "")
            .replace(controlCharRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()
        return stripped.take(60)
    }

    private fun sanitizeDescription(raw: String): String {
        val stripped = raw
            .replace(tallyControlTokenRegex, " ")
            .replace(controlCharRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()
        return stripped.take(500)
    }

    fun normalizeUnit(raw: String): String {
        val cleaned = raw
            .replace(tallyControlTokenRegex, "")
            .replace(controlCharRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()
        if (cleaned.isEmpty()) return "Pcs"
        val lower = cleaned.lowercase(Locale.ROOT)
        if (lower.contains("not applicable") || lower == "na" || lower == "n/a" || lower == "-") {
            return "Pcs"
        }
        val mapped = when (lower) {
            "kg", "kgs", "kilogram", "kilograms" -> "Kg"
            "gm", "gms", "g", "gram", "grams" -> "Gm"
            "lt", "ltr", "ltrs", "liter", "litre", "litres", "liters" -> "Ltr"
            "ml" -> "Ml"
            "no", "nos" -> "Nos"
            "pc", "pcs", "piece", "pieces" -> "Pcs"
            "pkt", "pkts", "packet", "packets" -> "Pkt"
            "ctn", "ctns", "carton", "cartons" -> "Ctn"
            "drm", "drum", "drums" -> "Drum"
            "box", "boxes" -> "Box"
            "bag", "bags" -> "Bag"
            "bottle", "bottles", "btl" -> "Bottle"
            "can", "cans" -> "Can"
            "jar", "jars" -> "Jar"
            "tin", "tins" -> "Tin"
            "bucket", "buckets", "bkt" -> "Bucket"
            "bundle", "bundles" -> "Bundle"
            "case", "cases" -> "Case"
            "set", "sets" -> "Set"
            else -> cleaned
        }
        return mapped.take(20).ifBlank { "Pcs" }
    }

    private fun extractSkuAndGroupSubject(cleanName: String): Pair<String, String> {
        val match = leadingCodeRegex.matchEntire(cleanName)
        return if (match != null) {
            val code = match.groupValues[1].take(60)
            val inner = match.groupValues[2].trim()
            code to inner
        } else {
            "" to cleanName
        }
    }

    private fun inferItemGroup(subject: String): String {
        val lower = subject.lowercase(Locale.ROOT)

        // Check major brands & product families in priority order
        val brandPrefixes: List<Pair<List<String>, String>> = listOf(
            listOf("keva") to "Keva",
            listOf("akras") to "Akras",
            listOf("s.r.", "s. r.", "s r ", "sr ") to "S.R.",
            listOf("garden") to "Garden",
            listOf("mavee", "mavees", "mavee's") to "Mavee",
            listOf("doehler", "dohler") to "Doehler",
            listOf("fleva") to "Fleva",
            listOf("idacol") to "Idacol",
            listOf("tower") to "Tower",
            listOf("new janta", "janta") to "Janta",
            listOf("fine ") to "Fine",
            listOf("bell ") to "Bell",
            listOf("prova") to "Prova",
            listOf("fudict") to "Fudict",
            listOf("f.b.", "f. b.", "f b ", "fb ") to "F.B.",
            listOf("dukes") to "Dukes",
            listOf("malas", "mala's") to "Malas",
            listOf("kerry") to "Kerry",
            listOf("barry", "callebaut", "van houten", "van leer", "vhp") to "Barry & Cocoa",
            listOf("avaa") to "Avaa",
            listOf("iff ", "i.f.f.") to "IFF",
            listOf("cec ", "c.e.c.") to "CEC",
            listOf("gogia", "gogiya") to "Gogia",
            listOf("apollo", "appolo") to "Apollo",
            listOf("seven ") to "Seven",
            listOf("t.l.", "tl ") to "T.L.",
            listOf("eagle") to "Eagle",
            listOf("bexter") to "Bexter",
            listOf("rupin") to "Rupins",
            listOf("tulsi") to "Tulsi",
            listOf("asian") to "Asian",
            listOf("bush") to "Bush",
            listOf("blue star") to "Blue Star",
            listOf("pristine") to "Pristine",
            listOf("dds ", "d.d.s.") to "DDS",
            listOf("symrise") to "Symrise",
            listOf("wkf ", "w.k.f.") to "WKF",
            listOf("morde") to "Morde",
            listOf("mukund") to "Mukund",
            listOf("camlin") to "Camlin",
            listOf("manama") to "Manama",
            listOf("neomax") to "Neomax",
            listOf("winola") to "Winola",
            listOf("pinak") to "Pinak",
            listOf("lux ") to "Lux",
            listOf("rich ", "richs", "rich's") to "Richs",
            listOf("tropolite") to "Tropolite",
            listOf("puratos") to "Puratos",
            listOf("bakels") to "Bakels",
            listOf("pillbury", "pillsbury") to "Pillsbury",
            listOf("nestle", "maggi") to "Nestle",
            listOf("amul") to "Amul",
            listOf("hershey") to "Hersheys",
            listOf("mapro") to "Mapro",
            listOf("monin") to "Monin",
            listOf("bakersville", "baker's") to "Bakersville",
            listOf("wiz ", "viz ") to "Wiz",
            listOf("magic") to "Magic",
            listOf("delight") to "Delight",
            listOf("royal") to "Royal",
            listOf("crown") to "Crown",
            listOf("gold ", "golden") to "Golden",
            listOf("diamond") to "Diamond",
            listOf("star ") to "Star"
        )

        for ((prefixes, group) in brandPrefixes) {
            if (prefixes.any { lower.startsWith(it) || lower.contains(" $it") }) {
                return group.take(60)
            }
        }

        // Functional category fallbacks
        return when {
            lower.contains("wooden") || lower.contains("bamboo") || lower.contains("stick") || lower.contains("spoon") || lower.contains("fork") || lower.contains("skewer") ->
                "Wooden & Sticks"
            lower.contains("cone") || lower.contains("sleeve") || lower.contains("wafer") ->
                "Cones & Sleeves"
            lower.contains("tub") || lower.contains("cup") || lower.contains("box") || lower.contains("tray") ||
                lower.contains("pouch") || lower.contains("wrapper") || lower.contains("cover") || lower.contains("bag") ||
                lower.contains("bottle") || lower.contains("jar") || lower.contains("lid") || lower.contains("foil") ||
                lower.contains("paper") || lower.contains("liner") || lower.contains("container") || lower.contains("mould") ||
                lower.contains("mold") ->
                "Packaging & Containers"
            lower.contains("cocoa") || lower.contains("choco") || lower.contains("compound") || lower.contains("truffle") || lower.contains("ganache") ->
                "Cocoa & Chocolate"
            lower.contains("color") || lower.contains("colour") || lower.contains("glaze") || lower.contains("gel ") || lower.contains("dust") || lower.contains("shimmer") || lower.contains("sprinkle") ->
                "Colors & Glazes"
            lower.contains("flavour") || lower.contains("flavor") || lower.contains("essence") || lower.contains("emulsion") || lower.contains("extract") ->
                "Flavours & Essences"
            lower.contains("cream") || lower.contains("whip") || lower.contains("milk") || lower.contains("butter") || lower.contains("cheese") || lower.contains("ghee") || lower.contains("paneer") ->
                "Dairy & Whip Cream"
            lower.contains("crush") || lower.contains("syrup") || lower.contains("topping") || lower.contains("filling") || lower.contains("sauce") || lower.contains("jam") || lower.contains("pulp") ->
                "Crushes & Syrups"
            lower.contains("acid") || lower.contains("gum") || lower.contains("stabilizer") || lower.contains("emulsifier") ||
                lower.contains("sodium") || lower.contains("calcium") || lower.contains("powder") || lower.contains("starch") ||
                lower.contains("pectin") || lower.contains("gelatin") || lower.contains("agar") || lower.contains("liquid glucose") ->
                "Ingredients & Stabilizers"
            else -> "General"
        }
    }
}
