package com.elgansayer.shimasanpo.plus

import android.app.Activity

/** The subscription's product ID in the Play Console; server/server.mjs checks for the same one. */
const val PLUS_PRODUCT = "plus"

/** One way to subscribe, as Google Play sells it to this learner. */
data class PlusOffer(
    /** Names the offer to Google Play. */
    val token: String,
    /** With its currency, already formatted for the learner's country. */
    val price: String,
    /** "month", "year" or "3 months". */
    val period: String,
    /** "7 days" when the first payment comes later. */
    val freeFor: String?,
)

/**
 * The subscription in Google Play. Only a build with a Plus server has one: `src/plus` holds the
 * Play Billing code and `src/noplus` stands in for it, so other builds have no billing library
 * and no billing permission. Failures are [com.elgansayer.shimasanpo.core.ai.AiFailure].
 */
interface PlusStore {
    suspend fun offers(): List<PlusOffer>

    /** Asks Google Play whether this account subscribes, and saves or forgets the purchase to match. */
    suspend fun refresh(): Boolean

    /** Opens Google Play's payment sheet. False when the learner closed it. */
    suspend fun buy(activity: Activity, offer: PlusOffer): Boolean
}
