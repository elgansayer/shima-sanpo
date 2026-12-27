package com.elgansayer.shimasanpo.ui.ai

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.BuildConfig
import com.elgansayer.shimasanpo.core.ai.AiFailure
import com.elgansayer.shimasanpo.core.ai.AiService
import com.elgansayer.shimasanpo.core.plus.Plus
import com.elgansayer.shimasanpo.core.plus.PlusAllowance
import com.elgansayer.shimasanpo.plus.PLUS_PRODUCT
import com.elgansayer.shimasanpo.plus.PlusOffer
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.WebPages
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The subscription, where another service has its key: what it gives and costs, or how much of it is
 * used this month. [subscribed] is true once the purchase is saved on this phone. The server is asked
 * nothing before the learner [agreed] to its terms.
 */
@Composable
internal fun PlusPanel(model: AppModel, subscribed: Boolean, agreed: Boolean) {
    val store = model.graph.plus ?: return
    val t = Ri.c
    val label = AiService.PLUS.label
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    var offers by remember { mutableStateOf<List<PlusOffer>?>(null) }
    var allowance by remember { mutableStateOf<PlusAllowance?>(null) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        busy = true
        problem = null
        try {
            if (!store.refresh()) offers = store.offers()
            else if (agreed) allowance = Plus.allowance(BuildConfig.PLUS_URL, withContext(Dispatchers.IO) { model.graph.secrets.get(AiService.PLUS.keyName) }.orEmpty())
        } catch (e: AiFailure) { problem = e.message } finally { busy = false }
    }
    // A purchase that has just been saved changes [subscribed].
    LaunchedEffect(subscribed, agreed) { load() }

    fun buy(offer: PlusOffer) {
        busy = true
        problem = null
        scope.launch {
            try { activity?.let { store.buy(it, offer) } } catch (e: AiFailure) { problem = e.message } finally { busy = false }
        }
    }

    if (subscribed) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CheckCircle, null, Modifier.size(24.dp), tint = t.primary)
            Text("You subscribe to $label.", Modifier.padding(start = Space.sm), style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
        }
        if (!agreed) Text("Turn on the agreement above to use it.", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
        allowance?.let { a ->
            val used = listOfNotNull(
                PlusAllowance.percent(a.textUsed, a.textLimit)?.let { "$it% of the translations and AI answers" },
                PlusAllowance.percent(a.speechUsed, a.speechLimit)?.let { "$it% of the voice" },
            )
            Text("Used this month: ${used.joinToString(" and ")}.", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
        }
        val url = "https://play.google.com/store/account/subscriptions?sku=${PLUS_PRODUCT}&package=${BuildConfig.APPLICATION_ID}"
        SecondaryButton("Manage or cancel in Google Play", { if (!WebPages.open(activity ?: return@SecondaryButton, url)) model.toast("Open the Play Store, then Payments and subscriptions.") }, Modifier.fillMaxWidth())
    } else {
        Text(
            "Nicer voices and AI translation with nothing to set up: for lessons, the translator, the Coach and the Lab, up to a monthly allowance.",
            style = MaterialTheme.typography.bodyLarge, color = t.textPrimary,
        )
        // A promise about the price: see "What it can cost you" in server/README.md.
        Text("Why it is not free", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
        Text(
            "AI companies charge for every line their voices speak and every answer their AI gives. The price only covers that, Google's fee and the server. " +
                "The app itself stays free, and so do the phone's own voice and translator.",
            style = MaterialTheme.typography.bodyLarge, color = t.textPrimary,
        )
        offers?.forEach { o ->
            val price = "${o.price} every ${o.period}"
            o.freeFor?.let { Text("The first $it are free, then $price.", style = MaterialTheme.typography.titleMedium, color = t.textPrimary) }
            PrimaryButton(if (o.freeFor == null) "Subscribe for $price" else "Try it free", { buy(o) }, Modifier.fillMaxWidth(), enabled = !busy && activity != null)
        }
        if (offers?.isEmpty() == true) Text("Google Play does not sell $label here at the moment.", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
        if (!offers.isNullOrEmpty()) Text("It renews by itself at this price until you cancel in Google Play. You keep it to the end of the time you paid for.", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
    }
    StatusLine(problem ?: if (busy) "Asking Google Play…" else null, color = if (problem != null) t.warning else t.textSecondary)
    if (!busy) QuietButton(if (subscribed) "Check again" else "Already subscribed? Check again", { scope.launch { load() } })
}
