package com.elgansayer.shimasanpo.core.ai

import java.security.MessageDigest

/** One stored consent decision: the choice, when it was made and which terms were shown. */
data class ConsentRecord(val granted: Boolean, val version: String, val atMs: Long)

/**
 * Terms the learner reads before an optional online service is used. The [version] is derived
 * from every sentence shown, so any change to the wording asks for consent again; a record made
 * for older wording no longer [accepts].
 */
class ConsentTerms(
    val id: String,
    val title: String,
    val sends: String,
    val where: String,
    val cost: String,
    val privacy: String,
    val agreement: String,
) {
    val version: String = "$id-" + sha256(listOf(title, sends, where, cost, privacy, agreement).joinToString("\n")).take(16)

    /** True only for a granted record made for exactly these terms. */
    fun accepts(record: ConsentRecord?): Boolean = record != null && record.granted && record.version == version

    /** What the learner sees about an older or withdrawn decision, or null when nothing was recorded. */
    fun status(record: ConsentRecord?, formattedDate: String): String? = when {
        record == null -> null
        record.granted && record.version != version -> "These terms changed after you agreed on $formattedDate. Please read them and agree again."
        record.granted -> "You agreed on $formattedDate."
        else -> "You withdrew your agreement on $formattedDate."
    }

    private companion object {
        fun sha256(text: String): String =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}

/** The optional AI services of the Coach, the Lab and the translator, and online speech recognition. All are off by default. */
object AiTerms {
    private const val SENDS = "Only the text you choose to send when you press a button: words or sentences to translate, a word and its meaning for a sound hook, " +
        "a transcript you paste, your typed or transcribed coach turns with the conversation so far, or a topic. Your study level (N5 to N2) is included. " +
        "Nothing else about you or your progress, and never audio."
    private const val KEY = "AI suggestions can be wrong. Your key is encrypted on this phone, sent only to this company, never included in backups and not shown again after you save it."

    /** Gemini text generation (engine.js `ai()`): the only AI provider the web app uses for these features. */
    val gemini = ConsentTerms(
        id = "gemini-ai",
        title = "Gemini AI helper",
        sends = SENDS,
        where = "Google's Gemini API at generativelanguage.googleapis.com, over an encrypted (HTTPS) connection, using your own API key.",
        cost = "Each request is charged to your Google AI account at Google's current rates. Free-tier limits may apply.",
        privacy = "Requests ask Google not to keep the exchange (store: false). Google handles the text under its Gemini API terms; " +
            "on unpaid tiers Google may use it to improve its services. AI suggestions can be wrong. Your key is encrypted on this phone, " +
            "sent only to Google, never included in backups and not shown again after you save it.",
        agreement = "I agree that Shima Sanpo may send the text I choose to Google's Gemini API using my own key, and that Google may charge my account.",
    )

    private val others: Map<AiService, ConsentTerms> = AiService.entries.filter { it != AiService.GEMINI }.associateWith { s ->
        if (s == AiService.SERVER) ConsentTerms(
            id = "ai-server",
            title = s.label,
            sends = SENDS,
            where = "Only the server address you saved above: an AI server on this phone, or your own computer or server over an encrypted (HTTPS) connection.",
            cost = "Free from Shima Sanpo. You run the server.",
            privacy = "What happens to the text is up to your server. AI suggestions can be wrong. If the server needs a key, it is encrypted on this phone, " +
                "sent only to that address, never included in backups and not shown again after you save it.",
            agreement = "I agree that Shima Sanpo may send the text I choose to the server at the address I saved.",
        ) else if (s == AiService.PLUS) ConsentTerms(
            id = "ai-plus",
            title = s.label,
            sends = SENDS,
            where = "The developer's own server, over an encrypted (HTTPS) connection. It passes the text on to an AI company without saying who you are.",
            cost = "Included in your subscription, up to a monthly allowance. Google Play takes the payment.",
            privacy = "The server keeps no text and no name. It counts the characters used each month under a code made from your purchase. AI suggestions can be wrong.",
            agreement = "I agree that Shima Sanpo may send the text I choose to the Shima Sanpo Plus server.",
        ) else ConsentTerms(
            id = "ai-${s.id}",
            title = s.label,
            sends = SENDS,
            where = "${s.label} at ${java.net.URI(s.base).host}, over an encrypted (HTTPS) connection, using your own API key." +
                if (s == AiService.OPENROUTER) " OpenRouter passes the text on to the company whose model you choose." else "",
            cost = "Each request is charged to your ${s.label} account at its current rates.",
            privacy = "${s.label} handles the text under its own API terms, which say whether it may keep the text or use it to improve its services. $KEY",
            agreement = "I agree that Shima Sanpo may send the text I choose to ${s.label} using my own key, and that my account there may be charged.",
        )
    }

    /** The terms of the service that answers. */
    fun of(service: AiService): ConsentTerms = others[service] ?: gemini

    /** Every set of terms the app can ask about. */
    val all: List<ConsentTerms> get() = AiService.entries.map(::of) + onlineSpeech + phoneTranslator

    /** Google's ML Kit, which translates on the phone. It sends no text, but it does send technical details. */
    val phoneTranslator = ConsentTerms(
        id = "phone-translator",
        title = "Phone translator",
        sends = "None of your text goes to Google: it is translated on this phone. Google's ML Kit, which does the work, sends Google technical " +
            "details such as the phone model, the app version, an identifier for this installation and how well it runs. " +
            "If you chose an online voice, hearing a translation sends it to that voice, like any other line you play.",
        where = "The Japanese language file, about 30 MB, comes from Google once. After that the translator works without a connection.",
        cost = "Free. The download uses your data allowance when you are not on Wi-Fi.",
        privacy = "Google handles the technical details under its ML Kit terms. Machine translations can be wrong.",
        agreement = "I agree that Shima Sanpo may use Google's ML Kit to translate on this phone.",
    )

    /** The phone's speech recognition service when it is not on-device. */
    val onlineSpeech = ConsentTerms(
        id = "online-speech",
        title = "Online speech recognition",
        sends = "Your voice, as audio, while the microphone is on. It stops when you finish, after a pause, or after one minute.",
        where = "This phone's speech recognition service (for example Google's), which sends the audio to its own servers to turn it into text. " +
            "Shima Sanpo does not choose that server.",
        cost = "Free from Shima Sanpo. The service may use mobile data.",
        privacy = "The recognition service's own privacy terms apply. Shima Sanpo receives only the text and keeps no recording. " +
            "In Translate and talk, the text goes to the translator you chose as soon as you pause. In the Coach it goes nowhere until you ask the AI.",
        agreement = "I agree that, when I press the microphone, my speech may be sent to this phone's online speech recognition service.",
    )
}
