# Device test checklist

Use this list on a physical phone before relying on a build. Each step names the acceptance
journey it proves. Record the device model, Android version, app version
(Settings > Apps > Shima Sanpo) and the result of every step.

**Status:** no physical device was available while building this version. Every step below is
**unverified on hardware**. See the [redesign checks](DESIGN-REVIEW.md#what-i-verified)
and [earlier emulator results](TEST-RESULTS.md).

## Automated part

Use a test phone or emulator with no personal study data. The commands uninstall the app,
clear its storage and temporarily change connectivity or the device clock. Connect only that
device, turn on USB debugging and run these commands from `android/`.

```sh
adb uninstall com.elgansayer.shimasanpo    # the test runner will not replace an installed app
./gradlew connectedDebugAndroidTest           # instrumented tests (playback journey, import, migration, UI, builder, exams, AI on a mock server)
tools/device-soak.sh -m 60 --offline --apk app/build/outputs/apk/debug/app-debug.apk
tools/media-keys.sh                             # right after the soak, display off
python3 tools/ui-walk.py SERIAL --shots walk/   # opens every main screen, reports crashes
tools/web-roundtrip/run.sh SERIAL               # website backup -> phone (file picker) -> website
```

`web-roundtrip/run.sh` makes a real website backup from synthetic activity in headless Chrome.
It imports the backup on the phone through the system file picker and checks the preview and
the resume point. It also compares the island's Anki CSV with the website's and saves a Website
backup back through the save dialog, then checks that the website restores it. On a phone
without root, the script moves the clock a day forward with a `cmd time_detector` telephony time
suggestion (Android 12 and later, with automatic time on) and puts it back afterwards. If the
phone refuses that, the step is reported as SKIPPED: set the date forward in system settings and
reopen the app by hand (see the manual steps).

`device-soak.sh` opens the player, taps Play, turns the display off with `KEYCODE_SLEEP`,
and samples `dumpsys media_session` and `dumpsys power` every 5 minutes for 60 minutes. It then
saves `dumpsys media_session`, `audio`, `power` and `activity services`, plus screenshots, in
`soak-<time>/`, and prints PASS or FAIL lines. Add `--doze` to force Doze while the screen is
off. With `-s SERIAL` you can pick one device when several are connected.

For an offline check, add `--offline`. The script requests that Wi-Fi and mobile data turn
off and checks for a default network before playback and at each sample. It fails if the
device reports a connection or the network status is unknown. If Android refuses a radio
change, disconnect the test device in Settings and retry. Check the radios afterwards.
The script tries to re-enable only those it switched off. It compares the actual prompts
so that a changing timestamp or a new playback phase alone cannot count as progress.

Try the greeting with Wi-Fi and mobile data off before a long walk. If the player reports
an error at startup, the script saves `start.png` and exits before putting the display to
sleep. If a language is missing, connect to Wi-Fi to download the voice data in Android’s
text-to-speech settings, check the greeting again offline and restart the test.

`media-keys.sh` sends play, pause, next and previous through the system's media button routing
(the path a headset button takes) with the display off. It checks that a pause in the answer
gap holds for 30 s without auto-resume, that play resumes the same sentence, and the two cases
of previous. It does not replace pressing a real headset button (see the manual steps).

## Manual steps
For the selected-text lookup, use the [translation review checklist](SELECTED-TEXT-LOOKUP-REVIEW.md).

### 1. First run and voices
- [ ] On a fresh installation, open **Check your voices** and check the Japanese and English
      voice names, locales and availability. During detection, check that the screen shows
      **Checking voices…** without a missing-voice warning.
- [ ] With no speech engine, tap **Start learning**. If audio cannot load, **Read island** opens
      the text, **Audio help** offers recovery and a failed preload leaves reading space free.
      Return to **Offline voices** in Settings after installing or enabling a speech engine.
- [ ] Tap **Play sample**. You hear おはようございます。 and then "Good morning." Tap it again
      and it replays. Tap **Start learning** after hearing the sample. Islands should say
      **Start listening**. After you play a lesson, pause and go back. It should then say
      **Resume audio** and show your saved phrase when English is visible.
- [ ] Remove the Japanese voice data in the system TTS settings, then return to the app. It
      shows the voice as missing, explains how to install it, and offers **Install voice
      data**. Install it, return, and the card turns ready without restarting the app.
- [ ] Start a lesson, then remove a voice mid-way. The player stops with an error card. Tap
      **Retry** after reinstalling and the same line plays. The bookmark has not moved.

### 2. Guided bilingual practice
- [ ] Tap **Start learning**, then **Start listening** on Islands. Verify that a first-time
      learner sees one current lesson and can start it with one tap. Scroll past the postcard
      while playing and check that the mini player appears. Return to the top to hide it.
- [ ] Search for “coffee” and open the matching line. Use Back twice, then return to the player.
      The query survives the first Back and the listening bookmark stays put.
- [ ] Open an N5 island and tap **Play from line 1**. With a stopwatch, check Japanese, about 2 s pause,
      English meaning, a 5 s answer gap with a visible countdown, Japanese answer, about 2 s
      pause, next line.
- [ ] With TalkBack on, the countdown is not read out every second.
- [ ] Long sentences get a longer speaking gap.

### 3. Screen off, no network
- [ ] Turn on airplane mode. Start playback and press the power button. Listen for at least
      60 minutes. Playback crosses several island boundaries without stopping.
- [ ] The lock screen shows the island, the line and the transport controls. With the
      lock-screen text set to **Island and line only** (Settings), no sentence text is shown.
- [ ] Settings > Battery > the app is **not** set to Unrestricted. Playback still runs.

### 4. Pause, skip, resume
- [ ] With wired or Bluetooth headphones, press pause during the answer gap. Wait 30 s and
      press play. The remaining gap plays, then the answer.
- [ ] From the lock screen, skip to the next line, then go back. Previous within the first 3 s
      of a line goes to the previous line. Later than that, it restarts the current line.
- [ ] Unplug the headphones while playing. Playback pauses and stays paused.
- [ ] Take a phone call while playing. Playback pauses during the call and does not resume on
      its own after an explicit pause.
- [ ] Swipe the app away while paused, then reopen it. It shows the same island and sentence.
- [ ] Stop, then reopen the next day. **Resume audio** starts from the bookmark and keeps the
      chosen playlist. Finish a playlist, open a different lesson and play from a chosen line.
- [ ] Enlarge the text and scroll until the start of the sentence is out of view. Move the line
      slider in Player or the sentence slider in Repeat. The new prompt should be visible from the
      top. With playback running, scroll down to the tools and wait for the next sentence. The
      screen should stay where you left it.
- [ ] While paused, use the line slider. Confirm that audio remains paused and Previous line
      and Next line move to the same positions as the slider.
- [ ] Tap the timer beside the listening action. Close it without confirming. Playback stays
      paused. Open it again, choose **Listen for 5 min** and check the time shown in Player.
      When time runs out, the line finishes and the next line waits for the learner.
- [ ] Start a timed walk, pause it and go back to Islands. Press Home, then reopen from the
      launcher while that session is still alive. Check the phrase and stopping time. After a
      force-stop the phrase should still be there and the new session should have no timer.
- [ ] Set **End of island**. Playback pauses at the island boundary. Repeat with **Turn off timer**
      and check that playback continues across the boundary on a multi-island walk.

### Review and study
- [ ] Miss a due question and rotate while the answer is visible. Verify the correction and
      retry the missed question. Check that the last answer stays visible until advancing.
- [ ] In Course journey change the section with a step button, then with a drag. The line range
      should match the first and last lines displayed. Check the lesson options with TalkBack.
      Open Listen and repeat, Recall cards and Listening quiz in turn. Each should start at the
      selected section. Check that Back returns to the same section and the player has not moved.
- [ ] Start a due review from the course map. Complete it and return to the map with Done. Rotate
      at a question and at feedback. The round should keep the same questions.
- [ ] In Lines, check a short title and a very long one. The full title should appear once. Check
      Focus mode too. Scroll to Patterns with the largest system font and return to Lines.
- [ ] Switch off Show English. Search for “coffee”. Results should still match English. Open a
      match and use Show English to reveal just that line. Check vocabulary and kanji examples too.
- [ ] Look up 医者 in Vocabulary and 医 in Kanji journey. Open an example in its island, then go
      back. The sentence and the example should both be in view at the right step. Check a favourite
      in Review the same way and make sure the listening bookmark is unchanged.
- [ ] In Vocabulary, filter to due words. Every listed practice skill should have a question.
      In Kanji journey search for 日 and check that the exact character appears first.

### 5. Import a website backup
- [ ] Export a backup from the website (Settings > Your data > Export backup) and copy it to
      the phone.
- [ ] Settings > Backup & restore > Choose a file. The system file picker opens. The preview shows
      counts and the bookmark.
- [ ] Import. Personal islands and results are present. The player resumes from the imported
      bookmark. A safety backup is listed.
- [ ] Import the same file again. Nothing is duplicated.

### 6. Offline downloads
- [ ] Settings > Offline downloads. Each level shows its clip count, how many are on the phone
      and the size still to download. With an online voice it also shows the characters to send.
- [ ] Tick N5 and press Download. A "Downloading audio for offline use" notification shows the
      count and a Cancel button. Lock the phone for a few minutes: the count keeps rising.
- [ ] Cancel from the notification, then press Download again: it carries on from the same count.
- [ ] When it finishes, N5 reads "All 10,151 clips downloaded". Turn on aeroplane mode and play an
      N5 island, a dictionary word and an exam's Hear options: each starts at once.
- [ ] Settings > Clear audio cache leaves "Downloaded audio" unchanged. Remove downloads empties it.

### Accessibility and layouts
- [ ] Set the system font size to the largest and display size to large. All screens remain
      usable with no clipped buttons.
- [ ] Rotate to landscape on the player and on an island. On a tablet or a wide window,
      navigation is in a side rail, with all five tabs in view. On a short phone below 600dp
      in landscape, Player uses Back to leave the player. Check both orientations at 320dp.
- [ ] With at least 1,120dp of width, open a sentence from a search result. The island heading,
      tabs and list should stay centred in the space beside the rail. Check Vocabulary, Kanji
      journey and the two-column player at this size too.
- [ ] On a phone with touch feedback, move the timer slider. Check for a light tick at each stop
      and no ticks as playback advances. Turn off system touch feedback and repeat.
- [ ] With TalkBack, every button has a label and every switch reads its state.
- [ ] With TalkBack, double tap a Japanese line. The word window opens at the first word, Next word
      reads the second, and Save to Words island announces that it is saved. Japanese is read by a
      Japanese voice and English by an English one.
- [ ] Settings > Text and size, Japanese and Colours: with TalkBack, swipe up and down on a slider
      changes it one step and reads the new value.
- [ ] With a keyboard or a switch, the item reached has a clear ring, and Enter on a line opens its
      first word.
- [ ] Tap the Islands heading. Press Ctrl+Tab without pressing Tab first. It should move to
      Study exactly once. Release both keys and check that it stays there. Return to Islands.
- [ ] With a keyboard, focus an island far down the list. Ctrl+Tab should switch to Study.
      Ctrl+Shift+Tab should return to the same part of Islands. Ctrl+F should open search. Check
      that the shortcuts appear in Android’s keyboard shortcut list.
- [ ] Long press an icon button and check that its name appears.
- [ ] Turn on Android’s **Remove animations**. The boat should stay at the current line position
      and the result should appear without bouncing or glints. Controls must work immediately.
- [ ] At 150% app text and 200% Android text, open the week view, edit daily goals and check
      that the day, total and goal feedback are readable in portrait and landscape.
