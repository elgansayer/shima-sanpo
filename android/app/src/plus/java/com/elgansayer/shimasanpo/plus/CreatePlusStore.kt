package com.elgansayer.shimasanpo.plus

import android.app.Activity
import android.app.Application
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.elgansayer.shimasanpo.core.ai.AiFailure
import com.elgansayer.shimasanpo.core.ai.AiService
import com.elgansayer.shimasanpo.core.plus.Plus
import com.elgansayer.shimasanpo.data.SecretStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

fun createPlusStore(app: Application, secrets: SecretStore, scope: CoroutineScope): PlusStore? = PlayPlusStore(app, secrets, scope)

/**
 * The subscription through Google Play Billing. The purchase token is the key for the Plus server,
 * which checks it with Google at each use; the app only keeps it and confirms ("acknowledges") the purchase.
 */
private class PlayPlusStore(app: Application, private val secrets: SecretStore, private val scope: CoroutineScope) : PlusStore, PurchasesUpdatedListener {
    /** The screen that waits for the payment sheet; main thread only. */
    private var buyer: CompletableDeferred<Boolean>? = null
    private val client = BillingClient.newBuilder(app).setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()
    private val connecting = Mutex()

    /** Play calls this on the main thread, also when the screen that asked is gone. */
    override fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        val waiting = buyer
        scope.launch {
            try { val bought = settle(result, purchases.orEmpty()); waiting?.complete(bought) } catch (e: AiFailure) { waiting?.completeExceptionally(e) }
        }
    }

    private suspend fun settle(result: BillingResult, purchases: List<Purchase>): Boolean {
        when (result.responseCode) {
            BillingResponseCode.USER_CANCELED -> return false
            BillingResponseCode.ITEM_ALREADY_OWNED -> return refresh()
        }
        check(result)
        if (purchases.any { it.purchaseState == Purchase.PurchaseState.PENDING }) {
            throw AiFailure("Google Play is still waiting for your payment. When it is finished, come back here and tap Check again.")
        }
        return if (purchases.any { PLUS_PRODUCT in it.products }) keep(purchases) else refresh()
    }

    private suspend fun connect() = connecting.withLock {
        if (client.isReady) return@withLock
        val answer = CompletableDeferred<BillingResult>()
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) { answer.complete(result) }
            override fun onBillingServiceDisconnected() { answer.complete(BillingResult.newBuilder().setResponseCode(BillingResponseCode.SERVICE_DISCONNECTED).build()) }
        })
        check(answer.await())
    }

    private fun check(result: BillingResult) {
        when (result.responseCode) {
            BillingResponseCode.OK -> return
            BillingResponseCode.BILLING_UNAVAILABLE -> throw AiFailure("Google Play cannot take payments on this phone. Check that you are signed in to the Play Store.")
            BillingResponseCode.NETWORK_ERROR, BillingResponseCode.SERVICE_UNAVAILABLE, BillingResponseCode.SERVICE_DISCONNECTED ->
                throw AiFailure("Google Play could not be reached. Check your internet connection, then try again.")
            else -> throw AiFailure("Google Play had a problem (code ${result.responseCode}). Please try again later.")
        }
    }

    private suspend fun product(): ProductDetails? {
        connect()
        val wanted = QueryProductDetailsParams.Product.newBuilder().setProductId(PLUS_PRODUCT).setProductType(ProductType.SUBS).build()
        val found = client.queryProductDetails(QueryProductDetailsParams.newBuilder().setProductList(listOf(wanted)).build())
        check(found.billingResult)
        return found.productDetailsList?.firstOrNull()
    }

    override suspend fun offers(): List<PlusOffer> = product()?.subscriptionOfferDetails.orEmpty()
        // A plan and its free trial are two offers of one plan; Google lists the trial only to those who can have it.
        .groupBy { it.basePlanId }.values.map { plan -> plan.firstOrNull { it.trial() != null } ?: plan.first() }
        .mapNotNull { offer ->
            val lasting = offer.pricingPhases.pricingPhaseList.lastOrNull() ?: return@mapNotNull null
            PlusOffer(offer.offerToken, lasting.formattedPrice, Plus.period(lasting.billingPeriod), offer.trial()?.let { Plus.length(it.billingPeriod) })
        }

    private fun ProductDetails.SubscriptionOfferDetails.trial() = pricingPhases.pricingPhaseList.firstOrNull { it.priceAmountMicros == 0L }

    override suspend fun refresh(): Boolean {
        connect()
        val bought = client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(ProductType.SUBS).build())
        check(bought.billingResult)
        return keep(bought.purchasesList)
    }

    /** Saves and confirms the paid purchase, or forgets the old one when there is none. */
    private suspend fun keep(purchases: List<Purchase>): Boolean {
        val paid = purchases.firstOrNull { PLUS_PRODUCT in it.products && it.purchaseState == Purchase.PurchaseState.PURCHASED }
        withContext(Dispatchers.IO) {
            // Writing the same key again would stop a request that is running with it.
            if (secrets.get(AiService.PLUS.keyName) != paid?.purchaseToken) secrets.put(AiService.PLUS.keyName, paid?.purchaseToken)
        }
        // A failure here is no reason to stop the learner: the next opening of the app tries again.
        if (paid?.isAcknowledged == false) client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(paid.purchaseToken).build())
        return paid != null
    }

    override suspend fun buy(activity: Activity, offer: PlusOffer): Boolean {
        val product = product() ?: throw AiFailure("Google Play does not sell ${AiService.PLUS.label} here at the moment.")
        val item = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product).setOfferToken(offer.token).build()
        val answer = CompletableDeferred<Boolean>()
        withContext(Dispatchers.Main) {
            buyer?.cancel() // a sheet that never answered
            buyer = answer
            check(client.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(item)).build()))
        }
        return answer.await()
    }
}
