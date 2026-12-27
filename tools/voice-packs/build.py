#!/usr/bin/env python3
"""Render the course's Japanese once into voice packs that every learner can download.

    (cd android && ./gradlew :contentgen:speechLines)
    docker run -d --rm --name ri-voicevox --cpus 8 -p 127.0.0.1:50021:50021 voicevox/voicevox_engine:cpu-latest
    python3 tools/voice-packs/build.py --engine voicevox --voice 2 --name "Metan" --credit "VOICEVOX:四国めたん" --levels N5

Writes <out>/<engine>-<voice>-<level>.zip and <out>/catalog.json. A run that stops can be started
again: clips already made are kept. The audio is never committed. See README.md for publishing.
"""
import argparse, concurrent.futures, hashlib, json, os, re, subprocess, sys, urllib.parse, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/voice-lab"))
import lab  # noqa: E402  the engines of the voice comparison

ENGINES = {"voicevox": "http://127.0.0.1:50021", "aivis": "http://127.0.0.1:10101"}
CLOUD = ("gemini", "azure", "openai")
RELEASE = "https://github.com/elgansayer/shima-sanpo/releases/download/voice-packs-1"


def clip_name(text):
    """Must match VoicePack.clipName in the app."""
    return hashlib.sha256(f"ja|{text}".encode()).hexdigest()[:32] + ".opus"


ROWS = {"a": "アカサタナハマヤラワガザダバパァャヮ", "i": "イキシチニヒミリギジヂビピィ", "u": "ウクスツヌフムユルグズヅブプゥュヴ",
        "e": "エケセテネヘメレゲゼデベペェ", "o": "オコソトノホモヨロヲゴゾドボポォョ"}
VOWEL = {c: v for v, cs in ROWS.items() for c in cs}
LONGER = {"a": "ア", "i": "イ", "u": "ウ", "e": "エイ", "o": "オウ"}


def sound(kana):
    """Kana as it is heard, so that a spelling (わたしは, とうきょう) equals an engine's moras (ワタシワ, トーキョー)."""
    k = "".join(chr(ord(c) + 0x60) if "ぁ" <= c <= "ゖ" else c for c in kana)
    k = re.sub(r"[^ァ-ヶー]", "", k).translate(str.maketrans("ヲハヘヂヅ", "オワエジズ")).replace("イウ", "ユウ")
    out, last = [], ""
    for c in k:
        if c == "ー" or (last and c in LONGER[last]):
            out.append("ー")
            continue
        out.append(c)
        last = VOWEL.get(c, "")
    return "".join(out)


def local_wav(base, style, text, kana, notes):
    """VOICEVOX and AivisSpeech say how they will read a text, so a misread kanji is caught before it is recorded."""
    def query(t):
        q = urllib.parse.urlencode({"text": t, "speaker": style})
        return json.loads(lab.call("POST", f"{base}/audio_query?{q}", body=b"")[0])

    def heard(q):
        return sound("".join(m["text"] for p in q["accent_phrases"] for m in p["moras"]))

    q = query(text)
    if kana and heard(q) != sound(kana):
        again = query(kana)
        fixed = heard(again) == sound(kana)
        notes.append((text, kana, "read from kana" if fixed else "CHECK BY EAR"))
        q = again if fixed else q
    return lab.call("POST", f"{base}/synthesis?speaker={style}", body=q)[0]


def speaker(args, notes):
    if args.engine in ENGINES:
        base = ENGINES[args.engine]
        return lambda text, kana: local_wav(base, int(args.voice), text, kana, notes)
    keys = lab.keys()
    if args.engine == "gemini":
        return lambda text, kana: lab.gemini_say(keys["GEMINI_API_KEY"], args.model, args.voice, text, "ja")
    if args.engine == "azure":
        return lambda text, kana: lab.azure_say(keys["AZURE_SPEECH_KEY"], keys.get("AZURE_SPEECH_REGION", "japaneast"), args.voice, text, "ja")
    return lambda text, kana: lab.openai_say(keys["OPENAI_API_KEY"], args.voice, text, "ja")


def encode(wav, dst):
    """24 kbit/s Opus is plenty for one voice. The phone plays 24 kHz, so nothing above that is kept."""
    tmp = dst.with_suffix(".part")
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", "pipe:0", "-af", "loudnorm=I=-16:TP=-1.5:LRA=11", "-ar", "24000", "-ac", "1",
                    "-c:a", "libopus", "-b:a", "24k", "-application", "voip", "-map_metadata", "-1", "-f", "ogg", str(tmp)], input=wav, check=True)
    tmp.rename(dst)


def build(level, args, out):
    source = ROOT / f"android/contentgen/build/speech-lines/{level}.json"
    if not source.exists():
        sys.exit(f"{source} is missing: run ./gradlew :contentgen:speechLines in android/ first")
    lines = list(json.loads(source.read_text()).items())[: args.limit]
    voice = f"{args.engine}-{re.sub(r'[^a-z0-9]+', '-', args.voice.lower()).strip('-')}"
    pack = f"{voice}-{level.lower()}"
    clips = out / "clips" / pack
    clips.mkdir(parents=True, exist_ok=True)
    notes, failed = [], []
    say = speaker(args, notes)

    def one(line):
        dst = clips / clip_name(line[0])
        if not dst.exists():
            encode(say(line[0], line[1]), dst)

    with concurrent.futures.ThreadPoolExecutor(args.jobs) as pool:
        jobs = {pool.submit(one, l): l for l in lines}
        for i, job in enumerate(concurrent.futures.as_completed(jobs), 1):
            if job.exception():
                failed.append(jobs[job][0])
                print(f"FAIL {jobs[job][0]}: {str(job.exception())[:160]}")
            if i % 100 == 0:
                print(f"{pack}: {i}/{len(lines)}", flush=True)
    if notes:
        with (out / f"{pack}-readings.tsv").open("a") as f:
            f.writelines("\t".join(n) + "\n" for n in notes)
        print(f"{pack}: {len(notes)} misread kanji found, see {pack}-readings.tsv")
    if failed:
        sys.exit(f"{pack}: {len(failed)} clips failed. Run the same command again to retry only those.")

    target = out / f"{pack}.zip"
    info = {"id": pack, "voice": voice, "name": args.name, "level": level, "credit": args.credit,
            "sample": lines[0][0], "clips": len(lines)}
    with zipfile.ZipFile(target, "w", zipfile.ZIP_STORED) as z:
        # Fixed dates: the same clips always give the same file and checksum.
        for name, data in [("pack.json", json.dumps(info, ensure_ascii=False).encode())] + [(clip_name(t), None) for t, _ in lines]:
            z.writestr(zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0)), data if data is not None else (clips / name).read_bytes())
    digest = hashlib.sha256(target.read_bytes()).hexdigest()
    return {**info, "bytes": target.stat().st_size, "sha256": digest, "url": f"{args.base}/{target.name}"}


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--engine", required=True, choices=[*ENGINES, *CLOUD])
    p.add_argument("--voice", required=True, help="style number (voicevox, aivis) or voice name")
    p.add_argument("--name", required=True, help="what learners see")
    p.add_argument("--credit", required=True, help="the credit line the voice's licence asks for")
    p.add_argument("--levels", nargs="+", default=["N5", "N4", "N3", "N2"])
    p.add_argument("--model", default="gemini-3.8-flash-lite-tts", help="gemini only")
    p.add_argument("--limit", type=int, help="only the first lines of each level, to try a voice")
    p.add_argument("--jobs", type=int, default=2)
    p.add_argument("--base", default=RELEASE, help="where the packs will be downloaded from")
    p.add_argument("--out", type=Path, default=Path(os.environ.get("VOICE_PACKS_OUT", Path.home() / ".cache/shima-voice-packs")))
    args = p.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    catalog = args.out / "catalog.json"
    packs = {x["id"]: x for x in json.loads(catalog.read_text())["packs"]} if catalog.exists() else {}
    for level in args.levels:
        entry = build(level, args, args.out)
        packs[entry["id"]] = entry
        catalog.write_text(json.dumps({"version": 1, "packs": sorted(packs.values(), key=lambda x: x["id"])}, ensure_ascii=False, indent=1))
        print(f"{entry['id']}: {entry['clips']} clips, {entry['bytes'] / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
