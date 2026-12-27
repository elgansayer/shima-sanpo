package com.elgansayer.shimasanpo.plus

import android.app.Application
import com.elgansayer.shimasanpo.data.SecretStore

/** This build does not offer the subscription. */
@Suppress("UNUSED_PARAMETER")
fun createPlusStore(app: Application, secrets: SecretStore): PlusStore? = null
