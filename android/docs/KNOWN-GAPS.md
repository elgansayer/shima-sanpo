# Known gaps and unverified areas

This lists what the Android app does not yet do, what differs from the website on purpose, and
what has not been verified. `PARITY.md` has the item-by-item table; rows marked `MISSING` there
are summarised here.

## Deferred from #38's CI matrix

The Android workflow restores #38's device matrix on the current app. Its largest-text job now
includes the IME/soft-keyboard check that a focused field stays above the keyboard, in the current
largest-text suite. Its tablet job runs the current accessibility, product-flow and review
checks. #38's remaining learning-flow coverage is deferred because it depends on
behavior not yet on current main: practice-round continuity across tabs and rotation, keeping the
Listen place, recovering study choices that hide every line, asking before losing typed text,
lesson buttons opening what they say, saving a whole line to an island, opening exam-question words
once answered, extra time on a timed paper and two-finger text sizing.

## Not verified

- **Physical device.** No physical phone was available. Everything was tested on emulators only:
  Android 17 (API 37, x86_64, Google Play image) and Android 8.0 (API 26, x86_64, Google APIs
  image). `DEVICE-CHECKLIST.md` and `tools/device-soak.sh` are ready for a phone, but every
  hardware item is **unverified**: wired and Bluetooth buttons, real phone calls, OEM battery
  savers, and lock-screen rendering on a real launcher.
- **Real headset events.** Pause, resume, next and previous were tested with the display off.
  The instrumented test uses a `MediaController`. `tools/media-keys.sh` sends key events through
  the system's media button routing, the path a headset button takes. It passed 7/7 on both
  emulators. "Becoming noisy" (unplugging headphones) and call audio focus are handled by
  ExoPlayer and passed to the engine as pause reasons, but no real headset or call was used.
- **"Reopen tomorrow" on a real calendar day.** This was checked on both emulators with
  `tools/web-roundtrip/run.sh`. The app was force-stopped, the device clock was moved forward
  24 hours, and the app was reopened. On API 26 the clock was set with `adb root`; on the API 37
  Google Play image, which has no root, a telephony time suggestion was injected with
  `cmd time_detector`. A real overnight gap on a phone, with the process killed by the system
  rather than by `am force-stop`, was not tested.
- **Website backups from real learners.** The import was tested with a real backup file that
  the shipped website itself exported, made from synthetic activity in headless Chrome. It was
  imported through the system file picker. As the brief asks, no learner's own backup was used.
  Backups with years of history and every feature in use were not tried.
- **Online services.** No real Gemini, OpenAI, ElevenLabs or Azure request was made. Every
  adapter is tested against a local mock server on 127.0.0.1. On both emulators, `AiFlowTest`
  drives the real Lab and Coach screens against a mock Gemini server on the device, so the path
  from the button to the saved island or sentence is covered; the live service is not. The Gemini
  model and API revision names are copied from the website code and could not be checked against
  the live service.
- **AI services other than Gemini.** OpenAI, Claude, OpenRouter, Mistral, DeepSeek, Groq, xAI and
  the learner's own server were tested only against mock replies written from their public
  documentation. No live request was made to any of them, and their model lists change.
- **Shima Sanpo Plus.** The subscription (`server/README.md`) is not part of a normal build. The
  server was tested against a fake Google Play and local AI and voice services, and the app against
  that server. No product exists in the Play Console, so buying, renewing and cancelling were
  never tried.
- **Put-together readings.** The phone translator gives no kana, so the app builds the reading word
  by word from the Kuromoji dictionary and the course vocabulary. Measured on the 9,300 course
  lines it is right for 95% of them; where a kanji has two readings (開く as あく or ひらく) it can
  choose the wrong one. The course has a meaning for 92% of the words in its own lines; for others
  the learner taps "Look it up".
- **On-device speech recognition.** The mic check and transcription use Android's
  `SpeechRecognizer`, preferring the on-device recogniser. Their behaviour depends on the
  phone's recogniser and Japanese model, which were not exercised in tests.
- **Shorts-review features (December 2026).** The speaking break, answer timer, question and
  answer drill, repeat-until-clean rounds, listening log, sticky-word hooks, practice minutes and
  reminder have core unit tests and were opened on the API 37 emulator. The AI list translation,
  topic questions and "Add all corrections" were tested only against a local mock server, not the
  live Gemini service. Hands-free Coach conversation depends on the phone's speech recogniser and
  was not tried with real speech.
- **Accessibility on hardware.** 200% font and landscape were checked with screenshots on the
  emulator, and two layout defects were fixed (see `TEST-RESULTS.md` section 6). TalkBack
  labels, 48 dp targets and countdown announcements were checked by code review only, not by a
  TalkBack user on a phone.
- **Anki apps.** The Anki export was checked with the Anki 26.11 Python backend, which
  desktop Anki uses for File → Import, not by importing through the desktop window or
  AnkiDroid. KanaPanel does not write island packs yet, so its side was tested with the
  spec's example pack only.

- **Blind and low-vision users.** `UX-SCORE.md` lists what was checked for them and how. Every check
  was made by a tool or from screenshots. No blind or low-vision person has tested the app, and
  TalkBack was not listened to from start to end.
- **Numbers and Latin letters.** A line of a personal island holds kana only, so a translation with "7" or
  "Wi-Fi" in it cannot be saved. The app says which part is the problem; it does not turn it into kana.
- **Word cutting.** The words of the 9,380 course lines were cut by the Kuromoji dictionary when the
  content was built, not by a person. The tests check that nothing is lost, that every reading
  matches the line, and that at least 99% of the words have a meaning. They cannot check that every cut is where
  a teacher would put it, or that a word with several meanings shows the one meant in the line.

## Platform limits

- **British English voice on the emulator.** The Android 17 emulator has Google offline voices
  for ja-JP and en-US but no offline en-GB pack. English then uses the installed English voice.
  The voice screen shows the locale and quality reported by the engine. Japanese is
  never read with an English voice. That rule is tested.
- **Playback resumption after the process is killed.** If Android kills the app while paused,
  a headset Play press does not restart it, because Media3's playback-resumption receiver is
  not implemented. Opening the app restores the exact island and line.
- **Local voice servers.** VOICEVOX and AivisSpeech only work with a server on the phone's own
  loopback address (for example Termux, or `adb reverse` for testing). Other local-network
  addresses are refused, as in the website's importer.

- **Reminders may arrive late.** The daily reminder and the "listening time is up" notice use
  inexact alarms, so the app needs no exact-alarm permission. Android may deliver them a few
  minutes late (for a 5-minute listening timer, up to about 3¾ minutes late; at most 10 minutes).
  While a listening timer runs, a silent notification shows the exact time left. The daily
  reminder fires even if you already practised that day.
- **Hands-free Coach needs the screen on.** The microphone stops when the app leaves the
  screen, so hands-free conversation keeps the screen awake while it is on.

## Intentional differences from the website

- A correction or translation is saved to the open island only when that is one of the learner's own, else
  to "My own words". The website also adds it to course islands.
- Timed exam papers can have 25, 50 or 100% extra time. Words of an exam question can be looked up once it is
  answered.
- Single-word look-up, the Words island, the display options beyond kanji, romaji, spacing and one text
  size, the high-contrast themes and the two high-legibility fonts are in the Android app only. The
  website keeps the islands and words in a backup and ignores the display options.
- The high-legibility fonts (BIZ UDPGothic in two weights, Atkinson Hyperlegible) add about 7 MB.

- No 30-line or 15-minute limit for screen-off listening. The player renders a rolling window,
  plays speech and real silence on one Media3 timeline, and runs until the route ends or the
  sleep timer stops it. Audio export stays finite: one island at a time, as WAV.
- Speed is applied when speech is rendered, not by changing playback rate.
- An online voice that fails shows an error card with Retry instead of silently falling back to
  the device voice.
- One-off "speak" buttons (replay, word, English, "Play the model") never count as listening, as
  on the website. Only the player, loops, stories, the course audio and listening drills credit
  completed Japanese speech, and listening never marks a line as known.
- Exam "Hear options" speaks each number ("1番。") and its option as two clips; the website speaks
  them as one. The options are shuffled per sitting, so only separate clips can be downloaded for
  offline use.
- Recorded voices (`tools/voice-packs`) are built and tested, but no recording is published, so the
  app shows nothing about them. They speak only Japanese the app ships with; English, personal lines
  and AI answers use the device voice. Exam texts have no kana to check a recording against.
- Offline downloads (Settings) render whole levels ahead with the voice and speed in use and keep
  them out of the cache limit. They are 16-bit WAV, so the whole course is large (estimated 1.1 GB
  for N5 up to about 5 GB for N2 at 90% speed). Coach and Lab speech is made by AI on demand and
  is never downloaded.
- A website import keeps this phone's voice choices and takes everything else from the file.
- Reset also removes online voice and AI keys and consent. Keys are never in backups, so a later
  Restore does not bring them back.
- AI features can use Gemini, as on the website, or one of seven other companies or the learner's own
  server. Each has its own consent, separate from the voice consent. The choice, the model and the
  server address stay on the phone and are not in backups.
- "Translate and talk" (Study) is native only. The translator is Google's ML Kit on the phone or the
  AI helper; the last 2,000 translations are kept on the phone, so the same text is not paid for
  twice. Kuromoji and ML Kit together add about 20 MB to the download.
- Native-only additions from the December 2026 shorts review (see `docs/SHORTS-REVIEW.md`):
  speaking breaks, the answer timer and "said at once" count, question and answer recall,
  repeat-until-clean rounds, the native-listening log, sticky-word memory hooks, practice minutes
  with a minutes goal, a daily reminder, AI list translation, topic questions, hands-free Coach and
  "Add all corrections". Their data is saved in backups (`listening`, and extra fields in `walk`,
  `settings`, `progress`, `activity` and `dictionary`). The website ignores these fields, so a
  backup that goes through the website loses them.

## Not yet ported or partial

- **Exams:** links to outside resources show as plain text. A timed section's expiry is checked
  only while the exam screen is open. "View results" on the Progress card opens the Exam centre
  rather than that specific result.
- **Course journey:** outside links (official workbooks, Irodori, Tadoku) show as plain text.
  Build, Personalise and New island from inside the course are hidden. Use Islands > My islands >
  New island. "Practise these lines" in sentence search is hidden. Related words and the due-words
  daily fallback from the vocabulary module are not shown in the course. Word tokens show kana only. Exam
  questions and the Japanese names of islands are plain text, so their words cannot be tapped.
- **Island lessons:** the Repeat, Pattern and Story resume point inside an island is not saved
  (the player bookmark is). "Prepare this session" for screen-off audio is not offered on Repeat
  or Patterns. Use the player for background audio. Pattern text shows kana
  under the written form rather than per-kanji furigana.
- **Vocabulary and kanji:** kana-first furigana is used in the meaning drill only. Back in the
  kanji journey goes up one level at a time.
- **Coach:** "Record & transcribe" only transcribes. There is no "Listen to my take", because
  recording and recognition cannot reliably share the microphone. The Lab's word-review
  grading buttons are not ported.
- **Tests:** a few website test cases have no native counterpart yet (listed under "Missing in
  native" in `PARITY.md`). Mostly these are UI-only behaviours, such as `test-english`,
  `token-english`, the island picker popover and individual settings toggles.

## Release

- The release APK is built unsigned (`app-release-unsigned.apk`). Signing is configured only
  through properties supplied outside source control. No production release has been signed.
- For a local smoke test, the minified release build was signed with the standard Android debug
  key in `/tmp`, installed on the API 26 emulator after clearing its data, and walked with
  `tools/ui-walk.py`. All 15 checked screens opened (the four tabs and all 11 More
  destinations, including Backup & restore) with no crash, after onboarding from a clean start. That debug-signed copy is not a
  deliverable and was uninstalled.
- `connectedDebugAndroidTest` can print `BUILD SUCCESSFUL` when the APK failed to install and no
  test ran. This happens whenever the app is already installed, because this AGP test runner
  does not replace it; uninstall it first. Check the test count
  in the result XML; see `TEST-RESULTS.md` section 2. On the API 26 emulator on 20 December 2026
  it failed even after uninstalling (`INSTALL_FAILED_VERSION_DOWNGRADE`); installing both APKs with
  `adb install -r -t` and running `adb shell am instrument -w -r
  com.elgansayer.shimasanpo.test/androidx.test.runner.AndroidJUnitRunner` ran every test
  (`TEST-RESULTS.md` section 9b).
