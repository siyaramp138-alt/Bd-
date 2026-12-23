package com.example.data

import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class FullDatabaseSnapshot(
    val parties: List<Party> = emptyList(),
    val products: List<Product> = emptyList(),
    val priceListItems: List<PriceListItem> = emptyList(),
    val itemGroupPhotos: List<ItemGroupPhoto> = emptyList(),
    val stockMovements: List<StockMovement> = emptyList(),
    val orders: List<Order> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val staff: List<StaffMember> = emptyList(),
    val chatMessages: List<ChatMessage> = emptyList()
) {
    fun totalRecordCount(): Int =
        parties.size + products.size + priceListItems.size + itemGroupPhotos.size +
            stockMovements.size + orders.size + payments.size + staff.size + chatMessages.size
}

/**
 * Shared JSON codecs used by on-device persistent storage (`PrimaryDataStore`)
 * and Google Drive backup sync (`GoogleDriveSyncManager`).
 * Preserves the exact JSON field schema of existing `bd_ent_primary_store.json` backups.
 */
object CloudJsonCodec {

    private fun millisToIsoUtc(ms: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(ms))
    }

    private fun timestampToIsoUtc(ts: Timestamp?, fallbackMillis: Long = 0L): String {
        val ms = ts?.toDate()?.time?.takeIf { it > 0L }
            ?: fallbackMillis.takeIf { it > 0L }
            ?: System.currentTimeMillis()
        return millisToIsoUtc(ms)
    }

    private fun parseTimestampMillis(rawIso: String, fallbackMillis: Long): Long {
        val trimmed = rawIso.trim()
        if (trimmed.isNotEmpty()) {
            val cleaned = trimmed
                .replace(Regex("(\\.\\d{3})\\d+"), "$1")
                .replace("+00:00", "Z")
            val patterns = listOf(
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
            )
            for (pattern in patterns) {
                try {
                    val fmt = SimpleDateFormat(pattern, Locale.US)
                    fmt.timeZone = TimeZone.getTimeZone("UTC")
                    val parsed = fmt.parse(cleaned)
                    if (parsed != null && parsed.time > 0L) return parsed.time
                } catch (_: Exception) {
                    // Try next format
                }
            }
        }
        return if (fallbackMillis > 0L) fallbackMillis else 0L
    }

    private fun millisToTimestamp(ms: Long): Timestamp? =
        if (ms > 0L) Timestamp(Date(ms)) else null

    internal fun partyToJson(p: Party): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("created_by_uid", p.createdByUid)
        put("created_by_name", p.createdByName)
        put("name", p.name)
        put("mobile", p.mobile)
        put("gst_or_address", p.gstOrAddress)
        put("city", p.city)
        put("transport_name", p.transportName)
        put("party_type", p.partyType)
        put("opening_balance", p.openingBalance)
        val createdMs = p.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", timestampToIsoUtc(p.updatedAt, createdMs))
    }

    internal fun jsonToParty(obj: JSONObject): Party? {
        val name = obj.optString("name", "").trim()
        if (name.isEmpty()) return null
        val createdMs = obj.optLong("created_at_millis", 0L)
        val updatedMs = parseTimestampMillis(obj.optString("updated_at", ""), createdMs)
        return Party(
            id = obj.optString("id", ""),
            createdByUid = obj.optString("created_by_uid", ""),
            createdByName = obj.optString("created_by_name", ""),
            name = name,
            mobile = obj.optString("mobile", ""),
            gstOrAddress = obj.optString("gst_or_address", ""),
            city = obj.optString("city", ""),
            transportName = obj.optString("transport_name", ""),
            partyType = obj.optString("party_type", PartyType.CUSTOMER.name),
            openingBalance = obj.optDouble("opening_balance", 0.0),
            createdAt = millisToTimestamp(if (createdMs > 0L) createdMs else updatedMs),
            updatedAt = millisToTimestamp(updatedMs)
        )
    }

    internal fun productToJson(p: Product): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("created_by_uid", p.createdByUid)
        put("name", p.name)
        put("sku", p.sku)
        put("unit", p.unit)
        put("category", p.category)
        put("sub_group", p.subGroup)
        put("location", p.location)
        put("purchase_rate", p.purchaseRate)
        put("selling_rate", p.sellingRate)
        put("gst_percent", p.gstPercent)
        put("stock_qty", p.stockQty)
        put("min_alert_level", p.minAlertLevel)
        put("description", p.description)
        put("photo_base64", p.photoBase64)
        val createdMs = p.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", timestampToIsoUtc(p.updatedAt, createdMs))
    }

    internal fun jsonToProduct(obj: JSONObject): Product? {
        val name = obj.optString("name", "").trim()
        if (name.isEmpty()) return null
        val createdMs = obj.optLong("created_at_millis", 0L)
        val updatedMs = parseTimestampMillis(obj.optString("updated_at", ""), createdMs)
        return Product(
            id = obj.optString("id", ""),
            createdByUid = obj.optString("created_by_uid", ""),
            name = name,
            sku = obj.optString("sku", ""),
            unit = obj.optString("unit", "Pcs"),
            category = obj.optString("category", ""),
            subGroup = obj.optString("sub_group", ""),
            location = obj.optString("location", ""),
            purchaseRate = obj.optDouble("purchase_rate", 0.0),
            sellingRate = obj.optDouble("selling_rate", 0.0),
            gstPercent = obj.optDouble("gst_percent", 0.0),
            stockQty = obj.optDouble("stock_qty", 0.0),
            minAlertLevel = obj.optDouble("min_alert_level", 5.0),
            description = obj.optString("description", ""),
            photoBase64 = obj.optString("photo_base64", ""),
            createdAt = millisToTimestamp(if (createdMs > 0L) createdMs else updatedMs),
            updatedAt = millisToTimestamp(updatedMs)
        )
    }

    internal fun priceListItemToJson(item: PriceListItem): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("created_by_uid", item.createdByUid)
        put("name", item.name)
        put("name_key", item.effectiveNameKey())
        put("category", item.category)
        put("sub_group", item.subGroup)
        put("unit", item.unit)
        put("rate", item.rate)
        put("gst_percent", item.gstPercent)
        put("mrp", item.mrp)
        put("min_order_qty", item.minOrderQty)
        put("description", item.description)
        put("photo_base64", item.photoBase64)
        val createdMs = item.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", timestampToIsoUtc(item.updatedAt, createdMs))
    }

    internal fun jsonToPriceListItem(obj: JSONObject): PriceListItem? {
        val name = obj.optString("name", "").trim()
        if (name.isEmpty()) return null
        val createdMs = obj.optLong("created_at_millis", 0L)
        val updatedMs = parseTimestampMillis(obj.optString("updated_at", ""), createdMs)
        return PriceListItem(
            id = obj.optString("id", ""),
            createdByUid = obj.optString("created_by_uid", ""),
            name = name,
            nameKey = obj.optString("name_key", normalizePriceListKey(name)),
            category = obj.optString("category", ""),
            subGroup = obj.optString("sub_group", ""),
            unit = obj.optString("unit", "Pcs"),
            rate = obj.optDouble("rate", 0.0),
            gstPercent = obj.optDouble("gst_percent", 0.0),
            mrp = obj.optDouble("mrp", 0.0),
            minOrderQty = obj.optString("min_order_qty", ""),
            description = obj.optString("description", ""),
            photoBase64 = obj.optString("photo_base64", ""),
            createdAt = millisToTimestamp(if (createdMs > 0L) createdMs else updatedMs),
            updatedAt = millisToTimestamp(updatedMs)
        )
    }

    internal fun orderToJson(o: Order): JSONObject = JSONObject().apply {
        put("id", o.id)
        put("created_by_uid", o.createdByUid)
        put("created_by_name", o.createdByName)
        put("order_number", o.orderNumber)
        put("document_type", o.documentType)
        put("party_id", o.partyId)
        put("party_name", o.partyName)
        put("party_mobile", o.partyMobile)
        put("party_gst_or_address", o.partyGstOrAddress)
        put("order_location", o.orderLocation)
        put("transport_name", o.transportName)
        put("order_date_millis", o.orderDateMillis)
        put("status", o.status)
        val itemsArr = JSONArray()
        val hasDeliveryMeta = o.hasDeliveryMetadata()
        val resolvedFirmId = o.resolvedFirmId()
        o.items.forEachIndexed { idx, li ->
            itemsArr.put(
                JSONObject().apply {
                    put("productId", li.productId)
                    put("productName", li.productName)
                    put("sku", li.sku)
                    put("description", li.description)
                    put("unit", li.unit)
                    put("quantity", li.quantity)
                    put("unitPrice", li.unitPrice)
                    put("discountPercent", li.discountPercent)
                    put("discountAmount", li.discountAmount)
                    put("gstPercent", li.gstPercent)
                    put("gstAmount", li.gstAmount)
                    put("lineTotal", li.lineTotal)
                    put("delivered", li.delivered)
                    put("deliveredQty", li.deliveredQty)
                    put("dispatched", li.dispatched)
                    put("notStock", li.notStock)
                    put("dispatchedAtMillis", li.dispatchedAtMillis)
                    put("returned", li.returned)
                    put("returnedQty", li.returnedQty)
                    put("returnReason", li.returnReason)
                    put("trashed", li.trashed)
                    put("trashedQty", li.trashedQty)
                    put("trashedAtMillis", li.trashedAtMillis)
                    put("cancelled", li.cancelled)
                    val itemFirm = if (idx == 0) resolvedFirmId else li.firmId.trim()
                    if (itemFirm.isNotBlank()) {
                        put("firmId", itemFirm)
                    }
                    if (idx == 0 && hasDeliveryMeta) {
                        put(
                            "_dm",
                            JSONObject().apply {
                                put("boyId", o.deliveryBoyId)
                                put("boyName", o.deliveryBoyName)
                                put("boyPhone", o.deliveryBoyPhone)
                                put("status", o.deliveryAssignmentStatus)
                                put("assignedAt", o.deliveryAssignedAtMillis)
                                put("notes", o.deliveryNotes)
                            }
                        )
                    }
                }
            )
        }
        put("items", itemsArr)
        put("subtotal", o.subtotal)
        put("tax_percent", o.taxPercent)
        put("tax_amount", o.taxAmount)
        put("gst_inclusive", o.gstInclusive)
        put("discount_amount", o.discountAmount)
        put("grand_total", o.grandTotal)
        put("advance_paid", o.advancePaid)
        put("notes", o.notes)
        put("photo_base64", o.primaryPhotoBase64())
        val photosArr = JSONArray()
        o.allPhotosBase64().forEach { photosArr.put(it) }
        put("photo_base64_list", photosArr)
        put("delivery_boy_id", o.deliveryBoyId.trim().lowercase(Locale.ROOT))
        put("delivery_boy_name", o.deliveryBoyName)
        put("delivery_boy_phone", o.deliveryBoyPhone)
        put("delivery_assignment_status", o.deliveryAssignmentStatus)
        put("delivery_assigned_at_millis", o.deliveryAssignedAtMillis)
        put("delivery_notes", o.deliveryNotes)
        val createdMs = o.createdAt?.toDate()?.time ?: o.orderDateMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", timestampToIsoUtc(o.updatedAt, createdMs))
    }

    internal fun jsonToOrder(obj: JSONObject): Order? {
        val orderNum = obj.optString("order_number", "").trim()
        if (orderNum.isEmpty()) return null
        val itemsArr = obj.optJSONArray("items") ?: JSONArray()
        var embeddedDeliveryMeta: JSONObject? = null
        var embeddedFirmId = ""
        val lineItems = buildList {
            for (i in 0 until itemsArr.length()) {
                val li = itemsArr.optJSONObject(i) ?: continue
                if (embeddedDeliveryMeta == null) {
                    embeddedDeliveryMeta = li.optJSONObject("_dm")
                }
                val liFirmId = li.optString("firmId", li.optString("firm_id", "")).trim()
                if (embeddedFirmId.isBlank() && liFirmId.isNotBlank()) {
                    embeddedFirmId = liFirmId
                }
                add(
                    OrderLineItem(
                        productId = li.optString("productId", ""),
                        productName = li.optString("productName", ""),
                        sku = li.optString("sku", ""),
                        description = li.optString("description", ""),
                        unit = li.optString("unit", "Pcs"),
                        quantity = li.optDouble("quantity", 1.0),
                        unitPrice = li.optDouble("unitPrice", 0.0),
                        discountPercent = li.optDouble("discountPercent", 0.0),
                        discountAmount = li.optDouble("discountAmount", 0.0),
                        gstPercent = li.optDouble("gstPercent", 0.0),
                        gstAmount = li.optDouble("gstAmount", 0.0),
                        lineTotal = li.optDouble("lineTotal", 0.0),
                        delivered = li.optBoolean("delivered", false),
                        deliveredQty = li.optDouble("deliveredQty", li.optDouble("delivered_qty", 0.0)),
                        dispatched = li.optBoolean("dispatched", false),
                        notStock = li.optBoolean("notStock", false),
                        dispatchedAtMillis = li.optLong("dispatchedAtMillis", li.optLong("dispatched_at_millis", 0L)),
                        returned = li.optBoolean("returned", false),
                        returnedQty = li.optDouble("returnedQty", li.optDouble("returned_qty", 0.0)),
                        returnReason = li.optString("returnReason", li.optString("return_reason", "")),
                        trashed = li.optBoolean("trashed", false),
                        trashedQty = li.optDouble("trashedQty", li.optDouble("trashed_qty", 0.0)),
                        trashedAtMillis = li.optLong("trashedAtMillis", li.optLong("trashed_at_millis", 0L)),
                        cancelled = li.optBoolean("cancelled", false),
                        firmId = liFirmId
                    )
                )
            }
        }
        val resolvedFirmId = obj.optString("firm_id", obj.optString("firmId", "")).trim()
            .ifBlank { embeddedFirmId }
        val dm = embeddedDeliveryMeta
        val deliveryBoyId = obj.optString("delivery_boy_id", obj.optString("deliveryBoyId", ""))
            .ifBlank { dm?.optString("boyId", "").orEmpty() }
        val deliveryBoyName = obj.optString("delivery_boy_name", obj.optString("deliveryBoyName", ""))
            .ifBlank { dm?.optString("boyName", "").orEmpty() }
        val deliveryBoyPhone = obj.optString("delivery_boy_phone", obj.optString("deliveryBoyPhone", ""))
            .ifBlank { dm?.optString("boyPhone", "").orEmpty() }
        val deliveryAssignmentStatus = obj.optString("delivery_assignment_status", obj.optString("deliveryAssignmentStatus", ""))
            .ifBlank { dm?.optString("status", "").orEmpty() }
        val deliveryAssignedAtMillis = obj.optLong("delivery_assigned_at_millis", obj.optLong("deliveryAssignedAtMillis", 0L))
            .takeIf { it > 0L } ?: (dm?.optLong("assignedAt", 0L) ?: 0L)
        val deliveryNotes = obj.optString("delivery_notes", obj.optString("deliveryNotes", ""))
            .ifBlank { dm?.optString("notes", "").orEmpty() }
        val photosArr = obj.optJSONArray("photo_base64_list") ?: JSONArray()
        val photoList = buildList {
            for (i in 0 until photosArr.length()) {
                val b64 = photosArr.optString(i, "")
                if (b64.isNotBlank()) add(b64)
            }
        }
        val orderDateMs = obj.optLong("order_date_millis", 0L)
        val createdMs = obj.optLong("created_at_millis", 0L).takeIf { it > 0L } ?: orderDateMs
        val updatedMs = parseTimestampMillis(obj.optString("updated_at", ""), createdMs)
        return Order(
            id = obj.optString("id", ""),
            createdByUid = obj.optString("created_by_uid", ""),
            createdByName = obj.optString("created_by_name", ""),
            orderNumber = orderNum,
            documentType = obj.optString("document_type", OrderDocumentType.ORDER.name),
            partyId = obj.optString("party_id", ""),
            partyName = obj.optString("party_name", ""),
            partyMobile = obj.optString("party_mobile", ""),
            partyGstOrAddress = obj.optString("party_gst_or_address", ""),
            orderLocation = obj.optString("order_location", ""),
            transportName = obj.optString("transport_name", ""),
            orderDateMillis = orderDateMs,
            status = obj.optString("status", OrderStatus.PENDING.name),
            items = lineItems,
            subtotal = obj.optDouble("subtotal", 0.0),
            taxPercent = obj.optDouble("tax_percent", 0.0),
            taxAmount = obj.optDouble("tax_amount", 0.0),
            gstInclusive = obj.optBoolean("gst_inclusive", false),
            discountAmount = obj.optDouble("discount_amount", 0.0),
            grandTotal = obj.optDouble("grand_total", 0.0),
            advancePaid = obj.optDouble("advance_paid", 0.0),
            notes = obj.optString("notes", ""),
            photoBase64 = obj.optString("photo_base64", ""),
            photoBase64List = photoList,
            deliveryBoyId = deliveryBoyId,
            deliveryBoyName = deliveryBoyName,
            deliveryBoyPhone = deliveryBoyPhone,
            deliveryAssignmentStatus = deliveryAssignmentStatus,
            deliveryAssignedAtMillis = deliveryAssignedAtMillis,
            deliveryNotes = deliveryNotes,
            firmId = resolvedFirmId,
            createdAt = millisToTimestamp(createdMs),
            updatedAt = millisToTimestamp(updatedMs)
        )
    }

    internal fun paymentToJson(p: Payment): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("created_by_uid", p.createdByUid)
        put("created_by_name", p.createdByName)
        put("party_id", p.partyId)
        put("party_name", p.partyName)
        put("order_id", p.orderId)
        put("order_number", p.orderNumber)
        put("amount", p.amount)
        put("payment_mode", p.paymentMode)
        put("payment_date_millis", p.paymentDateMillis)
        put("reference_note", p.referenceNote)
        val createdMs = p.createdAt?.toDate()?.time ?: p.paymentDateMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", timestampToIsoUtc(p.updatedAt, createdMs))
    }

    internal fun jsonToPayment(obj: JSONObject): Payment? {
        val partyName = obj.optString("party_name", "").trim()
        val amount = obj.optDouble("amount", 0.0)
        if (partyName.isEmpty() || amount <= 0.0) return null
        val payDateMs = obj.optLong("payment_date_millis", 0L)
        val createdMs = obj.optLong("created_at_millis", 0L).takeIf { it > 0L } ?: payDateMs
        val updatedMs = parseTimestampMillis(obj.optString("updated_at", ""), createdMs)
        return Payment(
            id = obj.optString("id", ""),
            createdByUid = obj.optString("created_by_uid", ""),
            createdByName = obj.optString("created_by_name", ""),
            partyId = obj.optString("party_id", ""),
            partyName = partyName,
            orderId = obj.optString("order_id", ""),
            orderNumber = obj.optString("order_number", ""),
            amount = amount,
            paymentMode = obj.optString("payment_mode", PaymentMode.UPI.name),
            paymentDateMillis = payDateMs,
            referenceNote = obj.optString("reference_note", ""),
            createdAt = millisToTimestamp(createdMs),
            updatedAt = millisToTimestamp(updatedMs)
        )
    }

    internal fun staffToJson(s: StaffMember): JSONObject = JSONObject().apply {
        val normalizedEmail = s.email.trim().lowercase(Locale.ROOT)
        put("email", normalizedEmail)
        put("name", s.name)
        put("role", s.role)
        put("active", s.active)
        put(
            "permissions",
            JSONObject().apply {
                put("canCreateOrder", s.canCreateOrder)
                put("canCreateEstimate", s.canCreateEstimate)
                put("canCreatePurchaseOrder", s.canCreatePurchaseOrder)
                put("canDeliverOrder", s.canDeliverOrder)
                put("canCreateItem", s.canCreateItem)
                put("canViewPriceList", s.canViewPriceList)
                put("canDelete", s.canDelete)
                put("canAccessLocalIndore", s.canAccessLocalIndore)
                put("canAccessOutOfIndore", s.canAccessOutOfIndore)
                put("canAccessShopOrder", s.canAccessShopOrder)
                put("canAccessCounterOutside", s.canAccessCounterOutside)
                if (s.lastLocationLabel.isNotBlank()) {
                    put("lastLocationLabel", s.lastLocationLabel.take(200))
                }
                if (s.lastLocationAtMillis > 0L) {
                    put("lastLocationAtMillis", s.lastLocationAtMillis)
                }
            }
        )
        put("added_by_email", s.addedByEmail)
        val createdMs = s.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", timestampToIsoUtc(s.updatedAt, createdMs))
    }

    internal fun jsonToStaff(obj: JSONObject): StaffMember? {
        val email = obj.optString("email", "").trim().lowercase(Locale.ROOT)
        if (email.isEmpty()) return null
        val roleRaw = obj.optString("role", StaffRole.EMPLOYEE.name)
        val defaultAdmin = StaffRole.fromRaw(roleRaw) == StaffRole.ADMIN
        val perms = obj.optJSONObject("permissions") ?: JSONObject()
        val createdMs = obj.optLong("created_at_millis", 0L)
        val updatedMs = parseTimestampMillis(obj.optString("updated_at", ""), createdMs)
        return StaffMember(
            id = email,
            email = email,
            name = obj.optString("name", email.substringBefore("@")),
            role = roleRaw,
            active = obj.optBoolean("active", true),
            canCreateOrder = perms.optBoolean("canCreateOrder", defaultAdmin),
            canCreateEstimate = perms.optBoolean("canCreateEstimate", defaultAdmin),
            canCreatePurchaseOrder = perms.optBoolean("canCreatePurchaseOrder", defaultAdmin),
            canDeliverOrder = perms.optBoolean("canDeliverOrder", defaultAdmin),
            canCreateItem = perms.optBoolean("canCreateItem", defaultAdmin),
            canViewPriceList = perms.optBoolean("canViewPriceList", defaultAdmin),
            canDelete = perms.optBoolean("canDelete", defaultAdmin),
            canAccessLocalIndore = perms.optBoolean("canAccessLocalIndore", true),
            canAccessOutOfIndore = perms.optBoolean("canAccessOutOfIndore", true),
            canAccessShopOrder = perms.optBoolean("canAccessShopOrder", true),
            canAccessCounterOutside = perms.optBoolean("canAccessCounterOutside", true),
            addedByEmail = obj.optString("added_by_email", ""),
            lastLocationLabel = perms.optString("lastLocationLabel", obj.optString("lastLocationLabel", "")),
            lastLocationAtMillis = perms.optLong("lastLocationAtMillis", obj.optLong("lastLocationAtMillis", 0L)),
            createdAt = millisToTimestamp(if (createdMs > 0L) createdMs else updatedMs),
            updatedAt = millisToTimestamp(updatedMs)
        )
    }

    internal fun groupPhotoToJson(g: ItemGroupPhoto): JSONObject = JSONObject().apply {
        put("id", g.effectiveKey())
        put("group_name", g.groupName)
        put("photo_base64", g.photoBase64)
        put("updated_by_uid", g.updatedByUid)
        put("updated_at", timestampToIsoUtc(g.updatedAt, g.createdAt?.toDate()?.time ?: 0L))
    }

    internal fun jsonToGroupPhoto(obj: JSONObject): ItemGroupPhoto? {
        val groupName = obj.optString("group_name", "").trim()
        val photo = obj.optString("photo_base64", "")
        if (groupName.isEmpty() || photo.isBlank()) return null
        val updatedMs = parseTimestampMillis(obj.optString("updated_at", ""), 0L)
        return ItemGroupPhoto(
            id = obj.optString("id", normalizeItemGroupPhotoKey(groupName)),
            groupName = groupName,
            photoBase64 = photo,
            updatedByUid = obj.optString("updated_by_uid", ""),
            updatedAt = millisToTimestamp(updatedMs)
        )
    }

    internal fun stockMovementToJson(m: StockMovement): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("product_id", m.productId)
        put("product_name", m.productName)
        put("sku", m.sku)
        put("unit", m.unit)
        put("change_qty", m.changeQty)
        put("movement_type", m.movementType)
        put("reason", m.reason)
        put("performed_by_uid", m.performedByUid)
        put("performed_by_name", m.performedByName)
        val createdMs = m.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", millisToIsoUtc(createdMs))
    }

    internal fun jsonToStockMovement(obj: JSONObject): StockMovement? {
        val id = obj.optString("id", "").trim()
        if (id.isEmpty()) return null
        val createdMs = obj.optLong("created_at_millis", 0L)
        return StockMovement(
            id = id,
            productId = obj.optString("product_id", ""),
            productName = obj.optString("product_name", ""),
            sku = obj.optString("sku", ""),
            unit = obj.optString("unit", "Pcs"),
            changeQty = obj.optDouble("change_qty", 0.0),
            movementType = obj.optString("movement_type", StockMovementType.AUDIT_ADJUST.name),
            reason = obj.optString("reason", ""),
            performedByUid = obj.optString("performed_by_uid", ""),
            performedByName = obj.optString("performed_by_name", ""),
            createdAt = millisToTimestamp(createdMs)
        )
    }

    internal fun chatMessageToJson(m: ChatMessage): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("sender_uid", m.senderUid)
        put("sender_email", m.senderEmail)
        put("sender_name", m.senderName)
        put("sender_role", m.senderRole)
        put("text", m.text)
        put("photo_base64", m.photoBase64)
        put("audio_base64", m.audioBase64)
        put("audio_duration_sec", m.audioDurationSec)
        put("reply_to_id", m.replyToId)
        put("reply_to_sender_name", m.replyToSenderName)
        put("reply_to_text", m.replyToText)
        put("order_id", m.orderId)
        put("order_number", m.orderNumber)
        put("order_party_name", m.orderPartyName)
        val uidsArr = JSONArray()
        m.seenByUids.forEach { uidsArr.put(it) }
        put("seen_by_uids", uidsArr)
        val namesArr = JSONArray()
        m.seenByNames.forEach { namesArr.put(it) }
        put("seen_by_names", namesArr)
        val createdMs = m.createdMillis().takeIf { it > 0L } ?: System.currentTimeMillis()
        put("created_at_millis", createdMs)
        put("updated_at", millisToIsoUtc(createdMs))
    }

    internal fun jsonToChatMessage(obj: JSONObject): ChatMessage? {
        val id = obj.optString("id", "").trim()
        if (id.isEmpty()) return null
        val uidsArr = obj.optJSONArray("seen_by_uids") ?: JSONArray()
        val seenUids = buildList {
            for (i in 0 until uidsArr.length()) {
                val u = uidsArr.optString(i, "").trim()
                if (u.isNotEmpty()) add(u)
            }
        }
        val namesArr = obj.optJSONArray("seen_by_names") ?: JSONArray()
        val seenNames = buildList {
            for (i in 0 until namesArr.length()) {
                val n = namesArr.optString(i, "").trim()
                if (n.isNotEmpty()) add(n)
            }
        }
        val createdMs = obj.optLong("created_at_millis", 0L)
            .takeIf { it > 0L }
            ?: parseTimestampMillis(obj.optString("updated_at", ""), 0L)
        return ChatMessage(
            id = id,
            senderUid = obj.optString("sender_uid", ""),
            senderEmail = obj.optString("sender_email", ""),
            senderName = obj.optString("sender_name", ""),
            senderRole = obj.optString("sender_role", StaffRole.EMPLOYEE.name),
            text = obj.optString("text", ""),
            photoBase64 = obj.optString("photo_base64", ""),
            audioBase64 = obj.optString("audio_base64", ""),
            audioDurationSec = obj.optInt("audio_duration_sec", 0),
            replyToId = obj.optString("reply_to_id", ""),
            replyToSenderName = obj.optString("reply_to_sender_name", ""),
            replyToText = obj.optString("reply_to_text", ""),
            orderId = obj.optString("order_id", ""),
            orderNumber = obj.optString("order_number", ""),
            orderPartyName = obj.optString("order_party_name", ""),
            seenByUids = seenUids,
            seenByNames = seenNames,
            createdAt = millisToTimestamp(createdMs)
        )
    }
}
