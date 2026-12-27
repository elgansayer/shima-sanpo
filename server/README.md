# Shima Sanpo Plus server

An optional subscription for learners who want nicer voices and AI translation without an account or
a key of their own. **It is off.** The app has no subscription, no billing library and no billing
permission until it is built with this server's address (`-PriPlusUrl`).

The app never needs it: the phone's own voice and translator, recorded voices, the learner's own keys
and the learner's own computer all work without it.

## How it works

1. The learner subscribes in the app through Google Play. Google requires Play Billing for digital
   goods in Play apps, which is why this is not Stripe.
2. The app sends its requests here with the purchase token as the key.
3. The server asks Google Play whether that token is a paid subscription (at most once an hour for
   each subscriber), confirms new purchases, counts the characters, and passes the request on to the
   text or voice service you chose.
4. Spoken lines are kept on disk. The course is the same for everyone, so each line is paid for once
   for each speed.

It has no dependencies: Node 22 or later and one small data folder. It stores no names, no text and no
tokens, only monthly counts under a hash of the token (`usage.json`) and audio under a hash of what was
said (`speech/`).

## What it can cost you

Every service has two monthly limits in characters, and the server does not start without them:

- `…_EACH_MONTH`: for one subscriber. Afterwards the app says so, and the phone's own voice and
  translator still work.
- `…_ALL_MONTH`: for everyone together. **This decides your largest bill**: multiply it by your
  provider's price. Set a spending limit at the provider too.

Pick the price of the subscription so that one subscriber who uses the whole allowance still costs
less than what is left after Google's fee and tax. Text counts what is sent and what comes back:
one translation is about 2,200 characters, because the instructions are sent with it. The Japanese of the
whole course is about 723,000 characters of speech.
Reasoning that a model bills but does not return is not counted, so turn it off or low
(`TEXT_EXTRA`).

## Settings

| Variable | Meaning |
|---|---|
| `DATA_DIR` | Folder for the counts and the audio |
| `PLAY_SERVICE_ACCOUNT` | Path of a Google service account's JSON key |
| `TEXT_URL`, `TEXT_KEY`, `TEXT_MODEL` | Any service with the OpenAI chat interface that also holds answers to a JSON schema (OpenAI, Gemini, OpenRouter, Ollama), for example `https://api.openai.com/v1`. Leave `TEXT_URL` out to offer no text |
| `TEXT_EXTRA` | Extra JSON for each text request, for example `{"reasoning_effort":"low","max_completion_tokens":8000}`. A longest answer is worth setting: an answer is counted only after it is written, so the last ones can pass the limit |
| `TEXT_EACH_MONTH`, `TEXT_ALL_MONTH` | Limits in characters |
| `SPEECH_URL`, `SPEECH_KEY`, `SPEECH_MODEL` | Any service with the OpenAI speech interface that returns 24 kHz 16-bit mono PCM. A Kokoro server on your own computer works and costs nothing per line |
| `SPEECH_VOICE_JA`, `SPEECH_VOICE_EN` | Voice names at that service |
| `SPEECH_EACH_MONTH`, `SPEECH_ALL_MONTH` | Limits in characters |
| `CACHE_MB` | Space for audio, 8000 if not set. That holds the whole course at one speed (about 7 GB); with less, old lines are thrown away and paid for again |
| `HOST`, `PORT` | 127.0.0.1 and 8787 if not set |

Read the terms of the voice service first: keeping its audio and playing it to other subscribers must
be allowed.

```sh
node server.mjs                       # with the settings in the environment
node --test *.test.mjs                # the tests; they use no network
curl http://127.0.0.1:8787/healthz    # {"ok":true}
```

It speaks plain HTTP on this computer only. Put a proxy with HTTPS in front (Caddy, nginx, a tunnel);
the app refuses any other address. Run one copy: the counts are in memory and in one file. Keep the
service account and the keys out of the repository.

## Before you turn it on

- [ ] Choose the text and voice services, the monthly limits, the price and the host.
- [ ] Play Console: a payments profile, then a subscription with the product ID `plus` and at least one
      active base plan. A free trial is an offer on that plan; the app shows it by itself.
- [ ] Give the service account the Play Console rights "View financial data" and "Manage orders and
      subscriptions".
- [ ] Start the server and check `/healthz` through its HTTPS address.
- [ ] Build with `-PriPlusUrl=https://your.address`, upload it to a testing track, and buy the
      subscription with a licence tester's account. **A real purchase has never been tried**: check
      buying, cancelling, a declined card, the allowance text and a second phone.
- [ ] Privacy policy: it says the app has no server of its own. Describe this server, the services
      behind it, and what is counted and kept.
- [ ] Play Console, App content: Data safety (text and purchase history, for app functionality), the
      content rating's "Digital purchases", and the store text "no in-app purchases"
      (`android/docs/PLAY-CONSOLE-ANSWERS.md`, `android/docs/PLAY-STORE.md`).
