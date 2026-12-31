# Create and explain personal islands

Give Android learners a top-level Create destination. A sentence they want to say should become a line they can hear on their next walk. Use the same sentence analysis in Create and in the island reader.

## What exists

- [Android design](../DESIGN.md) describes a multilingual library and a listening-first player.
- [StudyHome](../android/app/src/main/java/com/elgansayer/shimasanpo/StudyHome.kt) opens the existing paired-line editor inside the library and saves through the study pack store. The editor already supports pasted lists.
- [AiClient](../android/core/src/main/kotlin/com/elgansayer/shimasanpo/core/ai/AiClient.kt) already handles translation, contextual Japanese word lookup, structured replies, and provider access checks. Reuse the selected provider and consent flow.
- [Island Pack 2](../spec/island-pack/v2.md) is shared with the web app and KanaPanel. Keep new analysis in local app storage for the first release. Existing packs and Anki exports continue to carry the sentences as usual.

## Delivery order

1. **Create and walk.** Add a main Create destination with separate study and meaning languages. Reuse the editor, store, and player. Accept one sentence, a sentence and its meaning, or a pasted list. Keep the draft through navigation and rotation. Save to a new island or append to an editable personal island with a matching language pair. Preview a line through the existing voice path. After saving, offer to start listening to the chosen island. Preserve the current walk and its bookmark until the learner chooses to switch.
2. **Analyse before saving.** For Japanese, segment the draft with a Japanese tokenizer, match inflected forms to base forms, and look up readings and senses using a licensed JMdict data package. Spike tokenizer accuracy, Android size, latency and licensing before choosing the package. Show tappable words and recognised grammar phrases. The first tap shows reading, base form where useful, and meaning in context. Details show dictionary senses and part of speech. Use attested entries for dictionary facts and distinguish a generated contextual gloss. Leave unknown text visible and editable. Preview analysis automatically where local data is available.
3. **Explain the sentence with AI.** Put **Explain sentence** next to the breakdown. Use the existing consent and provider path, sending only the selected sentence, the selected languages, and any meaning the learner supplied for it. Ask for a natural meaning, a short explanation of how the sentence fits together, key grammar and inflections, and register or ambiguity where relevant. Render the explanation in the selected meaning language. For example, for 帰ったら電話してね, explain that 帰ったら sets the condition or time, 電話して is a request, and ね softens it. Offer an editable suggested translation and preserve the original. When AI-assisted creation is selected, queue explanation as part of the pre-save preview. For pasted lists, process the selected line first and make bulk AI analysis a separate action with a line count. Validate structured responses and any source spans. Keep the draft and manual save usable during cancellation, offline use, missing credentials, throttling, and malformed responses. Discard stale results when the source or languages change.
4. **Bring the same drill-down to the reader.** Open analysis on demand from an island line, including imported and existing lines. Reuse any valid saved analysis. Close it back to the same sentence and playback position. Follow the learner's translation visibility setting. Add optional examples, conjugation and usage comparisons after the core flow is working. Let learners save a word with its source sentence, find other occurrences in their islands, and add a useful example to a personal island.
5. **Expand coverage.** Use the same word and explanation UI for other languages. Evaluate Kaikki's Wiktionary extracts per language for coverage, gloss language, download size and distribution terms. Package licensed dictionaries as optional offline downloads where practical. AI explanations can support additional language pairs before a dictionary is available, with availability shown separately. Consider pitch accent and kanji details where suitable source data exists. Bring the verified workflow to the web app after Android proves it.

Sources for the feature study and data candidates: [Kotomora](https://kotomora.com/about), [EDRDG](https://www.edrdg.org/dokuwiki/doku.php), [Kaikki](https://kaikki.org/).

## Acceptance and verification

| Path | Evidence to collect |
| --- | --- |
| Create and walk | Extend the existing Android product-flow coverage. Paste a Japanese sentence, inspect it, preview audio, create a personal island and play its first line. Test list paste, app rotation, app restart, and append without duplicating existing lines. |
| Word and phrase drill-down | Use fixed fixtures covering inflections, particles, compounds, names and punctuation. Verify source spans, keyboard and TalkBack navigation, and opening and closing the reader panel during a paused walk. |
| Sentence explanation | Use deterministic mock replies. Verify translation language, consent before network access, edit invalidation, malformed replies, cancellation, and retry without losing or duplicating a line. Include an actual-provider smoke test when credentials and consent are available. |
| Compatibility | Round-trip old and new personal islands through existing Island Pack and Anki paths. Verify local analysis is disposable and regenerated from the current sentence. |
| Repository and device checks | Run .factory/verify.sh on each PR. For Android changes also run make test, make build and make test-device with the supported SDK and JDK. Record tested revision and unavailable checks in each PR. |

Navigation, persistent drafts and writes to existing personal islands need Android device review before merge. Use the existing storage model for sentence text. Store analysis separately by source text, study and meaning languages, and analysis version. This keeps rollback possible without transforming packs or removing saved sentences. Keep the provider data-flow review and dictionary attribution and distribution review with their respective implementation PRs.

## Astra handoff

Start with delivery step 1 on an Android task worktree. Ask Astra to trace both the multilingual library and the Japanese walk entry points before changing navigation. Reuse the existing editor, personal-island persistence, audio preview and walk playback. Deliver one PR for the working Create-to-Walk path with the device flow and verification receipt. Follow with local Japanese analysis and AI sentence explanation as separate reviewed changes, then connect them to the reader.
