package com.moveventory.app.billing

import android.content.Context
import com.amazon.device.iap.PurchasingListener
import com.amazon.device.iap.PurchasingService
import com.amazon.device.iap.model.*
import com.google.gson.Gson
import com.moveventory.app.BuildConfig
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.URI
import java.net.URL
import java.net.HttpURLConnection
import javax.net.ssl.HttpsURLConnection

enum class BillingMessage { UNAVAILABLE, READY, CHECKING, ACTIVE, RESTORING, RESTORED, NOT_OWNED, PENDING, FAILED, VERIFYING, RETRY, ALREADY_OWNED }
data class BillingState(val message: BillingMessage = BillingMessage.UNAVAILABLE, val price: String = "", val title: String = "",
    val premium: Boolean = false, val expiresAt: Long = 0, val productReady: Boolean = false, val busy: Boolean = false)

class AmazonBilling(context: Context, private val scope: CoroutineScope) : PurchasingListener {
    private val app = context.applicationContext
    private val cache = BillingCache(app)
    private val mutable = MutableStateFlow(BillingState())
    val state = mutable.asStateFlow()
    private var started = false
    private var initialized = false
    private var userId = ""
    private var generation = 0
    private var userRequest: RequestId? = null
    private var productRequest: RequestId? = null
    private var purchaseRequest: RequestId? = null
    private val updateRequests = mutableMapOf<RequestId, Int>()
    private val restoreReceipts = linkedMapOf<String, Receipt>()
    private var restoring = false
    private var receiptsFound = false
    private var stored: CachedPurchase? = null
    private val verification = Mutex()
    private var timeout: Job? = null
    private val configured = runCatching {
        val uri = URI(BuildConfig.BILLING_VERIFIER_URL)
        LeaseVerifier.decodePublicKey(BuildConfig.BILLING_PUBLIC_KEY)
        (uri.scheme == "https" || BuildConfig.DEBUG && uri.scheme == "http" && uri.host == "127.0.0.1") && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.fragment == null &&
            BuildConfig.BILLING_PUBLIC_KEY.isNotBlank() && app.assets.open("AppstoreAuthenticationKey.pem").use { it.available() > 0 }
    }.getOrDefault(false)

    fun isPremium() = state.value.premium && state.value.expiresAt > System.currentTimeMillis()

    fun start() {
        if (started) return
        started = true
        if (!configured) return
        try { PurchasingService.registerListener(app, this) } catch (_: Exception) { return }
        scope.launch {
            stored = withContext(Dispatchers.IO) { cache.read() }
            stored?.let { value ->
                if (userId.isBlank()) userId = value.userId
                activateCached(value)
            }
            initialized = true
            refresh()
            while (isActive) {
                delay(60_000)
                stored?.let { activateCached(it) }
            }
        }
    }

    private fun activateCached(value: CachedPurchase) {
        if (stored != value) return
        val epoch = generation
        val cacheRevision = cache.revision()
        val now = System.currentTimeMillis()
        val lease = runCatching {
            require(value.userId == userId && now + 60_000 >= value.highWater)
            LeaseVerifier.verify(value.token, BuildConfig.BILLING_PUBLIC_KEY, value.userId, value.receiptId, now, BuildConfig.DEBUG)
        }.getOrNull()
        mutable.update { it.copy(premium = lease?.active == true, expiresAt = lease?.expiresAt ?: 0) }
        if (lease != null && now > value.highWater) scope.launch {
            verification.withLock {
                if (epoch == generation && stored == value) {
                    val updated = value.copy(highWater = now)
                    runCatching { withContext(Dispatchers.IO) { cache.write(updated, cacheRevision) } }.onSuccess { written ->
                        if (written && epoch == generation && stored == value) stored = updated
                    }
                }
            }
        }
    }

    fun refresh(restore: Boolean = false) {
        if (!configured || !started || !initialized || purchaseRequest != null) return
        restoring = restore
        mutable.update { it.copy(message = if (restore) BillingMessage.RESTORING else BillingMessage.CHECKING, busy = true) }
        try {
            userRequest = PurchasingService.getUserData()
            timeout?.cancel()
            timeout = scope.launch { delay(30_000); mutable.update { it.copy(busy = false, productReady = false, message = BillingMessage.RETRY) } }
        } catch (_: Exception) { mutable.update { it.copy(busy = false, productReady = false, message = BillingMessage.UNAVAILABLE) } }
    }

    fun purchase() {
        if (!configured || !state.value.productReady || state.value.busy || userId.isBlank()) return
        mutable.update { it.copy(busy = true, message = BillingMessage.CHECKING) }
        try {
            purchaseRequest = PurchasingService.purchase(PremiumPolicy.SKU)
            timeout?.cancel()
            timeout = scope.launch {
                delay(120_000)
                purchaseRequest = null
                mutable.update { it.copy(busy = false, message = BillingMessage.RETRY) }
                refresh(true)
            }
        }
        catch (_: Exception) { mutable.update { it.copy(busy = false, message = BillingMessage.FAILED) } }
    }

    override fun onUserDataResponse(response: UserDataResponse) {
        if (response.requestId != userRequest) return
        userRequest = null
        if (response.requestStatus != UserDataResponse.RequestStatus.SUCCESSFUL || response.userData?.userId.isNullOrBlank()) {
            timeout?.cancel(); mutable.update { it.copy(busy = false, productReady = false, message = BillingMessage.UNAVAILABLE) }; return
        }
        val next = response.userData.userId
        if (next != userId) {
            generation++; stored = null; cache.clear()
            mutable.update { it.copy(premium = false, expiresAt = 0) }
        }
        generation++; updateRequests.clear(); restoreReceipts.clear()
        userId = next; receiptsFound = false
        try {
            productRequest = PurchasingService.getProductData(setOf(PremiumPolicy.SKU))
            updateRequests[PurchasingService.getPurchaseUpdates(true)] = generation
        } catch (_: Exception) { timeout?.cancel(); mutable.update { it.copy(busy = false, message = BillingMessage.UNAVAILABLE) } }
    }

    override fun onProductDataResponse(response: ProductDataResponse) {
        if (response.requestId != productRequest) return
        productRequest = null
        val product = response.productData?.get(PremiumPolicy.SKU)
        val valid = response.requestStatus == ProductDataResponse.RequestStatus.SUCCESSFUL && product != null && product.productType == ProductType.ENTITLED && !product.price.isNullOrBlank()
        mutable.update { it.copy(productReady = valid, price = if (valid) product!!.price else "", title = if (valid) product!!.title else "",
            message = if (!valid && !it.premium && !it.busy) BillingMessage.UNAVAILABLE else if (valid && it.message == BillingMessage.UNAVAILABLE) BillingMessage.READY else it.message) }
    }

    override fun onPurchaseResponse(response: PurchaseResponse) {
        if (response.requestId != purchaseRequest) return
        purchaseRequest = null; timeout?.cancel()
        when (response.requestStatus) {
            PurchaseResponse.RequestStatus.SUCCESSFUL -> {
                val receipt = response.receipt
                if (response.userData?.userId != userId || receipt == null || receipt.sku != PremiumPolicy.SKU || receipt.productType != ProductType.ENTITLED) {
                    mutable.update { it.copy(busy = false, message = BillingMessage.FAILED) }; return
                }
                verify(receipt, generation, false)
            }
            PurchaseResponse.RequestStatus.ALREADY_PURCHASED -> { mutable.update { it.copy(busy = false, message = BillingMessage.ALREADY_OWNED) }; refresh(true) }
            PurchaseResponse.RequestStatus.PENDING -> mutable.update { it.copy(busy = false, message = BillingMessage.PENDING) }
            else -> mutable.update { it.copy(busy = false, message = BillingMessage.FAILED) }
        }
    }

    override fun onPurchaseUpdatesResponse(response: PurchaseUpdatesResponse) {
        val epoch = updateRequests.remove(response.requestId) ?: return
        if (epoch != generation || response.userData?.userId != userId) return
        if (response.requestStatus != PurchaseUpdatesResponse.RequestStatus.SUCCESSFUL) {
            timeout?.cancel(); mutable.update { it.copy(busy = false, message = BillingMessage.RETRY) }; return
        }
        response.receipts.orEmpty().filter { it.sku == PremiumPolicy.SKU && it.productType == ProductType.ENTITLED }.forEach { restoreReceipts[it.receiptId] = it }
        val restore = restoring
        scope.launch {
            if (epoch != generation) return@launch
            if (response.hasMore()) {
                runCatching { updateRequests[PurchasingService.getPurchaseUpdates(false)] = epoch }
                    .onFailure { mutable.update { it.copy(busy = false, message = BillingMessage.RETRY) } }
            } else {
                timeout?.cancel()
                // Finish all pages before resolving ownership. An older canceled
                // receipt must not overwrite a later valid repurchase.
                val receipts = restoreReceipts.values.toList().sortedWith(compareBy<Receipt> { !it.isCanceled }.thenBy { it.purchaseDate?.time ?: 0L })
                receiptsFound = receipts.any { !it.isCanceled }
                for (receipt in receipts) verifyNow(receipt, epoch, restore)
                if (epoch != generation) return@launch
                if (!receiptsFound) {
                    stored = null; withContext(Dispatchers.IO) { cache.clear() }
                    mutable.update { it.copy(premium = false, expiresAt = 0, busy = false, message = if (restore) BillingMessage.NOT_OWNED else if (it.productReady) BillingMessage.READY else BillingMessage.UNAVAILABLE) }
                } else mutable.update { it.copy(busy = false) }
            }
        }
    }

    private fun verify(receipt: Receipt, epoch: Int, restore: Boolean) { scope.launch { verifyNow(receipt, epoch, restore) } }
    private suspend fun verifyNow(receipt: Receipt, epoch: Int, restore: Boolean) = verification.withLock {
        if (epoch != generation || userId.isBlank()) return@withLock
        val owner = userId
        val cacheRevision = cache.revision()
        mutable.update { it.copy(message = BillingMessage.VERIFYING, busy = true) }
        if (receipt.isCanceled) {
            // Restore can include an older refunded purchase alongside a newer
            // repurchase. Only revoke the lease belonging to this receipt.
            // SDK cancellation is sufficient to revoke; do not wait for RVS.
            if (stored == null || stored?.receiptId == receipt.receiptId) {
                stored = null
                withContext(Dispatchers.IO) { cache.clear() }
                if (epoch != generation || userId != owner) return@withLock
                mutable.update { it.copy(premium = false, expiresAt = 0) }
            }
            mutable.update { it.copy(busy = false, message = if (it.premium) BillingMessage.ACTIVE else BillingMessage.NOT_OWNED) }
            return@withLock
        }
        try {
            val token = withContext(Dispatchers.IO) { requestVerification(owner, receipt.receiptId) }
            val now = System.currentTimeMillis()
            val lease = LeaseVerifier.verify(token, BuildConfig.BILLING_PUBLIC_KEY, owner, receipt.receiptId, now, BuildConfig.DEBUG)
            if (epoch != generation || userId != owner) return@withLock
            val value = CachedPurchase(owner, receipt.receiptId, token, now)
            if (lease.active && !receipt.isCanceled) {
                val written = withContext(Dispatchers.IO) { cache.write(value, cacheRevision) }
                if (!written || epoch != generation || userId != owner) return@withLock
                stored = value
            } else { stored = null; withContext(Dispatchers.IO) { cache.clear() } }
            mutable.update { it.copy(premium = lease.active && !receipt.isCanceled, expiresAt = lease.expiresAt, busy = false,
                message = if (!lease.active || receipt.isCanceled) BillingMessage.NOT_OWNED else if (restore) BillingMessage.RESTORED else BillingMessage.ACTIVE) }
            if (lease.active && !receipt.isCanceled) PurchasingService.notifyFulfillment(receipt.receiptId, FulfillmentResult.FULFILLED)
        } catch (_: Exception) {
            if (epoch != generation || userId != owner) return@withLock
            // Keep only an already verified, unexpired lease during transient failures.
            stored?.let { activateCached(it) }
            mutable.update { it.copy(busy = false, message = BillingMessage.RETRY) }
        }
    }

    private fun requestVerification(owner: String, receipt: String): String {
        val connection = URL(BuildConfig.BILLING_VERIFIER_URL).openConnection() as HttpURLConnection
        require(connection is HttpsURLConnection || BuildConfig.DEBUG && connection.url.host == "127.0.0.1")
        try {
            connection.requestMethod = "POST"; connection.instanceFollowRedirects = false
            connection.connectTimeout = 10_000; connection.readTimeout = 10_000; connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            val bytes = Gson().toJson(mapOf("userId" to owner, "receiptId" to receipt, "sku" to PremiumPolicy.SKU)).toByteArray(Charsets.UTF_8)
            connection.setFixedLengthStreamingMode(bytes.size); connection.outputStream.use { it.write(bytes) }
            require(connection.responseCode == 200)
            val body = connection.inputStream.use { stream ->
                val output = java.io.ByteArrayOutputStream(); val buffer = ByteArray(1024)
                while (true) { val count = stream.read(buffer); if (count < 0) break; require(output.size() + count <= 16384); output.write(buffer, 0, count) }
                output.toString("UTF-8")
            }
            return com.google.gson.JsonParser.parseString(body).asJsonObject.get("token").asString
        } finally { connection.disconnect() }
    }

    fun clearLocal() {
        generation++; stored = null; userId = ""; userRequest = null; productRequest = null
        purchaseRequest = null; updateRequests.clear(); restoreReceipts.clear(); timeout?.cancel()
        cache.clear()
        mutable.update { it.copy(premium = false, expiresAt = 0, busy = false, message = if(it.productReady) BillingMessage.READY else BillingMessage.UNAVAILABLE) }
    }
}
