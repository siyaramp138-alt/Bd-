package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

val ITEM_UNIT_PRESETS: List<String> = listOf(
    "Pcs",
    "Can",
    "ML",
    "Ltr",
    "Gm",
    "Kg",
    "Bag",
    "Drum",
    "Tin",
    "Bottle",
    "Set",
    "Box",
    "Carton"
)

const val EMPLOYEE_NEW_ITEMS_FOLDER: String = "New Item"

fun isEmployeeNewItemFolder(raw: String): Boolean {
    val normalized = raw.trim()
    return normalized.equals(EMPLOYEE_NEW_ITEMS_FOLDER, ignoreCase = true) ||
        normalized.equals("New Items", ignoreCase = true)
}

enum class StaffRole(val label: String) {
    ADMIN("Admin"),
    EMPLOYEE("Employee"),
    DELIVERY_BOY("Delivery Boy");

    companion object {
        fun fromRaw(raw: String): StaffRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EMPLOYEE
    }
}

enum class PartyType(val label: String) {
    CUSTOMER("Customer"),
    SUPPLIER("Supplier"),
    BOTH("Customer & Supplier");

    companion object {
        fun fromRaw(raw: String): PartyType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CUSTOMER
    }
}

enum class PaymentMode(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    BANK("Bank"),
    CHEQUE("Cheque");

    companion object {
        fun fromRaw(raw: String): PaymentMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UPI
    }
}

enum class StockMovementType(val label: String) {
    INITIAL_STOCK("Initial Stock"),
    RESTOCK("Stock In"),
    DEDUCT("Stock Out"),
    ORDER_SALE("Order Sale"),
    AUDIT_ADJUST("Stock Audit");

    companion object {
        fun fromRaw(raw: String): StockMovementType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUDIT_ADJUST
    }
}

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val email: String = "",
    val name: String = "",
    val role: String = StaffRole.EMPLOYEE.name,
    val active: Boolean = true,
    val canCreateOrder: Boolean = false,
    val canCreateEstimate: Boolean = false,
    val canCreatePurchaseOrder: Boolean = false,
    val canDeliverOrder: Boolean = false,
    val canCreateItem: Boolean = false,
    val canViewPriceList: Boolean = false,
    val canDelete: Boolean = false,
    val canAccessLocalIndore: Boolean = true,
    val canAccessOutOfIndore: Boolean = true,
    val canAccessShopOrder: Boolean = true,
    val canAccessCounterOutside: Boolean = true,
    val addedByEmail: String = "",
    val lastLocationLabel: String = "",
    val lastLocationAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedRole(): StaffRole = StaffRole.fromRaw(role)
    fun effectiveCanCreateOrder(): Boolean = canCreateOrder
    fun effectiveCanCreateEstimate(): Boolean = canCreateEstimate
    fun effectiveCanCreatePurchaseOrder(): Boolean = canCreatePurchaseOrder
    fun effectiveCanDeliverOrder(): Boolean = canDeliverOrder
    fun effectiveCanCreateItem(): Boolean = canCreateItem
    fun effectiveCanViewPriceList(): Boolean = canViewPriceList
    fun effectiveCanDelete(): Boolean = canDelete
    fun effectiveCanAccessLocalIndore(): Boolean = canAccessLocalIndore
    fun effectiveCanAccessOutOfIndore(): Boolean = canAccessOutOfIndore
    fun effectiveCanAccessShopOrder(): Boolean = canAccessShopOrder
    fun effectiveCanAccessCounterOutside(): Boolean = canAccessCounterOutside

    fun effectiveCanAccess(group: OrderLocationGroup): Boolean = when (group) {
        OrderLocationGroup.LOCAL_INDORE -> effectiveCanAccessLocalIndore()
        OrderLocationGroup.OUT_OF_INDORE -> effectiveCanAccessOutOfIndore()
        OrderLocationGroup.SHOP_ORDER -> effectiveCanAccessShopOrder()
        OrderLocationGroup.COUNTER_OUTSIDE -> effectiveCanAccessCounterOutside()
    }

    fun allowedLocationGroups(): Set<OrderLocationGroup> =
        OrderLocationGroup.entries.filter { effectiveCanAccess(it) }.toSet()
}

@Keep
@IgnoreExtraProperties
data class Party(
    @DocumentId val id: String = "",
    val createdByUid: String = "",
    val createdByName: String = "",
    val name: String = "",
    val mobile: String = "",
    val gstOrAddress: String = "",
    val city: String = "",
    val transportName: String = "",
    val partyType: String = PartyType.CUSTOMER.name,
    val openingBalance: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedType(): PartyType = PartyType.fromRaw(partyType)

    fun effectiveCity(fallbackOrderLocation: String = ""): String =
        PartyCityResolver.resolvePartyCity(this, fallbackOrderLocation)
}

/**
 * Automatic Indian / MP trade-belt City resolver for Parties.
 * Resolves a party's city automatically from:
 * 1) Explicit stored `party.city`
 * 2) Known Indian / MP / Indore cities & Indore localities found in address, party name, or transport
 * 3) Indian 6-digit PIN code prefixes
 * 4) Smart comma/dash address token extraction (skipping GSTINs, state names, road/shop terms)
 * 5) Optional fallback from recent order location
 */
object PartyCityResolver {
    const val OTHER_CITY = "Other City"

    private val GSTIN_REGEX = Regex("\\b\\d{2}[A-Z]{5}\\d{4}[A-Z][A-Z\\d]Z[A-Z\\d]\\b", RegexOption.IGNORE_CASE)
    private val PIN_REGEX = Regex("\\b([1-8]\\d{5})\\b")

    private val INDORE_LOCALITIES: Set<String> = setOf(
        "siyaganj", "new siyaganj", "sanyogitaganj", "dewas naka", "vijay nagar",
        "rajwada", "palasia", "new palasia", "old palasia", "sapna sangeeta",
        "bhanwarkua", "bhanwarkuan", "transport nagar", "loha mandi", "palsikar",
        "sanwer road", "lasudia", "lasudiya", "nipania", "super corridor", "rau",
        "mg road indore", "rnt marg", "annapurna", "sudama nagar", "chandan nagar",
        "khajrana", "banganga", "mushakhedi", "musakhedi", "pipliyahana", "kanadia",
        "marimata", "malharganj", "jawahar marg", "ranipura", "cloth market",
        "bartan bazar", "sarafa", "chhawni", "navlakha", "geeta bhawan", "lig",
        "mig", "hig", "scheme 54", "scheme 78", "scheme 114", "scheme 140",
        "pologround", "polo ground", "nemawar road", "khandwa road", "a.b. road",
        "ab road", "bypass indore", "ring road indore", "mr 10", "mr10", "mr 9",
        "silicon city", "tejaji nagar", "bicholi mardana", "tilak nagar indore"
    )

    private val KNOWN_CITIES: LinkedHashMap<String, String> = linkedMapOf(
        // Madhya Pradesh & Malwa / Nimar belt (highest priority)
        "indore" to "Indore",
        "pithampur" to "Pithampur",
        "dewas" to "Dewas",
        "ujjain" to "Ujjain",
        "bhopal" to "Bhopal",
        "ratlam" to "Ratlam",
        "mhow" to "Mhow",
        "dr ambedkar nagar" to "Mhow",
        "sanwer" to "Sanwer",
        "dhar" to "Dhar",
        "khandwa" to "Khandwa",
        "khargone" to "Khargone",
        "neemuch" to "Neemuch",
        "mandsaur" to "Mandsaur",
        "gwalior" to "Gwalior",
        "jabalpur" to "Jabalpur",
        "sagar" to "Sagar",
        "rewa" to "Rewa",
        "satna" to "Satna",
        "katni" to "Katni",
        "chhindwara" to "Chhindwara",
        "sehore" to "Sehore",
        "vidisha" to "Vidisha",
        "itarsi" to "Itarsi",
        "narmadapuram" to "Narmadapuram",
        "hoshangabad" to "Narmadapuram",
        "betul" to "Betul",
        "burhanpur" to "Burhanpur",
        "barwani" to "Barwani",
        "shajapur" to "Shajapur",
        "agar malwa" to "Agar Malwa",
        "agar" to "Agar Malwa",
        "rajgarh" to "Rajgarh",
        "guna" to "Guna",
        "shivpuri" to "Shivpuri",
        "morena" to "Morena",
        "bhind" to "Bhind",
        "damoh" to "Damoh",
        "chhatarpur" to "Chhatarpur",
        "tikamgarh" to "Tikamgarh",
        "singrauli" to "Singrauli",
        "shahdol" to "Shahdol",
        "seoni" to "Seoni",
        "balaghat" to "Balaghat",
        "mandla" to "Mandla",
        "narsinghpur" to "Narsinghpur",
        "raisen" to "Raisen",
        "mandideep" to "Mandideep",
        "harda" to "Harda",
        "pipariya" to "Pipariya",
        "sendhwa" to "Sendhwa",
        "nagda" to "Nagda",
        "manawar" to "Manawar",
        "badnawar" to "Badnawar",
        "kukshi" to "Kukshi",
        "maheshwar" to "Maheshwar",
        "barwaha" to "Barwaha",
        "sanawad" to "Sanawad",
        "depalpur" to "Depalpur",
        "hatod" to "Hatod",
        "ashta" to "Ashta",
        "khategaon" to "Khategaon",
        "kannod" to "Kannod",
        "shujalpur" to "Shujalpur",
        "jaora" to "Jaora",
        "alot" to "Alot",
        "biaora" to "Biaora",
        "sarangpur" to "Sarangpur",
        "tarana" to "Tarana",
        "barnagar" to "Barnagar",
        "badnagar" to "Barnagar",
        "dhamnod" to "Dhamnod",
        "bhikangaon" to "Bhikangaon",
        "kasrawad" to "Kasrawad",
        "anjad" to "Anjad",
        "jhabua" to "Jhabua",
        "alirajpur" to "Alirajpur",
        "petlawad" to "Petlawad",
        "thandal" to "Thandla",
        "thandla" to "Thandla",
        "suwasra" to "Suwasra",
        "shamgarh" to "Shamgarh",
        "garoth" to "Garoth",
        "bina" to "Bina",
        "datia" to "Datia",
        "ashoknagar" to "Ashoknagar",
        "sheopur" to "Sheopur",
        "panna" to "Panna",
        "sidhi" to "Sidhi",
        "umaria" to "Umaria",
        "anuppur" to "Anuppur",
        "dindori" to "Dindori",
        // Major Indian trade hubs
        "mumbai" to "Mumbai",
        "navi mumbai" to "Navi Mumbai",
        "thane" to "Thane",
        "bhiwandi" to "Bhiwandi",
        "pune" to "Pune",
        "nashik" to "Nashik",
        "nagpur" to "Nagpur",
        "aurangabad" to "Aurangabad",
        "chhatrapati sambhajinagar" to "Aurangabad",
        "jalgaon" to "Jalgaon",
        "bhusawal" to "Bhusawal",
        "dhule" to "Dhule",
        "akola" to "Akola",
        "amravati" to "Amravati",
        "solapur" to "Solapur",
        "kolhapur" to "Kolhapur",
        "ahmedabad" to "Ahmedabad",
        "ahmadabad" to "Ahmedabad",
        "surat" to "Surat",
        "vadodara" to "Vadodara",
        "baroda" to "Vadodara",
        "rajkot" to "Rajkot",
        "morbi" to "Morbi",
        "jamnagar" to "Jamnagar",
        "bhavnagar" to "Bhavnagar",
        "vapi" to "Vapi",
        "silvassa" to "Silvassa",
        "bharuch" to "Bharuch",
        "ankleshwar" to "Ankleshwar",
        "gandhidham" to "Gandhidham",
        "gandhinagar" to "Gandhinagar",
        "dahod" to "Dahod",
        "godhra" to "Godhra",
        "anand" to "Anand",
        "mehsana" to "Mehsana",
        "jaipur" to "Jaipur",
        "jodhpur" to "Jodhpur",
        "udaipur" to "Udaipur",
        "kota" to "Kota",
        "ajmer" to "Ajmer",
        "bhilwara" to "Bhilwara",
        "bikaner" to "Bikaner",
        "alwar" to "Alwar",
        "banswara" to "Banswara",
        "chittorgarh" to "Chittorgarh",
        "pratapgarh" to "Pratapgarh",
        "jhalawar" to "Jhalawar",
        "new delhi" to "Delhi",
        "delhi" to "Delhi",
        "noida" to "Noida",
        "greater noida" to "Noida",
        "gurugram" to "Gurugram",
        "gurgaon" to "Gurugram",
        "faridabad" to "Faridabad",
        "ghaziabad" to "Ghaziabad",
        "lucknow" to "Lucknow",
        "kanpur" to "Kanpur",
        "agra" to "Agra",
        "varanasi" to "Varanasi",
        "prayagraj" to "Prayagraj",
        "allahabad" to "Prayagraj",
        "meerut" to "Meerut",
        "jhansi" to "Jhansi",
        "bareilly" to "Bareilly",
        "aligarh" to "Aligarh",
        "moradabad" to "Moradabad",
        "gorakhpur" to "Gorakhpur",
        "raipur" to "Raipur",
        "bilaspur" to "Bilaspur",
        "durg" to "Durg",
        "bhilai" to "Bhilai",
        "korba" to "Korba",
        "rajnandgaon" to "Rajnandgaon",
        "jagdalpur" to "Jagdalpur",
        "bengaluru" to "Bengaluru",
        "bangalore" to "Bengaluru",
        "hyderabad" to "Hyderabad",
        "secunderabad" to "Hyderabad",
        "chennai" to "Chennai",
        "coimbatore" to "Coimbatore",
        "madurai" to "Madurai",
        "kochi" to "Kochi",
        "cochin" to "Kochi",
        "visakhapatnam" to "Visakhapatnam",
        "vijayawada" to "Vijayawada",
        "kolkata" to "Kolkata",
        "calcutta" to "Kolkata",
        "howrah" to "Howrah",
        "siliguri" to "Siliguri",
        "patna" to "Patna",
        "ranchi" to "Ranchi",
        "jamshedpur" to "Jamshedpur",
        "dhanbad" to "Dhanbad",
        "bhubaneswar" to "Bhubaneswar",
        "cuttack" to "Cuttack",
        "chandigarh" to "Chandigarh",
        "mohali" to "Chandigarh",
        "panchkula" to "Chandigarh",
        "ludhiana" to "Ludhiana",
        "amritsar" to "Amritsar",
        "jalandhar" to "Jalandhar",
        "panipat" to "Panipat",
        "ambala" to "Ambala",
        "dehradun" to "Dehradun",
        "haridwar" to "Haridwar",
        "roorkee" to "Roorkee",
        "guwahati" to "Guwahati"
    )

    private val PIN_PREFIX_TO_CITY: Map<String, String> = mapOf(
        "452" to "Indore",
        "453" to "Indore",
        "455" to "Dewas",
        "456" to "Ujjain",
        "454" to "Dhar",
        "457" to "Ratlam",
        "458" to "Mandsaur",
        "450" to "Khandwa",
        "451" to "Khargone",
        "462" to "Bhopal",
        "466" to "Sehore",
        "464" to "Vidisha",
        "465" to "Shajapur",
        "461" to "Narmadapuram",
        "460" to "Betul",
        "470" to "Sagar",
        "473" to "Guna",
        "474" to "Gwalior",
        "476" to "Morena",
        "480" to "Chhindwara",
        "482" to "Jabalpur",
        "483" to "Katni",
        "485" to "Satna",
        "486" to "Rewa",
        "492" to "Raipur",
        "495" to "Bilaspur",
        "491" to "Durg",
        "400" to "Mumbai",
        "401" to "Thane",
        "411" to "Pune",
        "422" to "Nashik",
        "440" to "Nagpur",
        "431" to "Aurangabad",
        "380" to "Ahmedabad",
        "382" to "Ahmedabad",
        "395" to "Surat",
        "390" to "Vadodara",
        "360" to "Rajkot",
        "302" to "Jaipur",
        "342" to "Jodhpur",
        "313" to "Udaipur",
        "324" to "Kota",
        "305" to "Ajmer",
        "110" to "Delhi",
        "201" to "Noida",
        "122" to "Gurugram",
        "121" to "Faridabad",
        "226" to "Lucknow",
        "208" to "Kanpur",
        "282" to "Agra",
        "221" to "Varanasi",
        "560" to "Bengaluru",
        "500" to "Hyderabad",
        "600" to "Chennai",
        "700" to "Kolkata",
        "800" to "Patna",
        "834" to "Ranchi",
        "751" to "Bhubaneswar",
        "160" to "Chandigarh",
        "141" to "Ludhiana"
    )

    private val NON_CITY_TOKENS: Set<String> = setOf(
        "india", "mp", "m.p", "m.p.", "madhya pradesh", "mh", "maharashtra",
        "gj", "gujarat", "rj", "rajasthan", "up", "uttar pradesh", "cg",
        "chhattisgarh", "dl", "ka", "karnataka", "tn", "tamil nadu", "wb",
        "west bengal", "hr", "haryana", "pb", "punjab", "br", "bihar",
        "gst", "gstin", "gst no", "pin", "pincode", "dist", "district",
        "tehsil", "taluka", "road", "rd", "marg", "lane", "gali", "street",
        "shop", "shop no", "plot", "plot no", "sector", "block", "floor",
        "near", "opp", "opposite", "behind", "market", "bazar", "bazaar",
        "nagar", "colony", "vihar", "complex", "tower", "building", "chouk",
        "chowk", "square", "chouraha", "naka", "industrial area", "phase",
        "local indore", "out of indore", "shop order", "counter outside",
        "outside counter", "counter"
    )

    fun normalizeCity(raw: String): String {
        val cleaned = raw.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return ""
        val lower = cleaned.lowercase()
        KNOWN_CITIES[lower]?.let { return it }
        if (lower in INDORE_LOCALITIES) return "Indore"
        return cleaned.split(" ").joinToString(" ") { word ->
            if (word.isEmpty()) "" else word.lowercase().replaceFirstChar { it.uppercaseChar() }
        }.take(60)
    }

    fun detectCity(
        address: String,
        partyName: String = "",
        transportName: String = "",
        fallbackOrderLocation: String = ""
    ): String {
        val sources = listOf(address, partyName, fallbackOrderLocation, transportName)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (sources.isEmpty()) return ""

        // 1. Exact/word-boundary match against known cities (check address first, then name/location)
        for (source in sources) {
            findKnownCityInText(source)?.let { return it }
        }

        // 2. Indore locality match
        for (source in sources) {
            val lower = source.lowercase()
            if (INDORE_LOCALITIES.any { loc -> containsWordPhrase(lower, loc) }) {
                return "Indore"
            }
        }

        // 3. 6-digit Indian PIN code mapping
        for (source in sources) {
            val match = PIN_REGEX.find(source)
            if (match != null) {
                val prefix = match.groupValues[1].take(3)
                PIN_PREFIX_TO_CITY[prefix]?.let { return it }
            }
        }

        // 4. Fallback: check OrderLocationGroup default ("Local Indore" -> Indore)
        if (fallbackOrderLocation.contains("local indore", ignoreCase = true)) {
            return "Indore"
        }

        // 5. Smart comma/dash token extraction from address (ignoring GSTINs, numbers, states, street descriptors)
        if (address.isNotBlank()) {
            val withoutGstin = GSTIN_REGEX.replace(address, " ")
            val segments = withoutGstin
                .split(',', '\n', '-', '|', ';', '(', ')')
                .map { it.trim().replace(Regex("\\b\\d{6}\\b"), "").trim() }
                .filter { it.length in 3..32 }
            for (seg in segments.asReversed()) {
                val cleaned = seg.replace(Regex("^[^A-Za-z]+|[^A-Za-z]+$"), "").trim()
                if (cleaned.length !in 3..28) continue
                val lower = cleaned.lowercase()
                if (lower in NON_CITY_TOKENS) continue
                if (cleaned.any { it.isDigit() }) continue
                val words = cleaned.split(Regex("\\s+"))
                if (words.size > 2) continue
                if (words.any { it.lowercase() in NON_CITY_TOKENS }) continue
                return normalizeCity(cleaned)
            }
        }

        return ""
    }

    fun resolvePartyCity(party: Party, fallbackOrderLocation: String = ""): String {
        val explicit = normalizeCity(party.city)
        if (explicit.isNotEmpty()) return explicit
        val detected = detectCity(
            address = party.gstOrAddress,
            partyName = party.name,
            transportName = party.transportName,
            fallbackOrderLocation = fallbackOrderLocation
        )
        return detected.ifBlank { OTHER_CITY }
    }

    private fun findKnownCityInText(text: String): String? {
        val lower = text.lowercase()
        for ((key, canonical) in KNOWN_CITIES) {
            if (containsWordPhrase(lower, key)) {
                return canonical
            }
        }
        return null
    }

    private fun containsWordPhrase(haystackLower: String, needleLower: String): Boolean {
        var idx = haystackLower.indexOf(needleLower)
        while (idx >= 0) {
            val beforeOk = idx == 0 || !haystackLower[idx - 1].isLetterOrDigit()
            val afterPos = idx + needleLower.length
            val afterOk = afterPos >= haystackLower.length || !haystackLower[afterPos].isLetterOrDigit()
            if (beforeOk && afterOk) return true
            idx = haystackLower.indexOf(needleLower, idx + 1)
        }
        return false
    }
}


@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val createdByUid: String = "",
    val name: String = "",
    val sku: String = "",
    val unit: String = "Pcs",
    val category: String = "",
    val subGroup: String = "",
    val location: String = "",
    val purchaseRate: Double = 0.0,
    val sellingRate: Double = 0.0,
    val gstPercent: Double = 0.0,
    val stockQty: Double = 0.0,
    val minAlertLevel: Double = 5.0,
    val description: String = "",
    val photoBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasPhoto(): Boolean = photoBase64.isNotBlank()
    fun effectiveGroup(): String {
        val normalized = normalizeCatalogFolderPath(category)
        return when {
            normalized.isBlank() -> "General"
            isEmployeeNewItemFolder(normalized) -> EMPLOYEE_NEW_ITEMS_FOLDER
            else -> normalized
        }
    }
    fun effectiveSubGroup(): String = subGroup.trim()
    fun outOfStock(): Boolean = stockQty <= 0.0
    fun lowStockAlert(): Boolean = stockQty <= minAlertLevel
    fun marginPerUnit(): Double = sellingRate - purchaseRate
    fun stockValue(): Double = maxOf(0.0, stockQty) * purchaseRate
    fun stockHealthRatio(): Float {
        if (stockQty <= 0.0) return 0f
        val target = maxOf(minAlertLevel * 2.0, 10.0)
        return (stockQty / target).toFloat().coerceIn(0.05f, 1f)
    }
    fun rateWithGst(): Double = sellingRate * (1.0 + (gstPercent.coerceIn(0.0, 100.0) / 100.0))
}

fun normalizePriceListKey(raw: String): String =
    raw.trim().replace(Regex("\\s+"), " ").lowercase(java.util.Locale.ROOT)

@Keep
@IgnoreExtraProperties
data class PriceListItem(
    @DocumentId val id: String = "",
    val createdByUid: String = "",
    val name: String = "",
    val nameKey: String = "",
    val category: String = "",
    val subGroup: String = "",
    val unit: String = "Pcs",
    val rate: Double = 0.0,
    val gstPercent: Double = 0.0,
    val mrp: Double = 0.0,
    val minOrderQty: String = "",
    val description: String = "",
    val photoBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasPhoto(): Boolean = photoBase64.isNotBlank()
    fun effectiveGroup(): String = category.trim().ifBlank { "General" }
    fun effectiveSubGroup(): String = subGroup.trim()
    fun effectiveNameKey(): String = nameKey.ifBlank { normalizePriceListKey(name) }
    fun rateWithGst(): Double = rate * (1.0 + (gstPercent.coerceIn(0.0, 100.0) / 100.0))
    fun toTemporaryProduct(): Product = Product(
        id = id,
        createdByUid = createdByUid,
        name = name,
        sku = "",
        unit = unit.ifBlank { "Pcs" },
        category = category,
        subGroup = subGroup,
        purchaseRate = rate,
        sellingRate = rate,
        gstPercent = gstPercent,
        stockQty = 0.0,
        minAlertLevel = 0.0,
        description = description,
        photoBase64 = photoBase64
    )
}

fun normalizeItemGroupPhotoKey(raw: String): String {
    val effective = raw.trim().ifBlank { "General" }
    val normalized = if (isEmployeeNewItemFolder(effective)) EMPLOYEE_NEW_ITEMS_FOLDER else effective
    val slug = normalized
        .lowercase(java.util.Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(72)
        .ifBlank { "general" }
    return "grp_$slug"
}

@Keep
@IgnoreExtraProperties
data class ItemGroupPhoto(
    @DocumentId val id: String = "",
    val groupName: String = "",
    val photoBase64: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasPhoto(): Boolean = photoBase64.isNotBlank()
    fun effectiveKey(): String = id.ifBlank { normalizeItemGroupPhotoKey(groupName) }
}

const val CATALOG_FOLDER_SEP: String = " / "
private val CATALOG_MULTI_SPACE_REGEX = Regex("\\s+")
private val CATALOG_SLUG_REGEX = Regex("[^a-z0-9]+")

fun normalizeCatalogFolderPath(raw: String): String {
    if (raw.isBlank()) return ""
    val segments = raw
        .replace('\\', '/')
        .split('/')
        .map { it.trim().replace(CATALOG_MULTI_SPACE_REGEX, " ") }
        .filter { it.isNotBlank() }
    if (segments.isEmpty()) return ""
    val joined = segments.joinToString(CATALOG_FOLDER_SEP).take(240).trimEnd('/', ' ')
    return if (joined.equals("General", ignoreCase = true)) "" else joined
}

fun catalogFolderDocId(path: String): String {
    val norm = normalizeCatalogFolderPath(path).ifBlank { "General" }
    val slug = norm
        .lowercase(java.util.Locale.ROOT)
        .replace(CATALOG_SLUG_REGEX, "_")
        .trim('_')
        .take(56)
        .ifBlank { "folder" }
    val hash = (norm.lowercase(java.util.Locale.ROOT).hashCode().toLong() and 0xffffffffL).toString(36)
    return "fld_${slug}_$hash"
}

fun catalogFolderParentPath(path: String): String? {
    val norm = normalizeCatalogFolderPath(path)
    if (norm.isBlank()) return null
    val idx = norm.lastIndexOf(CATALOG_FOLDER_SEP)
    return if (idx <= 0) null else norm.substring(0, idx).trim().takeIf { it.isNotBlank() }
}

fun catalogFolderLeafName(path: String): String {
    val norm = normalizeCatalogFolderPath(path)
    if (norm.isBlank()) return "General"
    val idx = norm.lastIndexOf(CATALOG_FOLDER_SEP)
    return if (idx < 0) norm else norm.substring(idx + CATALOG_FOLDER_SEP.length).trim().ifBlank { norm }
}

fun catalogFolderAncestors(path: String): List<String> {
    val norm = normalizeCatalogFolderPath(path)
    if (norm.isBlank()) return emptyList()
    val parts = norm.split(CATALOG_FOLDER_SEP).filter { it.isNotBlank() }
    val result = ArrayList<String>(parts.size)
    val sb = StringBuilder()
    parts.forEachIndexed { idx, part ->
        if (idx > 0) sb.append(CATALOG_FOLDER_SEP)
        sb.append(part)
        result.add(sb.toString())
    }
    return result
}

fun catalogFolderDepth(path: String): Int {
    val norm = normalizeCatalogFolderPath(path)
    if (norm.isBlank()) return 0
    return norm.split(CATALOG_FOLDER_SEP).count { it.isNotBlank() } - 1
}

fun isSameOrDescendantFolder(path: String, folderPath: String): Boolean {
    val p = normalizeCatalogFolderPath(path)
    val f = normalizeCatalogFolderPath(folderPath)
    if (p.isBlank() || f.isBlank()) return false
    return p.equals(f, ignoreCase = true) ||
        p.startsWith("$f$CATALOG_FOLDER_SEP", ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class CatalogFolder(
    @DocumentId val id: String = "",
    val path: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun normalizedPath(): String = normalizeCatalogFolderPath(path)
    fun effectiveId(): String = id.ifBlank { catalogFolderDocId(path) }
}

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val unit: String = "Pcs",
    val changeQty: Double = 0.0,
    val movementType: String = StockMovementType.AUDIT_ADJUST.name,
    val reason: String = "",
    val performedByUid: String = "",
    val performedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedType(): StockMovementType = StockMovementType.fromRaw(movementType)
}

@Keep
@IgnoreExtraProperties
data class Payment(
    @DocumentId val id: String = "",
    val createdByUid: String = "",
    val createdByName: String = "",
    val partyId: String = "",
    val partyName: String = "",
    val orderId: String = "",
    val orderNumber: String = "",
    val amount: Double = 0.0,
    val paymentMode: String = PaymentMode.UPI.name,
    val paymentDateMillis: Long = 0L,
    val referenceNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedMode(): PaymentMode = PaymentMode.fromRaw(paymentMode)
}

data class PartyLedgerSummary(
    val party: Party,
    val totalOrderAmount: Double,
    val totalPaidAmount: Double,
    val pendingDue: Double,
    val orderCount: Int,
    val paymentCount: Int
)

data class LocationGroupMetric(
    val group: OrderLocationGroup,
    val orderCount: Int = 0,
    val estimateCount: Int = 0,
    val purchaseOrderCount: Int = 0,
    val deliveryNoteCount: Int = 0,
    val totalValue: Double = 0.0
) {
    val totalCount: Int get() = orderCount + estimateCount + purchaseOrderCount + deliveryNoteCount
}

data class DashboardMetrics(
    val totalOrders: Int = 0,
    val totalEstimates: Int = 0,
    val totalPurchaseOrders: Int = 0,
    val totalDeliveryNotes: Int = 0,
    val totalEstimateValue: Double = 0.0,
    val pendingOrders: Int = 0,
    val dispatchedOrders: Int = 0,
    val notStockOrders: Int = 0,
    val pendingItemCount: Int = 0,
    val ordersWithPendingItems: Int = 0,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0,
    val totalStockUnits: Double = 0.0,
    val totalReceivable: Double = 0.0,
    val totalSalesValue: Double = 0.0,
    val totalCollected: Double = 0.0,
    val totalStockValuation: Double = 0.0,
    val locationGroupMetrics: List<LocationGroupMetric> = emptyList()
)

data class BackupPayload(
    val exportedAtMillis: Long,
    val parties: List<Party>,
    val products: List<Product>,
    val orders: List<Order>,
    val payments: List<Payment>,
    val priceListItems: List<PriceListItem> = emptyList()
)
