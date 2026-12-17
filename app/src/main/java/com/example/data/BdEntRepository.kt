package com.example.data

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import kotlin.math.roundToLong

const val BOOTSTRAP_ADMIN_EMAIL = "bossgoldy1000@gmail.com"
const val BUILT_IN_SECOND_ADMIN_EMAIL = "siyramp138@gmail.com"
val BUILT_IN_SECOND_ADMIN_EMAILS: Set<String> = setOf(
    "siyramp138@gmail.com",
    "siyaramp138@gmail.com"
)

fun isBuiltInSecondAdminEmail(email: String): Boolean =
    email.trim().lowercase(Locale.ROOT) in BUILT_IN_SECOND_ADMIN_EMAILS

sealed interface AccessResolution {
    data object Loading : AccessResolution
    data class Authorized(
        val role: StaffRole,
        val displayName: String,
        val email: String,
        val isBootstrapOwner: Boolean,
        val canCreateOrder: Boolean = true,
        val canCreateEstimate: Boolean = true,
        val canCreatePurchaseOrder: Boolean = true,
        val canDeliverOrder: Boolean = true,
        val canCreateItem: Boolean = true,
        val canViewPriceList: Boolean = true,
        val canDelete: Boolean = true,
        val canAccessLocalIndore: Boolean = true,
        val canAccessOutOfIndore: Boolean = true,
        val canAccessShopOrder: Boolean = true,
        val canAccessCounterOutside: Boolean = true
    ) : AccessResolution {
        val isMainAdmin: Boolean
            get() = isBootstrapOwner || isBuiltInSecondAdminEmail(email)

        fun canAccessLocation(group: OrderLocationGroup): Boolean =
            isMainAdmin || when (group) {
                OrderLocationGroup.LOCAL_INDORE -> canAccessLocalIndore
                OrderLocationGroup.OUT_OF_INDORE -> canAccessOutOfIndore
                OrderLocationGroup.SHOP_ORDER -> canAccessShopOrder
                OrderLocationGroup.COUNTER_OUTSIDE -> canAccessCounterOutside
            }

        fun allowedLocationGroups(): Set<OrderLocationGroup> =
            OrderLocationGroup.entries.filter { canAccessLocation(it) }.toSet()
    }
    data class Unauthorized(
        val email: String,
        val reason: String
    ) : AccessResolution
    data class Error(val message: String) : AccessResolution
}

/**
 * Primary repository for BD Enterprises Indore powered by [PrimaryDataStore]
 * (Supabase PostgreSQL + atomic local on-device storage — ZERO Firebase Firestore limits).
 *
 * Uses Firebase Auth strictly for free Google Sign-In identity verification.
 */
class BdEntRepository(
    @Suppress("UNUSED_PARAMETER") private val db: FirebaseFirestore? = null,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private var appContext: Context? = null

    constructor(context: Context) : this(
        db = null,
        auth = Firebase.auth
    ) {
        appContext = context.applicationContext
        PrimaryDataStore.ensureInitialized(context)
    }

    private val orderRepository = OrderRepository(db = null, auth = auth)

    private fun requireSignedInUser(): Pair<String, String> {
        val user = auth.currentUser
            ?: throw IllegalStateException("User must be signed in with Google before accessing data.")
        val name = user.displayName?.trim()?.take(120).orEmpty()
            .ifBlank { user.email?.substringBefore("@")?.take(120).orEmpty() }
        return user.uid to name
    }

    private fun requireSignedInEmail(): String {
        val email = auth.currentUser?.email?.trim()?.lowercase(Locale.ROOT)
        if (email.isNullOrBlank()) {
            throw IllegalStateException("Signed-in Google account has no email address.")
        }
        return email
    }

    suspend fun resolveCurrentUserAccess(): AccessResolution {
        appContext?.let { PrimaryDataStore.awaitInitialized(it) }
        val user = auth.currentUser
            ?: return AccessResolution.Unauthorized("", "Please sign in with Google to continue.")
        val email = user.email?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (email.isBlank() || !user.isEmailVerified) {
            return AccessResolution.Unauthorized(
                email = email,
                reason = "Your Google account email must be verified to access BD Enterprises Indore."
            )
        }
        val fallbackName = user.displayName?.trim().orEmpty().ifBlank { email.substringBefore("@") }

        if (email == BOOTSTRAP_ADMIN_EMAIL) {
            return AccessResolution.Authorized(
                role = StaffRole.ADMIN,
                displayName = fallbackName,
                email = email,
                isBootstrapOwner = true
            )
        }

        if (isBuiltInSecondAdminEmail(email)) {
            return AccessResolution.Authorized(
                role = StaffRole.ADMIN,
                displayName = fallbackName,
                email = email,
                isBootstrapOwner = false
            )
        }

        return try {
            val staff = PrimaryDataStore.lookupStaff(email, forceCloud = true)
            mapStaffToAccess(staff, email, fallbackName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val cached = PrimaryDataStore.staff.value.firstOrNull { it.email.equals(email, ignoreCase = true) }
            if (cached != null) {
                mapStaffToAccess(cached, email, fallbackName)
            } else {
                AccessResolution.Error(e.message ?: "Unable to verify staff permissions.")
            }
        }
    }

    suspend fun refreshAuthSession() {
        val user = auth.currentUser ?: return
        try {
            user.reload().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep existing cached session when offline
        }
        try {
            user.getIdToken(true).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep existing cached token when offline
        }
    }

    fun observeCurrentUserAccess(forceServerRefresh: Boolean = false): Flow<AccessResolution> = flow {
        appContext?.let { PrimaryDataStore.awaitInitialized(it) }
        if (forceServerRefresh) {
            refreshAuthSession()
        }
        val user = auth.currentUser
        if (user == null) {
            emit(AccessResolution.Unauthorized("", "Please sign in with Google to continue."))
            return@flow
        }
        val email = user.email?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (email.isBlank() || !user.isEmailVerified) {
            emit(
                AccessResolution.Unauthorized(
                    email = email,
                    reason = "Your Google account email must be verified to access BD Enterprises Indore."
                )
            )
            return@flow
        }
        val fallbackName = user.displayName?.trim().orEmpty().ifBlank { email.substringBefore("@") }

        if (email == BOOTSTRAP_ADMIN_EMAIL) {
            emit(
                AccessResolution.Authorized(
                    role = StaffRole.ADMIN,
                    displayName = fallbackName,
                    email = email,
                    isBootstrapOwner = true
                )
            )
            return@flow
        }

        if (isBuiltInSecondAdminEmail(email)) {
            emit(
                AccessResolution.Authorized(
                    role = StaffRole.ADMIN,
                    displayName = fallbackName,
                    email = email,
                    isBootstrapOwner = false
                )
            )
            return@flow
        }

        // Look up staff permissions across BOTH Supabase and Firebase Firestore
        runCatching { PrimaryDataStore.lookupStaff(email, forceCloud = true) }
        emitAll(
            PrimaryDataStore.staff.map { staffList ->
                val member = staffList.firstOrNull { it.email.equals(email, ignoreCase = true) }
                mapStaffToAccess(member, email, fallbackName)
            }
        )
    }

    private fun mapStaffToAccess(
        staff: StaffMember?,
        email: String,
        fallbackName: String
    ): AccessResolution {
        if (staff == null) {
            return AccessResolution.Unauthorized(
                email = email,
                reason = "This Gmail is not registered in BD Enterprises Indore yet. Ask your Admin to add $email in the Team tab."
            )
        }
        if (!staff.active) {
            return AccessResolution.Unauthorized(
                email = email,
                reason = "Your staff access for BD Enterprises Indore is currently suspended. Contact your Admin."
            )
        }
        val resolvedRole = staff.resolvedRole()
        if (resolvedRole == StaffRole.DELIVERY_BOY) {
            return AccessResolution.Authorized(
                role = StaffRole.DELIVERY_BOY,
                displayName = staff.name.ifBlank { fallbackName },
                email = email,
                isBootstrapOwner = false,
                canCreateOrder = false,
                canCreateEstimate = false,
                canCreatePurchaseOrder = false,
                canDeliverOrder = false,
                canCreateItem = false,
                canViewPriceList = false,
                canDelete = false,
                canAccessLocalIndore = false,
                canAccessOutOfIndore = false,
                canAccessShopOrder = false,
                canAccessCounterOutside = false
            )
        }
        return AccessResolution.Authorized(
            role = resolvedRole,
            displayName = staff.name.ifBlank { fallbackName },
            email = email,
            isBootstrapOwner = false,
            canCreateOrder = staff.canCreateOrder,
            canCreateEstimate = staff.canCreateEstimate,
            canCreatePurchaseOrder = staff.canCreatePurchaseOrder,
            canDeliverOrder = staff.canDeliverOrder,
            canCreateItem = staff.canCreateItem,
            canViewPriceList = staff.canViewPriceList,
            canDelete = staff.canDelete,
            canAccessLocalIndore = staff.canAccessLocalIndore,
            canAccessOutOfIndore = staff.canAccessOutOfIndore,
            canAccessShopOrder = staff.canAccessShopOrder,
            canAccessCounterOutside = staff.canAccessCounterOutside
        )
    }

    private fun <T> wrapWithSyncMetadata(source: Flow<List<T>>): Flow<SyncedCollection<T>> =
        combine(
            source,
            PrimaryDataStore.isUsingLocalCache,
            PrimaryDataStore.hasPendingLocalWrites,
            PrimaryDataStore.lastCloudSyncMillis,
            PrimaryDataStore.statusTick
        ) { items, fromCache, hasPending, syncedAt, _ ->
            SyncedCollection(
                items = items,
                isFromCache = fromCache,
                hasPendingWrites = hasPending,
                syncedAtMillis = syncedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                isQuotaExceeded = PrimaryDataStore.firebaseQuotaExceeded.value && !PrimaryDataStore.supabaseLive.value
            )
        }

    fun observeStaff(): Flow<List<StaffMember>> = flow {
        requireSignedInUser()
        emitAll(PrimaryDataStore.staff)
    }

    fun observePartiesWithSync(currentRole: StaffRole): Flow<SyncedCollection<Party>> = flow {
        requireSignedInUser()
        emitAll(wrapWithSyncMetadata(PrimaryDataStore.parties))
    }

    fun observeParties(currentRole: StaffRole): Flow<List<Party>> =
        observePartiesWithSync(currentRole).map { it.items }

    fun observeProductsWithSync(): Flow<SyncedCollection<Product>> = flow {
        requireSignedInUser()
        emitAll(wrapWithSyncMetadata(PrimaryDataStore.products))
    }

    fun observeProducts(currentRole: StaffRole): Flow<List<Product>> =
        observeProductsWithSync().map { it.items }

    fun observePriceListItemsWithSync(): Flow<SyncedCollection<PriceListItem>> = flow {
        requireSignedInUser()
        emitAll(wrapWithSyncMetadata(PrimaryDataStore.priceListItems))
    }

    fun observePriceListItems(): Flow<List<PriceListItem>> =
        observePriceListItemsWithSync().map { it.items }

    fun observeItemGroupPhotos(): Flow<List<ItemGroupPhoto>> = flow {
        requireSignedInUser()
        emitAll(PrimaryDataStore.itemGroupPhotos)
    }

    fun observeCatalogFolders(): Flow<List<CatalogFolder>> = flow {
        requireSignedInUser()
        emitAll(PrimaryDataStore.catalogFolders)
    }

    fun observeStockMovements(currentRole: StaffRole = StaffRole.ADMIN): Flow<List<StockMovement>> = flow {
        val uid = requireSignedInUser().first
        emitAll(
            PrimaryDataStore.stockMovements.map { all ->
                if (currentRole == StaffRole.ADMIN) all.take(200)
                else all.filter { it.performedByUid == uid }.take(100)
            }
        )
    }

    fun observeOrdersWithSync(currentRole: StaffRole): Flow<SyncedCollection<Order>> =
        orderRepository.observeOrdersWithSync(currentRole)

    fun observeOrders(currentRole: StaffRole): Flow<List<Order>> =
        orderRepository.observeOrders(currentRole)

    fun observePayments(currentRole: StaffRole): Flow<List<Payment>> = flow {
        val uid = requireSignedInUser().first
        emitAll(
            PrimaryDataStore.payments.map { all ->
                if (currentRole == StaffRole.ADMIN) all else all.filter { it.createdByUid == uid }
            }
        )
    }

    suspend fun waitForPendingWrites(): Result<Unit> = try {
        requireSignedInUser()
        PrimaryDataStore.syncBothClouds(forceFullPull = true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun roundCurrency(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    // --- STAFF MANAGEMENT (MAIN ADMIN ONLY) ---

    private fun requireMainAdminEmail(): String {
        val email = requireSignedInEmail()
        val isMain = email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) || isBuiltInSecondAdminEmail(email)
        require(isMain) { "Only Main Admin can add staff or change Admin/Employee permissions." }
        return email
    }

    suspend fun saveStaffMember(
        emailRaw: String,
        name: String,
        role: StaffRole,
        active: Boolean,
        canCreateOrder: Boolean = false,
        canCreateEstimate: Boolean = false,
        canCreatePurchaseOrder: Boolean = false,
        canDeliverOrder: Boolean = (role == StaffRole.ADMIN),
        canCreateItem: Boolean = (role == StaffRole.ADMIN),
        canViewPriceList: Boolean = (role == StaffRole.ADMIN),
        canDelete: Boolean = false,
        canAccessLocalIndore: Boolean = true,
        canAccessOutOfIndore: Boolean = true,
        canAccessShopOrder: Boolean = true,
        canAccessCounterOutside: Boolean = true,
        isUpdate: Boolean
    ): Result<String> {
        val email = emailRaw.trim().lowercase(Locale.ROOT)
        val trimmedName = name.trim()
        return try {
            val adminEmail = requireMainAdminEmail()
            val emailRegex = Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$")
            require(email.length in 5..128 && emailRegex.matches(email)) {
                "Enter a valid Gmail / email address."
            }
            require(trimmedName.length in 1..120) { "Staff name must be 1 to 120 characters." }

            val existing = PrimaryDataStore.staff.value.firstOrNull { it.email.equals(email, ignoreCase = true) }
            val nowTs = Timestamp.now()
            val isDeliveryBoy = role == StaffRole.DELIVERY_BOY
            val member = StaffMember(
                id = email,
                email = email,
                name = trimmedName,
                role = role.name,
                active = active,
                canCreateOrder = if (isDeliveryBoy) false else canCreateOrder,
                canCreateEstimate = if (isDeliveryBoy) false else canCreateEstimate,
                canCreatePurchaseOrder = if (isDeliveryBoy) false else canCreatePurchaseOrder,
                canDeliverOrder = if (isDeliveryBoy) false else canDeliverOrder,
                canCreateItem = if (isDeliveryBoy) false else canCreateItem,
                canViewPriceList = if (isDeliveryBoy) false else canViewPriceList,
                canDelete = if (isDeliveryBoy) false else canDelete,
                canAccessLocalIndore = if (isDeliveryBoy) false else canAccessLocalIndore,
                canAccessOutOfIndore = if (isDeliveryBoy) false else canAccessOutOfIndore,
                canAccessShopOrder = if (isDeliveryBoy) false else canAccessShopOrder,
                canAccessCounterOutside = if (isDeliveryBoy) false else canAccessCounterOutside,
                addedByEmail = existing?.addedByEmail?.ifBlank { adminEmail } ?: adminEmail,
                createdAt = existing?.createdAt ?: nowTs,
                updatedAt = nowTs
            )
            PrimaryDataStore.upsertStaff(member, isUpdate = isUpdate || existing != null)
            Result.success(email)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateStaffPermissions(
        email: String,
        canCreateOrder: Boolean,
        canCreateEstimate: Boolean,
        canCreatePurchaseOrder: Boolean,
        canDeliverOrder: Boolean,
        canCreateItem: Boolean,
        canViewPriceList: Boolean,
        canDelete: Boolean,
        canAccessLocalIndore: Boolean,
        canAccessOutOfIndore: Boolean,
        canAccessShopOrder: Boolean,
        canAccessCounterOutside: Boolean
    ): Result<Unit> {
        val normalized = email.trim().lowercase(Locale.ROOT)
        return try {
            requireMainAdminEmail()
            require(normalized != BOOTSTRAP_ADMIN_EMAIL && !isBuiltInSecondAdminEmail(normalized)) {
                "Main Admin always has full permissions."
            }
            val existing = PrimaryDataStore.staff.value.firstOrNull { it.email.equals(normalized, ignoreCase = true) }
                ?: throw IllegalStateException("Staff member not found.")
            PrimaryDataStore.upsertStaff(
                existing.copy(
                    canCreateOrder = canCreateOrder,
                    canCreateEstimate = canCreateEstimate,
                    canCreatePurchaseOrder = canCreatePurchaseOrder,
                    canDeliverOrder = canDeliverOrder,
                    canCreateItem = canCreateItem,
                    canViewPriceList = canViewPriceList,
                    canDelete = canDelete,
                    canAccessLocalIndore = canAccessLocalIndore,
                    canAccessOutOfIndore = canAccessOutOfIndore,
                    canAccessShopOrder = canAccessShopOrder,
                    canAccessCounterOutside = canAccessCounterOutside,
                    updatedAt = Timestamp.now()
                ),
                isUpdate = true
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleStaffActive(email: String, active: Boolean): Result<Unit> {
        val normalized = email.trim().lowercase(Locale.ROOT)
        return try {
            requireMainAdminEmail()
            require(normalized != BOOTSTRAP_ADMIN_EMAIL && !isBuiltInSecondAdminEmail(normalized)) {
                "Main Admin cannot be suspended."
            }
            val existing = PrimaryDataStore.staff.value.firstOrNull { it.email.equals(normalized, ignoreCase = true) }
                ?: throw IllegalStateException("Staff member not found.")
            PrimaryDataStore.upsertStaff(
                existing.copy(active = active, updatedAt = Timestamp.now()),
                isUpdate = true
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteStaffMember(email: String): Result<Unit> {
        val normalized = email.trim().lowercase(Locale.ROOT)
        return try {
            requireMainAdminEmail()
            require(normalized != BOOTSTRAP_ADMIN_EMAIL && !isBuiltInSecondAdminEmail(normalized)) {
                "Main Admin cannot be removed."
            }
            PrimaryDataStore.deleteStaff(normalized)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- PARTY OPERATIONS ---

    suspend fun saveParty(
        existingId: String?,
        name: String,
        mobile: String,
        gstOrAddress: String,
        city: String = "",
        transportName: String = "",
        partyType: PartyType,
        openingBalance: Double
    ): Result<String> {
        val trimmedName = name.trim()
        val trimmedMobile = mobile.trim()
        val trimmedGst = gstOrAddress.trim()
        val trimmedTransport = transportName.trim()
        val resolvedCity = PartyCityResolver.normalizeCity(city).ifBlank {
            PartyCityResolver.detectCity(
                address = trimmedGst,
                partyName = trimmedName,
                transportName = trimmedTransport
            )
        }.take(60)
        return try {
            val (uid, userName) = requireSignedInUser()
            require(trimmedName.length in 1..120) { "Party name must be 1 to 120 characters." }
            require(trimmedMobile.length <= 20) { "Mobile number is too long (max 20 chars)." }
            require(trimmedGst.length <= 300) { "GST/Address is too long (max 300 chars)." }
            require(resolvedCity.length <= 60) { "City name is too long (max 60 chars)." }
            require(trimmedTransport.length <= 120) { "Transport name is too long (max 120 chars)." }
            require(openingBalance in -100_000_000.0..100_000_000.0) { "Opening balance out of bounds." }

            val nowTs = Timestamp.now()
            val targetId = existingId?.takeIf { it.isNotBlank() } ?: PrimaryDataStore.generateId("pty")
            val existing = PrimaryDataStore.parties.value.firstOrNull { it.id == targetId }
            val party = Party(
                id = targetId,
                createdByUid = existing?.createdByUid?.ifBlank { uid } ?: uid,
                createdByName = existing?.createdByName?.ifBlank { userName } ?: userName,
                name = trimmedName,
                mobile = trimmedMobile,
                gstOrAddress = trimmedGst,
                city = resolvedCity,
                transportName = trimmedTransport,
                partyType = partyType.name,
                openingBalance = roundCurrency(openingBalance),
                createdAt = existing?.createdAt ?: nowTs,
                updatedAt = nowTs
            )
            PrimaryDataStore.upsertParties(listOf(party), isUpdate = !existingId.isNullOrBlank())
            Result.success(targetId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun batchUpdatePartyCities(updates: Map<String, String>): Result<Int> {
        if (updates.isEmpty()) return Result.success(0)
        return try {
            requireSignedInUser()
            val currentById = PrimaryDataStore.parties.value.associateBy { it.id }
            val nowTs = Timestamp.now()
            val modified = updates.entries.mapNotNull { (partyId, rawCity) ->
                val cleanCity = PartyCityResolver.normalizeCity(rawCity).take(60)
                val existing = currentById[partyId]
                if (existing != null && cleanCity.isNotEmpty() && existing.city != cleanCity) {
                    existing.copy(city = cleanCity, updatedAt = nowTs)
                } else {
                    null
                }
            }
            if (modified.isNotEmpty()) {
                PrimaryDataStore.upsertParties(modified, isUpdate = true)
            }
            Result.success(modified.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteParty(partyId: String): Result<Unit> = try {
        requireSignedInUser()
        require(partyId.isNotBlank()) { "Party ID cannot be blank." }
        PrimaryDataStore.deleteParty(partyId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- PRODUCT / STOCK OPERATIONS ---

    suspend fun saveProduct(
        existingId: String?,
        name: String,
        sku: String,
        unit: String,
        category: String = "",
        subGroup: String = "",
        location: String = "",
        purchaseRate: Double,
        sellingRate: Double,
        gstPercent: Double = 0.0,
        stockQty: Double,
        minAlertLevel: Double,
        description: String = "",
        photoBase64: String = "",
        previousStockQty: Double? = null
    ): Result<String> {
        val trimmedName = name.trim()
        val trimmedSku = sku.trim()
        val trimmedUnit = unit.trim().ifBlank { "Pcs" }
        val trimmedCategory = normalizeCatalogFolderPath(category)
        val trimmedSubGroup = subGroup.trim().take(60)
        val trimmedLocation = location.trim().take(80)
        val clampedGstPercent = roundCurrency(gstPercent.coerceIn(0.0, 100.0))
        val cleanDescription = description.trim().take(500)
        val cleanPhoto = photoBase64.trim().take(400_000)
        return try {
            val (uid, userName) = requireSignedInUser()
            require(trimmedName.length in 1..120) { "Product name must be 1 to 120 characters." }
            require(trimmedSku.length <= 60) { "SKU is too long (max 60 chars)." }
            require(trimmedUnit.length in 1..20) { "Unit must be 1 to 20 characters." }
            require(purchaseRate in 0.0..100_000_000.0) { "Purchase rate must be 0 or greater." }
            require(sellingRate in 0.0..100_000_000.0) { "Selling rate must be 0 or greater." }
            require(stockQty in -100_000_000.0..100_000_000.0) { "Stock quantity out of bounds." }
            require(minAlertLevel in 0.0..100_000_000.0) { "Minimum alert level must be 0 or greater." }

            val roundedStock = roundCurrency(stockQty)
            val nowTs = Timestamp.now()
            val isNew = existingId.isNullOrBlank()
            val targetId = existingId?.takeIf { it.isNotBlank() } ?: PrimaryDataStore.generateId("prd")
            val existing = PrimaryDataStore.products.value.firstOrNull { it.id == targetId }
            val preservedPhoto = cleanPhoto.ifBlank { existing?.photoBase64.orEmpty() }

            val product = Product(
                id = targetId,
                createdByUid = existing?.createdByUid?.ifBlank { uid } ?: uid,
                name = trimmedName,
                sku = trimmedSku,
                unit = trimmedUnit,
                category = trimmedCategory,
                subGroup = trimmedSubGroup,
                location = trimmedLocation,
                purchaseRate = roundCurrency(purchaseRate),
                sellingRate = roundCurrency(sellingRate),
                gstPercent = clampedGstPercent,
                stockQty = roundedStock,
                minAlertLevel = roundCurrency(minAlertLevel),
                description = cleanDescription,
                photoBase64 = preservedPhoto,
                createdAt = existing?.createdAt ?: nowTs,
                updatedAt = nowTs
            )
            PrimaryDataStore.upsertProducts(listOf(product), isUpdate = !isNew)
            if (preservedPhoto.isNotBlank()) {
                PrimaryDataStore.persistNow()
            }

            if (isNew && roundedStock != 0.0) {
                PrimaryDataStore.upsertStockMovement(
                    StockMovement(
                        id = PrimaryDataStore.generateId("stk"),
                        productId = targetId,
                        productName = trimmedName,
                        sku = trimmedSku,
                        unit = trimmedUnit,
                        changeQty = roundedStock,
                        movementType = StockMovementType.INITIAL_STOCK.name,
                        reason = "Opening stock added",
                        performedByUid = uid,
                        performedByName = userName,
                        createdAt = nowTs
                    )
                )
            } else if (!isNew) {
                val stockDelta = previousStockQty?.let { roundCurrency(roundedStock - it) } ?: 0.0
                if (stockDelta != 0.0) {
                    PrimaryDataStore.upsertStockMovement(
                        StockMovement(
                            id = PrimaryDataStore.generateId("stk"),
                            productId = targetId,
                            productName = trimmedName,
                            sku = trimmedSku,
                            unit = trimmedUnit,
                            changeQty = stockDelta,
                            movementType = StockMovementType.AUDIT_ADJUST.name,
                            reason = "Catalog stock level updated",
                            performedByUid = uid,
                            performedByName = userName,
                            createdAt = nowTs
                        )
                    )
                }
            }
            Result.success(targetId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createCatalogFolder(
        parentPath: String?,
        rawFolderName: String
    ): Result<String> = try {
        val (uid, _) = requireSignedInUser()
        val cleanName = normalizeCatalogFolderPath(rawFolderName)
        require(cleanName.isNotEmpty()) { "Folder name cannot be empty." }
        val cleanParent = parentPath?.let { normalizeCatalogFolderPath(it) }.orEmpty()
        val fullPath = if (cleanParent.isBlank()) {
            cleanName
        } else {
            normalizeCatalogFolderPath("$cleanParent$CATALOG_FOLDER_SEP$cleanName")
        }
        require(fullPath.length in 1..240) { "Folder path is too long (max 240 chars)." }
        val nowTs = Timestamp.now()
        val foldersToSave = catalogFolderAncestors(fullPath).map { ancestorPath ->
            CatalogFolder(
                id = catalogFolderDocId(ancestorPath),
                path = ancestorPath,
                createdByUid = uid,
                createdAt = nowTs,
                updatedAt = nowTs
            )
        }
        PrimaryDataStore.upsertCatalogFolders(foldersToSave)
        Result.success(fullPath)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun moveProductsToFolder(
        products: List<Product>,
        targetFolderPath: String
    ): Result<Int> = try {
        val (uid, _) = requireSignedInUser()
        val cleanTarget = normalizeCatalogFolderPath(targetFolderPath)
        val validProducts = products.filter { it.id.isNotBlank() }
        if (validProducts.isEmpty()) {
            Result.success(0)
        } else {
            val nowTs = Timestamp.now()
            if (cleanTarget.isNotBlank()) {
                val foldersToEnsure = catalogFolderAncestors(cleanTarget).map { ancestorPath ->
                    CatalogFolder(
                        id = catalogFolderDocId(ancestorPath),
                        path = ancestorPath,
                        createdByUid = uid,
                        createdAt = nowTs,
                        updatedAt = nowTs
                    )
                }
                PrimaryDataStore.upsertCatalogFolders(foldersToEnsure)
            }
            val updated = validProducts.map { prod ->
                prod.copy(
                    category = cleanTarget,
                    subGroup = "",
                    updatedAt = nowTs
                )
            }
            PrimaryDataStore.upsertProducts(updated, isUpdate = true)
            Result.success(updated.size)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun renameItemGroup(
        oldGroupName: String,
        newGroupName: String
    ): Result<Int> {
        val cleanOld = normalizeCatalogFolderPath(oldGroupName).ifBlank { oldGroupName.trim() }
        val cleanNew = normalizeCatalogFolderPath(newGroupName)
        return try {
            val (uid, _) = requireSignedInUser()
            require(cleanNew.isNotEmpty() || newGroupName.trim().equals("General", ignoreCase = true)) {
                "Folder name cannot be empty."
            }
            val normalizedNew = cleanNew
            val nowTs = Timestamp.now()
            val matching = PrimaryDataStore.products.value.filter { prod ->
                val eff = prod.effectiveGroup()
                eff.equals(cleanOld, ignoreCase = true) ||
                    eff.startsWith("$cleanOld$CATALOG_FOLDER_SEP", ignoreCase = true)
            }
            if (matching.isNotEmpty()) {
                val updated = matching.map { prod ->
                    val eff = prod.effectiveGroup()
                    val newPath = if (eff.equals(cleanOld, ignoreCase = true)) {
                        normalizedNew
                    } else {
                        val suffix = eff.substring(cleanOld.length)
                        normalizeCatalogFolderPath("$normalizedNew$suffix")
                    }
                    prod.copy(
                        category = newPath,
                        updatedAt = nowTs
                    )
                }
                PrimaryDataStore.upsertProducts(updated, isUpdate = true)
            }
            // Also rename any matching/descendant persisted CatalogFolder entries
            val matchingFolders = PrimaryDataStore.catalogFolders.value.filter { folder ->
                isSameOrDescendantFolder(folder.normalizedPath(), cleanOld)
            }
            if (matchingFolders.isNotEmpty() || normalizedNew.isNotBlank()) {
                val oldFolderIds = matchingFolders.map { it.effectiveId() }
                val newFolders = LinkedHashMap<String, CatalogFolder>()
                if (normalizedNew.isNotBlank()) {
                    catalogFolderAncestors(normalizedNew).forEach { anc ->
                        val docId = catalogFolderDocId(anc)
                        newFolders[docId] = CatalogFolder(
                            id = docId,
                            path = anc,
                            createdByUid = uid,
                            createdAt = nowTs,
                            updatedAt = nowTs
                        )
                    }
                }
                matchingFolders.forEach { folder ->
                    val oldPath = folder.normalizedPath()
                    val suffix = if (oldPath.length > cleanOld.length) oldPath.substring(cleanOld.length) else ""
                    val remapped = normalizeCatalogFolderPath("$normalizedNew$suffix")
                    if (remapped.isNotBlank()) {
                        catalogFolderAncestors(remapped).forEach { anc ->
                            val docId = catalogFolderDocId(anc)
                            newFolders[docId] = CatalogFolder(
                                id = docId,
                                path = anc,
                                createdByUid = uid,
                                createdAt = folder.createdAt ?: nowTs,
                                updatedAt = nowTs
                            )
                        }
                    }
                }
                if (newFolders.isNotEmpty()) {
                    PrimaryDataStore.upsertCatalogFolders(newFolders.values.toList())
                }
                val toDelete = oldFolderIds.filterNot { it in newFolders.keys }
                if (toDelete.isNotEmpty()) {
                    PrimaryDataStore.deleteCatalogFolders(toDelete)
                }
            }
            Result.success(matching.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun renameItemSubGroup(
        groupName: String,
        oldSubGroupName: String,
        newSubGroupName: String
    ): Result<Int> {
        val cleanGroup = groupName.trim()
        val cleanOldSub = oldSubGroupName.trim()
        val cleanNewSub = newSubGroupName.trim().take(60)
        return try {
            requireSignedInUser()
            val normalizedNewSub = if (cleanNewSub.equals("General", ignoreCase = true)) "" else cleanNewSub
            val nowTs = Timestamp.now()
            val matching = PrimaryDataStore.products.value.filter {
                it.effectiveGroup().equals(cleanGroup, ignoreCase = true) &&
                    it.effectiveSubGroup().equals(cleanOldSub, ignoreCase = true)
            }
            if (matching.isNotEmpty()) {
                val updated = matching.map { prod ->
                    prod.copy(
                        subGroup = normalizedNewSub,
                        updatedAt = nowTs
                    )
                }
                PrimaryDataStore.upsertProducts(updated, isUpdate = true)
            }
            Result.success(matching.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateProductGroup(
        product: Product,
        newGroupName: String,
        newSubGroupName: String
    ): Result<Unit> {
        return try {
            val (uid, _) = requireSignedInUser()
            require(product.id.isNotBlank()) { "Product ID cannot be blank." }
            val normalizedGroup = normalizeCatalogFolderPath(newGroupName)
            val cleanSubGroup = newSubGroupName.trim().take(60)
            val normalizedSubGroup = if (cleanSubGroup.equals("General", ignoreCase = true)) "" else cleanSubGroup
            val nowTs = Timestamp.now()
            if (normalizedGroup.isNotBlank()) {
                val foldersToEnsure = catalogFolderAncestors(normalizedGroup).map { ancestorPath ->
                    CatalogFolder(
                        id = catalogFolderDocId(ancestorPath),
                        path = ancestorPath,
                        createdByUid = uid,
                        createdAt = nowTs,
                        updatedAt = nowTs
                    )
                }
                PrimaryDataStore.upsertCatalogFolders(foldersToEnsure)
            }
            val updated = product.copy(
                category = normalizedGroup,
                subGroup = normalizedSubGroup,
                updatedAt = nowTs
            )
            PrimaryDataStore.upsertProducts(listOf(updated), isUpdate = true)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adjustProductStock(
        product: Product,
        deltaQty: Double,
        reason: String = ""
    ): Result<Unit> = try {
        val (uid, userName) = requireSignedInUser()
        require(product.id.isNotBlank()) { "Product ID cannot be blank." }
        val roundedDelta = roundCurrency(deltaQty)
        require(roundedDelta != 0.0) { "Adjustment quantity cannot be zero." }
        require(roundedDelta in -100_000_000.0..100_000_000.0) { "Adjustment quantity out of bounds." }

        val movementType = if (roundedDelta > 0.0) StockMovementType.RESTOCK else StockMovementType.DEDUCT
        val cleanReason = reason.trim().take(240).ifBlank {
            if (roundedDelta > 0.0) "Manual stock addition" else "Manual stock deduction"
        }
        val existing = PrimaryDataStore.products.value.firstOrNull { it.id == product.id } ?: product
        val nowTs = Timestamp.now()
        PrimaryDataStore.upsertProducts(
            items = listOf(
                existing.copy(
                    stockQty = roundCurrency(existing.stockQty + roundedDelta),
                    updatedAt = nowTs
                )
            ),
            isUpdate = true,
            stockOnly = true
        )
        PrimaryDataStore.upsertStockMovement(
            StockMovement(
                id = PrimaryDataStore.generateId("stk"),
                productId = product.id,
                productName = product.name.trim().take(120).ifBlank { "Item" },
                sku = product.sku.trim().take(60),
                unit = product.unit.trim().take(20).ifBlank { "Pcs" },
                changeQty = roundedDelta,
                movementType = movementType.name,
                reason = cleanReason,
                performedByUid = uid,
                performedByName = userName,
                createdAt = nowTs
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteProduct(productId: String): Result<Unit> = try {
        requireSignedInUser()
        require(productId.isNotBlank()) { "Product ID cannot be blank." }
        PrimaryDataStore.deleteProduct(productId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteProductsPermanently(productIds: List<String>): Result<Int> = try {
        requireSignedInUser()
        PrimaryDataStore.deleteProductsBatch(productIds)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun bulkImportProducts(
        items: List<MasterImportItem>,
        existingProducts: List<Product> = emptyList(),
        onProgress: (written: Int, totalToImport: Int) -> Unit = { _, _ -> }
    ): Result<BulkImportSummary> {
        if (items.isEmpty()) {
            return Result.success(BulkImportSummary(totalParsed = 0, newlyImported = 0, skippedExisting = 0))
        }
        return try {
            val (uid, _) = requireSignedInUser()
            val allExisting = existingProducts.ifEmpty { PrimaryDataStore.products.value }
            val existingIds = HashSet<String>(allExisting.size + 512)
            val existingNameKeys = HashSet<String>(allExisting.size + 512)

            allExisting.forEach { prod ->
                if (prod.id.isNotBlank()) existingIds.add(prod.id)
                val key = normalizePriceListKey(prod.name)
                if (key.isNotBlank()) existingNameKeys.add(key)
            }

            val pendingToCreate = ArrayList<MasterImportItem>(items.size)
            val seenBatchKeys = HashSet<String>(items.size)
            for (item in items) {
                val cleanName = item.name.trim().take(120)
                if (cleanName.isEmpty()) continue
                val key = normalizePriceListKey(cleanName)
                if (key.isEmpty()) continue
                if (item.docId != null && item.docId in existingIds) continue
                if (key in existingNameKeys) continue
                if (PrimaryDataStore.isPermanentlyDeletedProduct(item.docId.orEmpty(), key)) continue
                if (!seenBatchKeys.add(key)) continue
                pendingToCreate.add(item.copy(name = cleanName))
            }

            val totalToImport = pendingToCreate.size
            val skippedExisting = items.size - totalToImport
            if (totalToImport == 0) {
                onProgress(0, 0)
                return Result.success(
                    BulkImportSummary(
                        totalParsed = items.size,
                        newlyImported = 0,
                        skippedExisting = skippedExisting
                    )
                )
            }

            onProgress(0, totalToImport)
            val nowTs = Timestamp.now()
            var written = 0
            for (chunk in pendingToCreate.chunked(250)) {
                val batchProducts = chunk.map { item ->
                    val safeId = item.docId?.let(::sanitizeDocId) ?: PrimaryDataStore.generateId("prd")
                    Product(
                        id = safeId,
                        createdByUid = uid,
                        name = item.name.trim().take(120),
                        sku = item.sku.trim().take(60),
                        unit = MasterItemListImporter.normalizeUnit(item.unit),
                        category = item.category.trim().take(60),
                        subGroup = "",
                        location = "",
                        purchaseRate = 0.0,
                        sellingRate = 0.0,
                        gstPercent = 0.0,
                        stockQty = 0.0,
                        minAlertLevel = 5.0,
                        description = item.description.trim().take(500),
                        photoBase64 = "",
                        createdAt = nowTs,
                        updatedAt = nowTs
                    )
                }
                PrimaryDataStore.upsertProducts(batchProducts)
                written += batchProducts.size
                onProgress(written, totalToImport)
            }

            Result.success(
                BulkImportSummary(
                    totalParsed = items.size,
                    newlyImported = written,
                    skippedExisting = skippedExisting
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * One-time replacement of the entire Item Catalogue with the new bundled V2 item list.
     * - Permanently deletes ALL old catalog items from Local + Firebase (+ Supabase/MySQL).
     * - Uploads the new V2 catalog items via fast Firestore batch writes.
     * - Marks cloud `catalog_meta/item_catalog_state` to [MasterItemListImporter.CATALOG_VERSION]
     *   so replacement runs ONCE across all devices and never repeats or resurrects deleted items.
     * - NEVER reads, modifies, or deletes any Order, Estimate, Party, Payment, or Delivery record.
     */
    suspend fun replaceCatalogWithBundledMasterV2(
        items: List<MasterImportItem>,
        onProgress: (written: Int, totalToImport: Int) -> Unit = { _, _ -> }
    ): Result<Int> {
        if (items.isEmpty()) return Result.success(0)
        return try {
            val (uid, _) = requireSignedInUser()
            // Pull latest cloud tombstones first so manually deleted items never reappear
            FirestoreDualBridge.fetchAllDeletedProductTombstones().onSuccess { (ids, keys) ->
                PrimaryDataStore.registerCloudProductTombstones(ids, keys)
            }

            val existingProducts = PrimaryDataStore.products.value
            val existingById = existingProducts.associateBy { it.id }
            val nowTs = Timestamp.now()
            val seenKeys = HashSet<String>(items.size)
            val newProducts = ArrayList<Product>(items.size + 32)

            for (item in items) {
                val cleanName = item.name.trim().take(120)
                if (cleanName.isEmpty()) continue
                val key = normalizePriceListKey(cleanName)
                if (key.isEmpty() || !seenKeys.add(key)) continue
                val safeId = item.docId?.let(::sanitizeDocId) ?: PrimaryDataStore.generateId("prd")
                if (PrimaryDataStore.isPermanentlyDeletedProduct(safeId, key)) continue
                val prev = existingById[safeId]
                newProducts.add(
                    Product(
                        id = safeId,
                        createdByUid = prev?.createdByUid?.ifBlank { uid } ?: uid,
                        name = prev?.name?.trim()?.takeIf { it.isNotBlank() }?.take(120) ?: cleanName,
                        sku = prev?.sku?.trim()?.ifBlank { item.sku.trim() }?.take(60) ?: item.sku.trim().take(60),
                        unit = prev?.unit?.trim()?.takeIf { it.isNotBlank() }?.take(20)
                            ?: MasterItemListImporter.normalizeUnit(item.unit),
                        category = prev?.category?.trim()?.ifBlank { item.category.trim() }?.take(60)
                            ?: item.category.trim().take(60),
                        subGroup = "",
                        location = prev?.location?.trim()?.take(80).orEmpty(),
                        purchaseRate = prev?.purchaseRate ?: 0.0,
                        sellingRate = prev?.sellingRate ?: 0.0,
                        gstPercent = prev?.gstPercent ?: 0.0,
                        stockQty = prev?.stockQty ?: 0.0,
                        minAlertLevel = prev?.minAlertLevel ?: 5.0,
                        description = prev?.description?.trim()?.ifBlank { item.description.trim() }?.take(500)
                            ?: item.description.trim().take(500),
                        photoBase64 = prev?.photoBase64.orEmpty(),
                        createdAt = prev?.createdAt ?: nowTs,
                        updatedAt = nowTs
                    )
                )
            }

            // Preserve any brand-new items recently added inside the NEW ITEM inbox folder
            existingProducts.forEach { prod ->
                if (prod.id.isBlank() || prod.name.isBlank()) return@forEach
                if (MasterItemListImporter.isLegacyRetiredProductId(prod.id)) return@forEach
                if (isEmployeeNewItemFolder(prod.category)) {
                    val key = normalizePriceListKey(prod.name)
                    if (!PrimaryDataStore.isPermanentlyDeletedProduct(prod.id, key) && seenKeys.add(key)) {
                        newProducts.add(prod)
                    }
                }
            }

            PrimaryDataStore.replaceAllProductsCatalog(
                newProducts = newProducts,
                onProgress = onProgress
            ).getOrThrow()
            FirestoreDualBridge.setCatalogVersion(
                version = MasterItemListImporter.CATALOG_VERSION,
                itemCount = newProducts.size
            ).getOrThrow()
            Result.success(newProducts.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun bulkUpdateProductDescriptions(
        updates: Map<String, String>,
        onProgress: (updated: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<Int> {
        val currentById = PrimaryDataStore.products.value.associateBy { it.id }
        val nowTs = Timestamp.now()
        val modified = updates.entries.mapNotNull { (id, desc) ->
            val cleanId = sanitizeDocId(id) ?: return@mapNotNull null
            val cleanDesc = desc.trim().take(500)
            val existing = currentById[cleanId]
            if (existing == null || cleanDesc.isEmpty()) null else existing.copy(description = cleanDesc, updatedAt = nowTs)
        }
        if (modified.isEmpty()) return Result.success(0)
        return try {
            requireSignedInUser()
            val total = modified.size
            onProgress(0, total)
            var updated = 0
            for (chunk in modified.chunked(250)) {
                PrimaryDataStore.upsertProducts(chunk)
                updated += chunk.size
                onProgress(updated, total)
            }
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun bulkImportParties(
        parties: List<MasterImportParty>,
        existingParties: List<Party> = emptyList(),
        onProgress: (written: Int, totalToImport: Int) -> Unit = { _, _ -> }
    ): Result<BulkImportSummary> {
        if (parties.isEmpty()) {
            return Result.success(BulkImportSummary(totalParsed = 0, newlyImported = 0, skippedExisting = 0))
        }
        return try {
            val (uid, userName) = requireSignedInUser()
            val allExisting = existingParties.ifEmpty { PrimaryDataStore.parties.value }
            val existingIds = HashSet<String>(allExisting.size + 512)
            val existingNameKeys = HashSet<String>(allExisting.size + 512)

            allExisting.forEach { party ->
                if (party.id.isNotBlank()) existingIds.add(party.id)
                val key = normalizePriceListKey(party.name)
                if (key.isNotBlank()) existingNameKeys.add(key)
            }

            val pendingToCreate = ArrayList<MasterImportParty>(parties.size)
            val seenBatchKeys = HashSet<String>(parties.size)
            for (party in parties) {
                val cleanName = party.name.trim().take(120)
                if (cleanName.isEmpty()) continue
                val key = normalizePriceListKey(cleanName)
                if (key.isEmpty()) continue
                if (party.docId != null && party.docId in existingIds) continue
                if (key in existingNameKeys) continue
                if (!seenBatchKeys.add(key)) continue
                pendingToCreate.add(party.copy(name = cleanName))
            }

            val totalToImport = pendingToCreate.size
            val skippedExisting = parties.size - totalToImport
            if (totalToImport == 0) {
                onProgress(0, 0)
                return Result.success(
                    BulkImportSummary(
                        totalParsed = parties.size,
                        newlyImported = 0,
                        skippedExisting = skippedExisting
                    )
                )
            }

            onProgress(0, totalToImport)
            val nowTs = Timestamp.now()
            var written = 0
            for (chunk in pendingToCreate.chunked(250)) {
                val batchParties = chunk.map { party ->
                    val safeId = party.docId?.let(::sanitizeDocId) ?: PrimaryDataStore.generateId("pty")
                    val cleanCity = PartyCityResolver.normalizeCity(party.city).ifBlank {
                        PartyCityResolver.detectCity(
                            address = party.gstOrAddress,
                            partyName = party.name,
                            transportName = party.transportName
                        )
                    }.take(60)
                    Party(
                        id = safeId,
                        createdByUid = uid,
                        createdByName = userName.take(120),
                        name = party.name.trim().take(120),
                        mobile = party.mobile.trim().take(20),
                        gstOrAddress = party.gstOrAddress.trim().take(300),
                        city = cleanCity,
                        transportName = party.transportName.trim().take(120),
                        partyType = party.partyType.name,
                        openingBalance = 0.0,
                        createdAt = nowTs,
                        updatedAt = nowTs
                    )
                }
                PrimaryDataStore.upsertParties(batchParties)
                written += batchParties.size
                onProgress(written, totalToImport)
            }

            Result.success(
                BulkImportSummary(
                    totalParsed = parties.size,
                    newlyImported = written,
                    skippedExisting = skippedExisting
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- DEDICATED PRICE LIST OPERATIONS ---

    suspend fun savePriceListItem(
        existingId: String?,
        name: String,
        category: String = "",
        subGroup: String = "",
        unit: String,
        rate: Double,
        gstPercent: Double = 0.0,
        mrp: Double = 0.0,
        minOrderQty: String = "",
        description: String = "",
        photoBase64: String = ""
    ): Result<String> {
        val trimmedName = name.trim()
        val normalizedKey = normalizePriceListKey(trimmedName)
        val trimmedCategory = category.trim().take(60)
        val trimmedSubGroup = subGroup.trim().take(60)
        val trimmedUnit = unit.trim().ifBlank { "Pcs" }.take(20)
        val clampedGst = roundCurrency(gstPercent.coerceIn(0.0, 100.0))
        val clampedRate = roundCurrency(rate)
        val clampedMrp = roundCurrency(mrp.coerceIn(0.0, 100_000_000.0))
        val trimmedMoq = minOrderQty.trim().take(40)
        val trimmedDesc = description.trim().take(500)
        val cleanPhoto = photoBase64.trim().take(400_000)
        return try {
            val (uid, _) = requireSignedInUser()
            require(trimmedName.length in 1..120) { "Item name must be 1 to 120 characters." }
            require(normalizedKey.length in 1..120) { "Enter a valid item name." }
            require(trimmedUnit.length in 1..20) { "Unit must be 1 to 20 characters." }
            require(clampedRate in 0.0..100_000_000.0) { "Rate must be 0 or greater." }

            val duplicate = PrimaryDataStore.priceListItems.value.firstOrNull {
                it.effectiveNameKey() == normalizedKey && it.id != existingId
            }
            if (duplicate != null) {
                throw IllegalArgumentException(
                    "Duplicate entry: \"${duplicate.name.ifBlank { trimmedName }}\" already exists in the Price List."
                )
            }

            val nowTs = Timestamp.now()
            val targetId = existingId?.takeIf { it.isNotBlank() } ?: PrimaryDataStore.generateId("pli")
            val existing = PrimaryDataStore.priceListItems.value.firstOrNull { it.id == targetId }
            val preservedPhoto = cleanPhoto.ifBlank { existing?.photoBase64.orEmpty() }
            val item = PriceListItem(
                id = targetId,
                createdByUid = existing?.createdByUid?.ifBlank { uid } ?: uid,
                name = trimmedName,
                nameKey = normalizedKey,
                category = trimmedCategory,
                subGroup = trimmedSubGroup,
                unit = trimmedUnit,
                rate = clampedRate,
                gstPercent = clampedGst,
                mrp = clampedMrp,
                minOrderQty = trimmedMoq,
                description = trimmedDesc,
                photoBase64 = preservedPhoto,
                createdAt = existing?.createdAt ?: nowTs,
                updatedAt = nowTs
            )
            PrimaryDataStore.upsertPriceListItems(listOf(item), isUpdate = !existingId.isNullOrBlank())
            if (preservedPhoto.isNotBlank()) {
                PrimaryDataStore.persistNow()
            }
            Result.success(targetId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePriceListItem(itemId: String): Result<Unit> = try {
        requireSignedInUser()
        require(itemId.isNotBlank()) { "Price list item ID cannot be blank." }
        PrimaryDataStore.deletePriceListItem(itemId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- ITEM GROUP COVER PHOTOS ---

    suspend fun saveItemGroupPhoto(
        groupName: String,
        photoBase64: String
    ): Result<String> {
        val trimmedGroup = groupName.trim().ifBlank { "General" }.take(60)
        val groupKey = normalizeItemGroupPhotoKey(trimmedGroup)
        val cleanPhoto = photoBase64.trim().take(400_000)
        return try {
            val (uid, _) = requireSignedInUser()
            require(trimmedGroup.length in 1..60) { "Group name must be 1 to 60 characters." }
            require(cleanPhoto.isNotBlank() && cleanPhoto.length <= 400_000) {
                "Please capture or pick a valid photo."
            }
            val nowTs = Timestamp.now()
            PrimaryDataStore.upsertItemGroupPhoto(
                ItemGroupPhoto(
                    id = groupKey,
                    groupName = trimmedGroup,
                    photoBase64 = cleanPhoto,
                    updatedByUid = uid,
                    createdAt = nowTs,
                    updatedAt = nowTs
                )
            )
            PrimaryDataStore.persistNow()
            Result.success(groupKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteItemGroupPhoto(groupName: String): Result<Unit> =
        Result.failure(IllegalStateException("Once added, group photo cannot be deleted."))

    // --- ORDER OPERATIONS (DELEGATED TO OrderRepository) ---

    suspend fun getOrderById(orderId: String): Result<Order?> = orderRepository.getOrderById(orderId)

    suspend fun storeOrder(order: Order): Result<String> = orderRepository.storeOrder(order)

    suspend fun createOrderWithStockDeduction(
        orderNumber: String,
        party: Party,
        documentType: OrderDocumentType = OrderDocumentType.ORDER,
        orderLocation: String = "",
        transportName: String = "",
        orderDateMillis: Long,
        status: OrderStatus,
        items: List<OrderLineItem>,
        taxPercent: Double,
        gstInclusive: Boolean = false,
        discountAmount: Double,
        advancePaid: Double,
        advancePaymentMode: PaymentMode,
        notes: String,
        photoBase64: String = "",
        photoBase64List: List<String> = emptyList()
    ): Result<String> = orderRepository.createOrderWithStockDeduction(
        orderNumber = orderNumber,
        party = party,
        documentType = documentType,
        orderLocation = orderLocation,
        transportName = transportName,
        orderDateMillis = orderDateMillis,
        status = status,
        items = items,
        taxPercent = taxPercent,
        gstInclusive = gstInclusive,
        discountAmount = discountAmount,
        advancePaid = advancePaid,
        advancePaymentMode = advancePaymentMode,
        notes = notes,
        photoBase64 = photoBase64,
        photoBase64List = photoBase64List
    )

    suspend fun convertEstimateToOrder(estimate: Order, newOrderNumber: String): Result<String> =
        orderRepository.convertEstimateToOrder(estimate, newOrderNumber)

    suspend fun convertPiToOrder(piOrder: Order, newOrderNumber: String): Result<String> =
        orderRepository.convertPiToOrder(piOrder, newOrderNumber)

    suspend fun updateOrderStatus(orderId: String, newStatus: OrderStatus): Result<Unit> =
        orderRepository.updateOrderStatus(orderId, newStatus)

    suspend fun updateOrderNotes(orderId: String, notes: String): Result<Unit> =
        orderRepository.updateOrderNotes(orderId, notes)

    suspend fun updateOrderLocation(orderId: String, orderLocation: String): Result<Unit> =
        orderRepository.updateOrderLocation(orderId, orderLocation)

    suspend fun updateOrderPhotos(orderId: String, photosBase64: List<String>): Result<Unit> =
        orderRepository.updateOrderPhotos(orderId, photosBase64)

    suspend fun updateOrderPhoto(orderId: String, photoBase64: String): Result<Unit> =
        orderRepository.updateOrderPhoto(orderId, photoBase64)

    suspend fun deleteOrder(orderId: String): Result<Unit> =
        orderRepository.deleteOrder(orderId)

    // --- PAYMENT OPERATIONS ---

    suspend fun recordPayment(
        party: Party,
        amount: Double,
        paymentMode: PaymentMode,
        paymentDateMillis: Long,
        referenceNote: String,
        orderId: String = "",
        orderNumber: String = ""
    ): Result<String> = try {
        val (uid, userName) = requireSignedInUser()
        require(party.id.isNotBlank()) { "Please select a valid party." }
        require(amount > 0.0 && amount <= 1_000_000_000.0) { "Payment amount must be greater than ₹0." }
        require(paymentDateMillis > 0L) { "Invalid payment date." }

        val paymentId = PrimaryDataStore.generateId("pay")
        val nowTs = Timestamp.now()
        val payment = Payment(
            id = paymentId,
            createdByUid = uid,
            createdByName = userName,
            partyId = party.id,
            partyName = party.name.trim().take(120),
            orderId = orderId.trim().take(128),
            orderNumber = orderNumber.trim().take(40),
            amount = roundCurrency(amount),
            paymentMode = paymentMode.name,
            paymentDateMillis = paymentDateMillis,
            referenceNote = referenceNote.trim().take(240),
            createdAt = nowTs,
            updatedAt = nowTs
        )
        PrimaryDataStore.upsertPayments(listOf(payment))
        Result.success(paymentId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deletePayment(paymentId: String): Result<Unit> = try {
        requireSignedInUser()
        require(paymentId.isNotBlank()) { "Payment ID cannot be blank." }
        PrimaryDataStore.deletePayment(paymentId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- JSON / SUPABASE BACKUP RESTORE (ADMIN ONLY) ---

    suspend fun restoreBackup(backup: BackupPayload): Result<Int> = try {
        val (uid, userName) = requireSignedInUser()
        val nowTs = Timestamp.now()

        val safePartyIdMap = mutableMapOf<String, String>()
        val restoredParties = backup.parties.mapNotNull { party ->
            val name = party.name.trim().take(120)
            if (name.isEmpty()) return@mapNotNull null
            val targetId = sanitizeDocId(party.id) ?: PrimaryDataStore.generateId("pty")
            if (party.id.isNotBlank()) safePartyIdMap[party.id] = targetId
            val restoredCity = PartyCityResolver.normalizeCity(party.city).ifBlank {
                PartyCityResolver.detectCity(
                    address = party.gstOrAddress,
                    partyName = name,
                    transportName = party.transportName
                )
            }.take(60)
            Party(
                id = targetId,
                createdByUid = party.createdByUid.ifBlank { uid },
                createdByName = party.createdByName.ifBlank { userName },
                name = name,
                mobile = party.mobile.trim().take(20),
                gstOrAddress = party.gstOrAddress.trim().take(300),
                city = restoredCity,
                transportName = party.transportName.trim().take(120),
                partyType = party.resolvedType().name,
                openingBalance = roundCurrency(party.openingBalance.coerceIn(-100_000_000.0, 100_000_000.0)),
                createdAt = party.createdAt ?: nowTs,
                updatedAt = nowTs
            )
        }

        val restoredProducts = backup.products.mapNotNull { product ->
            val name = product.name.trim().take(120)
            if (name.isEmpty()) return@mapNotNull null
            val docId = sanitizeDocId(product.id) ?: PrimaryDataStore.generateId("prd")
            Product(
                id = docId,
                createdByUid = product.createdByUid.ifBlank { uid },
                name = name,
                sku = product.sku.trim().take(60),
                unit = product.unit.trim().take(20).ifBlank { "Pcs" },
                category = product.category.trim().take(60),
                subGroup = product.subGroup.trim().take(60),
                location = product.location.trim().take(80),
                purchaseRate = roundCurrency(product.purchaseRate.coerceIn(0.0, 100_000_000.0)),
                sellingRate = roundCurrency(product.sellingRate.coerceIn(0.0, 100_000_000.0)),
                gstPercent = roundCurrency(product.gstPercent.coerceIn(0.0, 100.0)),
                stockQty = roundCurrency(product.stockQty.coerceIn(-100_000_000.0, 100_000_000.0)),
                minAlertLevel = roundCurrency(product.minAlertLevel.coerceIn(0.0, 100_000_000.0)),
                description = product.description.trim().take(500),
                photoBase64 = product.photoBase64.trim().take(400_000),
                createdAt = product.createdAt ?: nowTs,
                updatedAt = nowTs
            )
        }

        val seenPriceKeys = mutableSetOf<String>()
        val restoredPriceList = backup.priceListItems.mapNotNull { plItem ->
            val name = plItem.name.trim().take(120)
            val key = normalizePriceListKey(name)
            if (name.isEmpty() || !seenPriceKeys.add(key)) return@mapNotNull null
            val docId = sanitizeDocId(plItem.id) ?: PrimaryDataStore.generateId("pli")
            PriceListItem(
                id = docId,
                createdByUid = plItem.createdByUid.ifBlank { uid },
                name = name,
                nameKey = key,
                category = plItem.category.trim().take(60),
                subGroup = plItem.subGroup.trim().take(60),
                unit = plItem.unit.trim().take(20).ifBlank { "Pcs" },
                rate = roundCurrency(plItem.rate.coerceIn(0.0, 100_000_000.0)),
                gstPercent = roundCurrency(plItem.gstPercent.coerceIn(0.0, 100.0)),
                mrp = roundCurrency(plItem.mrp.coerceIn(0.0, 100_000_000.0)),
                minOrderQty = plItem.minOrderQty.trim().take(40),
                description = plItem.description.trim().take(500),
                photoBase64 = plItem.photoBase64.trim().take(400_000),
                createdAt = plItem.createdAt ?: nowTs,
                updatedAt = nowTs
            )
        }

        val restoredOrders = backup.orders.mapNotNull { order ->
            val mappedPartyId = safePartyIdMap[order.partyId] ?: sanitizeDocId(order.partyId) ?: return@mapNotNull null
            if (order.items.isEmpty()) return@mapNotNull null
            val docId = sanitizeDocId(order.id) ?: PrimaryDataStore.generateId("ord")
            Order(
                id = docId,
                createdByUid = order.createdByUid.ifBlank { uid },
                createdByName = order.createdByName.ifBlank { userName },
                orderNumber = order.orderNumber.trim().take(40).ifBlank { "BD-RESTORED" },
                documentType = order.resolvedDocumentType().name,
                partyId = mappedPartyId,
                partyName = order.partyName.trim().take(120).ifBlank { "Party" },
                partyMobile = order.partyMobile.trim().take(20),
                partyGstOrAddress = order.partyGstOrAddress.trim().take(300),
                orderLocation = order.orderLocation.trim().take(160),
                transportName = order.transportName.trim().take(120),
                orderDateMillis = maxOf(1L, order.orderDateMillis),
                status = order.resolvedStatus().name,
                items = order.items.take(50),
                subtotal = roundCurrency(maxOf(0.0, order.subtotal)),
                taxPercent = roundCurrency(order.taxPercent.coerceIn(0.0, 100.0)),
                taxAmount = roundCurrency(maxOf(0.0, order.taxAmount)),
                gstInclusive = false,
                discountAmount = roundCurrency(maxOf(0.0, order.discountAmount)),
                grandTotal = roundCurrency(maxOf(0.0, order.grandTotal)),
                advancePaid = roundCurrency(maxOf(0.0, order.advancePaid)),
                notes = order.notes.trim().take(500),
                photoBase64 = order.primaryPhotoBase64().take(400_000),
                photoBase64List = order.allPhotosBase64().map { it.take(400_000) },
                createdAt = order.createdAt ?: nowTs,
                updatedAt = nowTs
            )
        }

        val restoredPayments = backup.payments.mapNotNull { payment ->
            val mappedPartyId = safePartyIdMap[payment.partyId] ?: sanitizeDocId(payment.partyId) ?: return@mapNotNull null
            if (payment.amount <= 0.0) return@mapNotNull null
            val docId = sanitizeDocId(payment.id) ?: PrimaryDataStore.generateId("pay")
            Payment(
                id = docId,
                createdByUid = payment.createdByUid.ifBlank { uid },
                createdByName = payment.createdByName.ifBlank { userName },
                partyId = mappedPartyId,
                partyName = payment.partyName.trim().take(120).ifBlank { "Party" },
                orderId = payment.orderId.trim().take(128),
                orderNumber = payment.orderNumber.trim().take(40),
                amount = roundCurrency(payment.amount),
                paymentMode = payment.resolvedMode().name,
                paymentDateMillis = maxOf(1L, payment.paymentDateMillis),
                referenceNote = payment.referenceNote.trim().take(240),
                createdAt = payment.createdAt ?: nowTs,
                updatedAt = nowTs
            )
        }

        if (restoredParties.isNotEmpty()) PrimaryDataStore.upsertParties(restoredParties)
        if (restoredProducts.isNotEmpty()) PrimaryDataStore.upsertProducts(restoredProducts)
        if (restoredPriceList.isNotEmpty()) PrimaryDataStore.upsertPriceListItems(restoredPriceList)
        if (restoredOrders.isNotEmpty()) PrimaryDataStore.upsertOrders(restoredOrders)
        if (restoredPayments.isNotEmpty()) PrimaryDataStore.upsertPayments(restoredPayments)
        PrimaryDataStore.persistNow()

        val total = restoredParties.size + restoredProducts.size + restoredPriceList.size +
            restoredOrders.size + restoredPayments.size
        Result.success(total)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun sanitizeDocId(raw: String): String? {
        val cleaned = raw.trim()
        val regex = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
        return if (regex.matches(cleaned)) cleaned else null
    }
}
