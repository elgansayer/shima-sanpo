# Recorded voices

The app's Japanese never changes between releases, so one recording serves every learner: no key,
no cost per play, and it works offline. `build.py` speaks all of it once with a chosen voice. The app
downloads the result per level, checks it against the checksum bundled in the app and plays it.

Nothing is offered until `android/app/src/main/assets/voice-packs.json` lists a pack. The list is
empty now, so the app shows nothing about recorded voices.

## Make a voice

```sh
(cd android && ./gradlew :contentgen:speechLines)     # every Japanese line, per level
docker run -d --rm --name voicevox --cpus 8 -p 127.0.0.1:50021:50021 voicevox/voicevox_engine:cpu-latest
python3 tools/voice-packs/build.py --engine voicevox --voice 2 --name "Metan" --credit "VOICEVOX:四国めたん" --levels N5 --limit 50   # try it
python3 tools/voice-packs/build.py --engine voicevox --voice 2 --name "Metan" --credit "VOICEVOX:四国めたん"                          # all of it
```

The four levels hold 35,347 different texts, about 723,000 characters. VOICEVOX and AivisSpeech are
free but slow on a processor: plan for a night. With `--engine gemini`, `azure` or `openai` the
characters are billed once to your key (the keys of `tools/voice-lab`). A run that stops carries on
where it was.

VOICEVOX and AivisSpeech say how they will read a line, so the builder compares that with the
course's kana. A misread line (3 to 4 in 100, such as 十分 read じゅうぶん) is spoken from its kana
instead. `<pack>-readings.tsv` lists them; listen to every line marked `CHECK BY EAR`. Exam texts have
no kana, and cloud voices do not say how they read, so those are not checked.

## Publish it

1. Read the voice's licence. It must allow giving recordings away inside an app, and `--credit`
   must be the credit it asks for. Many voices ask for more, or refuse this.
2. Listen to a sample of every level.
3. `gh release create voice-packs-1 ~/.cache/shima-voice-packs/*.zip --title "Recorded voices"`.
   A published file must never change: use a new release tag (`--base`) for a new recording.
4. Copy `~/.cache/shima-voice-packs/catalog.json` to `android/app/src/main/assets/voice-packs.json`.
   The app offers the voice from its next release on.

The audio is never committed.
