package com.habittracker.app.monetization

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.habittracker.app.config.AppConfig
import com.habittracker.app.service.SupabaseSyncService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SubscriptionManager(
    context: Context,
    private val syncService: SupabaseSyncService
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("habit_tracker_prefs", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _isSubscribed = MutableStateFlow(prefs.getBoolean("is_pro_subscribed", false))
    val isSubscribed: StateFlow<Boolean> = _isSubscribed.asStateFlow()

    private val _products = MutableStateFlow<List<ProductDetails>>(emptyList())
    val products: StateFlow<List<ProductDetails>> = _products.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    @Volatile
    private var hasStoreEntitlement: Boolean = prefs.getBoolean("is_pro_store", false)

    @Volatile
    private var hasRemoteEntitlement: Boolean = prefs.getBoolean("is_pro_remote", false)

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    init {
        connectAndRefresh()
    }

    fun connectAndRefresh(showFeedback: Boolean = false) {
        scope.launch {
            val remotePro = if (syncService.isAuthenticated) {
                val vipAllowlisted = AppConfig.isComplimentaryProEmail(syncService.currentUserEmail)
                val fetched = syncService.fetchProStatus()
                fetched || vipAllowlisted || syncService.isAdmin
            } else {
                false
            }
            hasRemoteEntitlement = remotePro
            recomputeSubscribedState(syncStoreToCloud = false)
            if (showFeedback) {
                _statusMessage.value = if (_isSubscribed.value) {
                    "Pro status active! All ads disabled."
                } else {
                    "No active Pro subscription or account grant found."
                }
            }
        }

        if (billingClient.isReady) {
            queryProducts()
            queryExistingPurchases()
            return
        }

        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryProducts()
                    queryExistingPurchases()
                }
            }

            override fun onBillingServiceDisconnected() {
                // Will reconnect on next refresh/purchase attempt
            }
        })
    }

    private fun queryProducts() {
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(AppConfig.PRO_MONTHLY_PRODUCT_ID)
                .setProductType(BillingClient.ProductType.SUBS)
                .build(),
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(AppConfig.PRO_YEARLY_PRODUCT_ID)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { result, details ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                _products.value = details
            }
        }
    }

    fun queryExistingPurchases() {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val active = purchases.any { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                purchases.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED && !it.isAcknowledged }
                    .forEach { acknowledge(it) }
                hasStoreEntitlement = active
                recomputeSubscribedState(syncStoreToCloud = active)
            }
        }
    }

    fun launchSubscription(activity: Activity, productId: String) {
        _statusMessage.value = null
        val details = _products.value.firstOrNull { it.productId == productId }
        if (details == null) {
            _statusMessage.value = "Subscriptions require Google Play Console setup ($productId)."
            connectAndRefresh()
            return
        }
        val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
        if (offerToken.isNullOrBlank()) {
            _statusMessage.value = "No active subscription offer found for $productId."
            return
        }

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()

        billingClient.launchBillingFlow(activity, flowParams)
    }

    fun restorePurchases() {
        _statusMessage.value = "Checking purchases & account status..."
        connectAndRefresh(showFeedback = true)
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (purchase in purchases) {
                if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                    if (!purchase.isAcknowledged) {
                        acknowledge(purchase)
                    }
                    hasStoreEntitlement = true
                    recomputeSubscribedState(syncStoreToCloud = true)
                    _statusMessage.value = "Pro subscription active! Ads removed."
                }
            }
        } else if (result.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) {
            _statusMessage.value = result.debugMessage.ifBlank { "Purchase could not be completed." }
        }
    }

    private fun acknowledge(purchase: Purchase) {
        val ackParams = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.acknowledgePurchase(ackParams) { }
    }

    private fun recomputeSubscribedState(syncStoreToCloud: Boolean) {
        val subscribed = hasStoreEntitlement || hasRemoteEntitlement
        _isSubscribed.value = subscribed
        prefs.edit()
            .putBoolean("is_pro_subscribed", subscribed)
            .putBoolean("is_pro_store", hasStoreEntitlement)
            .apply()
        if (syncStoreToCloud && hasStoreEntitlement && syncService.isConfigured && syncService.isAuthenticated) {
            scope.launch {
                syncService.syncProStatus(true)
            }
        }
    }
}
