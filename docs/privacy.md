---
title: Privacy policy
permalink: /privacy/
---

# Shima Sanpo privacy policy

Effective 27 December 2026. This policy covers the Shima Sanpo Android app
(`com.elgansayer.shimasanpo`), published by its developer on Google Play and GitHub
(`elgansayer`).

## The short version

Shima Sanpo has no account, no analytics, no advertising and no server of its own. Your
progress stays on your phone. Nothing leaves the phone unless you turn on an optional online
feature and agree to its terms, and then only to the service you chose.

## What stays on your phone

- **Progress and study data:** islands, lines, answers, daily activity, personal islands
  and sentences, memory notes and settings. They are stored in the app's private storage.
- **API keys** for optional online services. They are encrypted with a key held in the Android
  Keystore, kept in storage that is never backed up, and never included in exports.
- **Recordings** you make to compare your speaking. They are temporary files in the app's
  private cache, replaced by your next take and deleted when you leave the screen. They are
  never uploaded.
- Android cloud backup and device-to-device transfer are turned off for the app.

## When something leaves your phone

Each of these is off until you turn it on and agree to its terms in the app.

- **Online voices** (Google Gemini, OpenAI, Microsoft Azure Speech, ElevenLabs). The text of
  the lines and translations you play, or download for offline use, is sent to the provider you chose, using
  your own API key, over HTTPS.
  No audio and no progress is sent. The provider's own terms and privacy policy apply.
- **Recorded voices.** If you download a recorded voice, the file comes from GitHub, which sees
  your internet address as with any download. Nothing about you or your study is sent, and the
  voice then plays without the internet.
- **AI helper** in the Coach, the Lab and the translator. You choose who answers: Google Gemini,
  OpenAI, Claude (Anthropic), OpenRouter, Mistral, DeepSeek, Groq, xAI, or an AI server of your
  own. Only the text you choose to send is sent: words or sentences to translate, a topic, a pasted
  transcript, your typed or transcribed words, or a word and its meaning, plus your study level. It
  goes to that service only, using your own API key, over HTTPS (or to an address on the phone
  itself). Requests to Gemini ask Google not to store them (`store: false`). The service's own terms
  and privacy policy apply. OpenRouter passes the text on to the company whose model you choose.
- **Phone translator** (Google ML Kit). Your text is translated on the phone and is not sent to
  Google. After you agree, the app downloads a Japanese language file from Google, and ML Kit
  sends Google technical details such as the phone model, the app version, an identifier for this
  installation and how well it runs. ML Kit does not start before you agree.
- **Local voice servers** (VOICEVOX, AivisSpeech). These must run on the phone itself; text
  goes only to that local address.
- **Speech recognition** in the Coach, the translator and speaking checks. The microphone is used only while you
  record. The app uses your phone's speech recogniser, on the device when the phone supports it.
  If your phone only offers an online recogniser, it stays off until you agree; your phone's
  recognition service (usually Google) then processes the audio under its own terms. The app
  receives only the text. In "Translate and talk" that text goes to the translator you chose as
  soon as you pause.
- **Reports about AI content.** If you report AI output, the app hides it on your phone and
  opens a prefilled report on GitHub. Nothing is sent unless you submit it there, and GitHub
  issues are public. The report contains only the reported text, your reason, your note and the
  app version.
- **Files you export** (backups, Anki CSV, WAV audio) go only where you save them.

The developer receives none of this data. Shima Sanpo does not sell data or use it for
advertising.

## Deleting your data

- In the app: **More > Backup & restore > Reset this app**. This removes your progress, keys,
  consent choices, saved translations and recordings. It first saves a safety backup of your progress on the phone;
  **Delete safety backups** on the same screen removes those too.
- Uninstalling the app removes everything it stored.
- Text already sent to an online provider is held under that provider's policy; contact the
  provider to delete it.

## Children

Shima Sanpo is not directed at children under 13, and its optional AI features are meant for
adults and teenagers.

## Changes

Changes to this policy are published on this page with a new effective date.

## Contact

Questions about privacy: open an issue at
<https://github.com/elgansayer/shima-sanpo/issues>.
