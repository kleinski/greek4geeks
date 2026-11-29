#!/usr/bin/env -S uv run
# /// script
# requires-python = ">=3.11"
# ///
"""
Downloads strictly CC0 (Public Domain, MIT-compatible) real audio samples from
Freesound APIv2, trims leading silence, loudness-normalizes them with ffmpeg,
and writes them into app/src/main/assets/samples/<sound_id>.ogg.

Usage:
    export FREESOUND_API_KEY="your_api_key_here"
    uv run scripts/fetch_freesound_cc0.py
    uv run scripts/fetch_freesound_cc0.py --preset CATS
"""

import argparse
import json
import os
import shutil
import subprocess
import sys
import time
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT / "app" / "src" / "main" / "assets" / "samples"
TMP_DIR = Path("/tmp/soundmachine_freesound")
LICENSE_DOC = ROOT / "LICENSES_SAMPLES.md"

FFMPEG = shutil.which("ffmpeg") or "/opt/homebrew/bin/ffmpeg"
FFPROBE = shutil.which("ffprobe") or "/opt/homebrew/bin/ffprobe"
VERBOSITY = 0


def log(level: int, msg: str) -> None:
    if VERBOSITY >= level:
        prefix = {1: "  [v]   ", 2: "  [vv]  ", 3: "  [vvv] "}.get(level, "")
        print(f"{prefix}{msg}", flush=True)

# Query map: SoundId -> (Freesound search query, max_seconds)
QUERIES: dict[str, tuple[str, float]] = {
    # --- CLASSIC ---
    "CLASSIC_APPLAUSE": ("applause clapping", 2.6),
    "CLASSIC_LAUGH": ("laughter funny", 2.2),
    "CLASSIC_BOO": ("crowd boo", 2.2),
    "CLASSIC_FAIL": ("sad trombone", 2.4),
    "CLASSIC_BOMB": ("explosion boom", 2.5),
    "CLASSIC_SHOTGUN": ("shotgun", 1.8),
    "CLASSIC_GLASS": ("glass shatter", 1.8),
    "CLASSIC_EURO_CASH": ("cash register", 1.8),
    "CLASSIC_BA_DUM_TSS": ("rimshot", 2.0),
    "CLASSIC_FANFARE": ("trumpet fanfare", 2.2),
    "CLASSIC_BOING": ("boing spring", 1.5),
    "CLASSIC_IDEA_DING": ("ding bell", 1.4),
    "CLASSIC_WHISTLE": ("referee whistle", 1.5),
    "CLASSIC_SCREAM": ("scream", 1.8),
    "CLASSIC_FART": ("fart", 1.4),
    "CLASSIC_BURP": ("burp", 1.4),

    # --- STAR TREK / SCI-FI ---
    "ST_LCARS": ("sci-fi beep", 0.9),
    "ST_RED_ALERT": ("alarm siren", 2.2),
    "ST_PHASER": ("laser beam", 1.5),
    "ST_TORPEDO": ("sci-fi blast", 1.6),
    "ST_TRANSPORTER": ("teleport sci-fi", 2.2),
    "ST_WARP": ("sci-fi whoosh", 2.2),
    "ST_COMMUNICATOR": ("chirp beep", 1.0),
    "ST_TRICORDER": ("sci-fi scanner", 1.8),
    "ST_BRIDGE_PING": ("sonar ping", 1.6),
    "ST_SHIELD_HIT": ("sci-fi impact", 1.6),
    "ST_TURBO_DOOR": ("sliding door", 1.4),
    "ST_HAIL": ("sci-fi chime", 1.5),
    "ST_SELF_DESTRUCT": ("warning beep", 1.8),
    "ST_IMPULSE": ("spaceship engine", 2.2),
    "ST_SUBSPACE": ("radio static", 1.6),
    "ST_COMPUTER": ("computer beep", 1.8),

    # --- MARX BROTHERS / SLAPSTICK ---
    "MB_HARPO_HORN": ("clown horn", 1.2),
    "MB_DOUBLE_HONK": ("bike horn", 1.5),
    "MB_HARP_GLISS": ("harp glissando", 2.4),
    "MB_DUCK_QUACK": ("duck quack", 1.4),
    "MB_SLIDE_UP": ("slide whistle up", 1.4),
    "MB_SLIDE_DOWN": ("slide whistle down", 1.4),
    "MB_BICYCLE_BELL": ("bicycle bell", 1.5),
    "MB_PIE_SPLAT": ("splat wet", 1.2),
    "MB_RIMSHOT": ("drum rimshot", 1.6),
    "MB_WACKY_BOING": ("jaw harp", 1.5),
    "MB_RAGTIME": ("piano chord", 2.4),
    "MB_TUBA_OOMPAH": ("tuba", 1.8),
    "MB_KAZOO": ("kazoo", 1.6),
    "MB_WOODBLOCK": ("woodblock", 1.0),
    "MB_SIREN_WHISTLE": ("siren whistle", 1.8),
    "MB_CRASH_CYMBAL": ("crash cymbal", 2.0),

    # --- SHIRIN DAVID / CLUB & TRAP FX ---
    "SD_AIRHORN": ("air horn", 2.0),
    "SD_BASS_DROP": ("808 bass", 2.0),
    "SD_VINYL_SCRATCH": ("vinyl scratch", 1.4),
    "SD_HIHAT_ROLL": ("hihat", 1.5),
    "SD_BLING_CASH": ("sparkle chime", 1.6),
    "SD_PAPARAZZI": ("camera shutter", 1.4),
    "SD_CHAMPAGNE_POP": ("cork pop", 1.8),
    "SD_KISS_MWAH": ("kiss", 1.2),
    "SD_GLAM_SPARKLE": ("magic chime", 1.8),
    "SD_MIC_DROP": ("microphone feedback", 1.8),
    "SD_CROWD_HYPE": ("crowd cheer", 2.2),
    "SD_BRASS_HIT": ("brass hit", 1.5),
    "SD_TAPE_REWIND": ("tape rewind", 1.4),
    "SD_SUB_BOOM": ("cinematic boom", 2.0),
    "SD_QUEEN_CHIME": ("bell chord", 1.8),
    "SD_BABSI_TAG": ("synth riff", 1.8),

    # --- CATS ---
    "CAT_MEOW": ("cat meow", 1.6),
    "CAT_KITTEN_MEW": ("kitten meow", 1.4),
    "CAT_PURR": ("cat purr", 2.6),
    "CAT_TRILL": ("cat trill", 1.4),
    "CAT_CHIRP": ("cat chirp", 1.5),
    "CAT_HAPPY_MROW": ("cat meow short", 1.5),
    "CAT_HISS": ("cat hiss", 1.5),
    "CAT_YAWN": ("cat meow long", 1.6),
    "CAT_SNEEZE": ("cat sneeze", 1.2),
    "CAT_BELL": ("jingle bell", 1.5),
    "CAT_PAW_TAP": ("soft tap", 1.0),
    "CAT_FISH_NOM": ("crunch eating", 1.5),
    "CAT_YARN_BOING": ("bounce boing", 1.2),
    "CAT_LASER_DOT": ("laser", 1.0),
    "CAT_SCRATCH": ("scratching fabric", 1.6),
    "CAT_LOVE_PURR": ("cat purring", 2.4),

    # --- 9 ANIMAL PRESETS (Representative real recordings per species) ---
    "DUCK_QUACK": ("duck quack", 1.6),
    "DUCK_DOUBLE": ("duck quacking", 1.8),
    "DUCK_RAPID": ("ducks quacking", 2.2),
    "DUCK_DUCKLING": ("bird chirp", 1.5),
    "DUCK_SPLASH": ("water splash", 1.6),
    "DUCK_FLAP": ("wings flapping", 1.6),
    "DUCK_FLOCK": ("ducks", 2.4),
    "DUCK_BUBBLE": ("water bubbles", 1.5),

    "DOG_BARK": ("dog bark", 1.5),
    "DOG_DOUBLE_BARK": ("dog barking", 2.0),
    "DOG_PUPPY": ("puppy bark", 1.6),
    "DOG_GROWL": ("dog growl", 1.8),
    "DOG_HOWL": ("dog howl", 2.4),
    "DOG_WHINE": ("dog whine", 1.8),
    "DOG_PANT": ("dog panting", 2.0),
    "DOG_GUARD": ("big dog bark", 1.8),
    "DOG_SNIFF": ("dog sniffing", 1.5),
    "DOG_SQUEAK_TOY": ("squeaky toy", 1.2),

    "HORSE_WHINNY": ("horse whinny", 2.0),
    "HORSE_NEIGH": ("horse neigh", 2.2),
    "HORSE_SNORT": ("horse snort", 1.6),
    "HORSE_GALLOP": ("horse gallop", 2.4),
    "HORSE_TROT": ("horse hooves", 2.2),
    "HORSE_WALK": ("hooves", 2.2),
    "HORSE_FOAL": ("pony neigh", 1.8),
    "HORSE_MUNCH": ("apple crunch", 1.8),

    "ELE_TRUMPET": ("elephant trumpet", 2.2),
    "ELE_LOUD": ("elephant", 2.4),
    "ELE_BABY": ("elephant", 1.8),
    "ELE_RUMBLE": ("low rumble", 2.2),
    "ELE_STOMP": ("heavy footstep stomp", 1.4),
    "ELE_WATER_SPRAY": ("water spray splash", 1.8),

    "LION_ROAR": ("lion roar", 2.4),
    "LION_DEEP_ROAR": ("lion roaring loud", 2.6),
    "LION_CUB": ("tiger growl", 1.6),
    "LION_GROWL": ("lion growl", 2.0),
    "LION_SNARL": ("tiger lion snarl", 1.8),
    "LION_PURR": ("purr", 2.2),

    "GULL_CRY": ("seagull", 2.0),
    "GULL_LAUGH": ("seagull call", 2.2),
    "GULL_HIGH": ("seagulls", 2.0),
    "GULL_FLOCK": ("gull", 2.4),
    "GULL_WAVE": ("ocean wave beach", 2.4),
    "GULL_WIND": ("ocean wind", 2.2),
    "GULL_HARBOR": ("foghorn ship horn", 2.4),

    "MOUSE_SQUEAK": ("mouse squeak", 1.4),
    "MOUSE_DOUBLE": ("rodent squeak", 1.5),
    "MOUSE_BABY": ("squeak", 1.3),
    "MOUSE_NIBBLE": ("crunch", 1.5),
    "MOUSE_SCURRY": ("fast footsteps", 1.5),
    "MOUSE_WHEEL": ("squeaky wheel", 1.6),

    "PIG_OINK": ("pig oink", 1.6),
    "PIG_DOUBLE_OINK": ("pig grunting oink", 2.0),
    "PIG_PIGLET": ("piglet squeal", 1.6),
    "PIG_SQUEAL": ("pig squeal", 1.8),
    "PIG_SNORT": ("pig snort", 1.5),
    "PIG_GRUNT": ("pig grunt", 1.8),
    "PIG_MUD_SPLASH": ("mud squelch", 1.6),

    "CROW_CAW": ("crow caw", 1.8),
    "CROW_TRIPLE": ("crow cawing", 2.2),
    "CROW_DEEP": ("raven caw", 2.0),
    "CROW_HIGH": ("crow call", 1.8),
    "CROW_FLAP": ("bird flap", 1.8),
    "CROW_FLOCK": ("crows", 2.4),
    "CROW_RATTLE": ("raven", 1.8),

    # --- BOOMBAP / 808 & 909 (all 16) ---
    "HH_808_KICK": ("808 kick", 1.2),
    "HH_909_KICK": ("909 kick", 1.0),
    "HH_BOOM_SNARE": ("boombap snare", 1.0),
    "HH_909_CLAP": ("909 clap", 1.0),
    "HH_CLOSED_HAT": ("808 hihat", 0.6),
    "HH_OPEN_HAT": ("open hihat", 1.0),
    "HH_909_RIM": ("rimshot", 0.8),
    "HH_808_SUB": ("808 sub bass", 1.8),
    "HH_SCRATCH": ("dj scratch", 1.4),
    "HH_HORN_STAB": ("hiphop brass", 1.5),
    "HH_RHODES_CHORD": ("rhodes chord", 2.0),
    "HH_FUNK_BASS": ("funk bass", 1.6),
    "HH_COWBELL_808": ("808 cowbell", 1.0),
    "HH_VINYL_CRACKLE": ("vinyl crackle", 2.0),
    "HH_DUB_SIREN": ("dub siren", 2.0),
    "HH_BREAK_FILL": ("drum break", 2.2),

    # --- RÜLPS & PUPS (all 16) ---
    "BF_FART_CLASSIC": ("fart", 1.5),
    "BF_FART_SQUEAK": ("fart squeak", 1.4),
    "BF_FART_WET": ("wet fart", 1.6),
    "BF_FART_TRUMPET": ("loud fart", 1.6),
    "BF_FART_THUNDER": ("deep fart", 1.8),
    "BF_FART_SILENT": ("short fart", 1.2),
    "BF_FART_MACHINEGUN": ("funny fart", 1.6),
    "BF_FART_BUBBLE": ("fart bubble", 1.5),
    "BF_BURP_CLASSIC": ("burp", 1.5),
    "BF_BURP_BEER": ("loud burp", 1.8),
    "BF_BURP_MONSTER": ("deep burp", 1.8),
    "BF_BURP_SODA": ("belch", 1.5),
    "BF_BURP_ECHO": ("burping", 1.8),
    "BF_BURP_MINI": ("short burp", 1.0),
    "BF_BURP_DOUBLE": ("funny burp", 1.6),
    "BF_BURP_ROYAL": ("big burp", 2.0),

    # --- 90s EURODANCE (all 16) ---
    "ED_RHYTHM_KICK": ("dance kick 909", 0.9),
    "ED_EURO_CLAP": ("house clap", 0.9),
    "ED_OFFBEAT_HAT": ("dance hihat", 0.7),
    "ED_M1_ORGAN": ("house organ", 1.6),
    "ED_PIANO_HOUSE": ("house piano", 1.8),
    "ED_ORCH_HIT": ("orchestra hit", 1.5),
    "ED_RAVE_STAB": ("rave stab", 1.4),
    "ED_SUPERSAW": ("trance synth", 1.8),
    "ED_ACID_303": ("acid 303", 1.8),
    "ED_LASER_SWEEP": ("disco laser", 1.2),
    "ED_AIRHORN_90S": ("airhorn", 1.8),
    "ED_SNARE_ROLL": ("snare roll", 1.8),
    "ED_VOCAL_YEAH": ("vocal yeah", 1.2),
    "ED_RISER": ("synth riser", 2.0),
    "ED_CRASH_DROP": ("cymbal crash", 1.8),
    "ED_ARPEGGIO": ("synth arpeggio", 2.0),
}


def search_freesound_cc0(api_key: str, query: str) -> list[dict]:
    params = urllib.parse.urlencode({
        "query": query,
        "filter": 'license:"Creative Commons 0" duration:[0.15 TO 4.5]',
        "sort": "score",
        "fields": "id,name,username,url,license,duration,avg_rating,num_downloads,previews",
        "page_size": "8",
        "token": api_key,
    })
    url = f"https://freesound.org/apiv2/search/text/?{params}"
    masked_url = url.replace(api_key, "***")
    log(3, f"GET {masked_url}")
    req = urllib.request.Request(url, headers={"User-Agent": "SoundMachineCC0Fetcher/1.0"})
    with urllib.request.urlopen(req, timeout=20) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    results = data.get("results", [])
    log(1, f"Query '{query}' -> {data.get('count', len(results))} total CC0 matches (fetched {len(results)})")
    return results


def probe_duration(path: Path) -> float:
    cmd = [
        FFPROBE, "-v", "error",
        "-show_entries", "format=duration",
        "-of", "default=noprint_wrappers=1:nokey=1",
        str(path),
    ]
    log(3, f"ffprobe: {' '.join(cmd)}")
    res = subprocess.run(cmd, capture_output=True, text=True)
    try:
        return float(res.stdout.strip())
    except ValueError:
        log(2, f"ffprobe failed for {path.name}: {res.stderr.strip()}")
        return 0.0


def download_and_normalize(preview_url: str, target_ogg: Path, max_sec: float) -> bool:
    tmp_in = TMP_DIR / f"{target_ogg.stem}_in.ogg"
    tmp_trim = TMP_DIR / f"{target_ogg.stem}_trim.wav"
    log(2, f"Downloading preview: {preview_url}")
    req = urllib.request.Request(preview_url, headers={"User-Agent": "SoundMachineCC0Fetcher/1.0"})
    raw_bytes = urllib.request.urlopen(req, timeout=30).read()
    tmp_in.write_bytes(raw_bytes)
    log(2, f"Downloaded {len(raw_bytes) / 1024:.1f} KB -> {tmp_in.name}")

    # Pass 1: trim leading/trailing silence into temp WAV so we know exact real duration
    trim_cmd = [
        FFMPEG, "-y",
        "-i", str(tmp_in),
        "-ac", "1",
        "-ar", "44100",
        "-af", "silenceremove=start_periods=1:start_threshold=-42dB:stop_periods=-1:stop_duration=0.15:stop_threshold=-45dB",
        str(tmp_trim),
    ]
    log(3, f"ffmpeg pass1: {' '.join(trim_cmd)}")
    res1 = subprocess.run(trim_cmd, capture_output=True, text=True)
    if res1.returncode != 0 or not tmp_trim.exists():
        log(2, f"ffmpeg pass1 failed (rc={res1.returncode})")
        log(3, res1.stderr.strip())
        return False

    actual_dur = probe_duration(tmp_trim)
    log(2, f"Trimmed duration: {actual_dur:.2f}s (max {max_sec:.2f}s)")
    if actual_dur < 0.12:
        log(2, f"Discarding clip: too short after silence removal ({actual_dur:.2f}s)")
        return False

    was_cut = actual_dur > max_sec
    final_dur = min(actual_dur, max_sec)
    # Smooth 280ms sine fade-out if trimmed, gentle 50ms tail fade if natural end
    fade_out_dur = min(0.28 if was_cut else 0.05, final_dur * 0.35)
    fade_out_start = max(0.0, final_dur - fade_out_dur)
    fade_in_dur = min(0.015, final_dur * 0.1)

    log(
        1,
        f"Audio: {actual_dur:.2f}s -> {final_dur:.2f}s "
        f"({'trimmed + ' if was_cut else ''}fade-out {int(fade_out_dur * 1000)}ms)",
    )

    # Pass 2: smooth fade-in, smooth sine fade-out, loudness normalization -> OGG Opus (native on Android API 26+)
    af = (
        f"atrim=0:{final_dur:.3f},"
        f"afade=t=in:st=0:d={fade_in_dur:.3f}:curve=qsin,"
        f"afade=t=out:st={fade_out_start:.3f}:d={fade_out_dur:.3f}:curve=qsin,"
        "loudnorm=I=-16:TP=-1.5:LRA=11"
    )
    cmd = [
        FFMPEG, "-y",
        "-i", str(tmp_trim),
        "-ac", "1",
        "-ar", "48000",
        "-af", af,
        "-c:a", "libopus",
        "-b:a", "96k",
        str(target_ogg),
    ]
    log(3, f"ffmpeg pass2: {' '.join(cmd)}")
    res2 = subprocess.run(cmd, capture_output=True, text=True)
    if res2.returncode != 0:
        log(2, f"ffmpeg pass2 failed (rc={res2.returncode})")
        log(3, res2.stderr.strip())
        return False
    if target_ogg.exists() and target_ogg.stat().st_size > 800:
        log(1, f"Saved {target_ogg.name} ({target_ogg.stat().st_size / 1024:.1f} KB)")
        return True
    log(2, f"Output file too small or missing: {target_ogg}")
    return False


def load_dotenv(root: Path) -> None:
    """Loads KEY=VALUE pairs from .env / .env.local if not already set in env."""
    for name in (".env", ".env.local"):
        env_file = root / name
        if not env_file.is_file():
            continue
        log(2, f"Loading credentials from {env_file}")
        for raw in env_file.read_text(encoding="utf-8").splitlines():
            line = raw.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            key, val = line.split("=", 1)
            key = key.strip()
            val = val.strip().strip('"').strip("'")
            if key and val and key not in os.environ:
                os.environ[key] = val
                log(3, f"Set env var {key} from {name}")


def main() -> int:
    global VERBOSITY
    parser = argparse.ArgumentParser(description="Fetch CC0 audio samples from Freesound APIv2.")
    parser.add_argument("--preset", help="Optional prefix filter, e.g. CAT, CLASSIC, DUCK, DOG, ST")
    parser.add_argument("--force", action="store_true", help="Re-download even if .ogg already exists")
    parser.add_argument(
        "-v", "--verbose",
        action="count",
        default=0,
        help="Increase verbosity (-v progress/audio info, -vv candidates/downloads, -vvv full API & ffmpeg trace)",
    )
    args = parser.parse_args()
    VERBOSITY = args.verbose

    load_dotenv(ROOT)

    api_key = os.environ.get("FREESOUND_API_KEY", "").strip()
    if not api_key or api_key == "your_api_key_here":
        print("Error: Please set FREESOUND_API_KEY in .env (or your shell environment).", file=sys.stderr)
        print("Example in .env: FREESOUND_API_KEY=your_token_here", file=sys.stderr)
        return 1

    log(1, f"Using ffmpeg={FFMPEG}, ffprobe={FFPROBE}")
    log(1, f"Output directory: {OUT_DIR}")

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    TMP_DIR.mkdir(parents=True, exist_ok=True)

    used_ids: set[int] = set()
    rows: list[str] = [
        "# Bundled CC0 Audio Samples (Freesound.org)",
        "",
        "All bundled samples in `app/src/main/assets/samples/` are verified **CC0 1.0 (Public Domain)** from Freesound.org (MIT-compatible).",
        "",
        "| Sound ID | File | Freesound Title | Author | Source |",
        "| :--- | :--- | :--- | :--- | :--- |",
    ]

    prefix = args.preset.upper() + "_" if args.preset else None
    items = [(k, v) for k, v in QUERIES.items() if not prefix or k.startswith(prefix)]
    total = len(items)

    ok_count = 0
    for idx, (sound_id, (query, max_sec)) in enumerate(items, start=1):
        target = OUT_DIR / f"{sound_id.lower()}.ogg"
        progress = f"[{idx:03d}/{total:03d}]"
        if target.exists() and not args.force:
            print(f"{progress} SKIP {sound_id:20s} (already exists)")
            ok_count += 1
            continue
        try:
            log(1, f"{progress} Processing {sound_id} ...")
            results = search_freesound_cc0(api_key, query)
            chosen = None
            for r in results:
                fid = r.get("id")
                title = str(r.get("name", ""))
                dur = float(r.get("duration") or 0.0)
                rating = float(r.get("avg_rating") or 0.0)
                dl = int(r.get("num_downloads") or 0)
                preview = (r.get("previews") or {}).get("preview-hq-ogg")
                log(2, f"Candidate #{fid}: '{title}' ({dur:.2f}s, ★{rating:.1f}, {dl} dl)")
                if not preview:
                    log(2, f"  -> skip #{fid}: no preview-hq-ogg")
                    continue
                if fid in used_ids:
                    log(2, f"  -> skip #{fid}: already used for another button")
                    continue
                if download_and_normalize(preview, target, max_sec):
                    chosen = r
                    used_ids.add(fid)
                    break
            if chosen:
                ok_count += 1
                title = str(chosen.get("name", "")).replace("|", "-")
                user = str(chosen.get("username", ""))
                url = str(chosen.get("url", ""))
                rows.append(f"| `{sound_id}` | `{target.name}` | {title} | {user} | {url} |")
                print(f"{progress} OK   {sound_id:20s} <- #{chosen['id']} '{title}' by {user}")
            else:
                print(f"{progress} MISS {sound_id:20s} (no CC0 match for '{query}')")
            time.sleep(0.35)
        except Exception as e:
            print(f"{progress} ERR  {sound_id:20s}: {e}")

    if not args.preset:
        LICENSE_DOC.write_text("\n".join(rows) + "\n", encoding="utf-8")
        log(1, f"Wrote license manifest -> {LICENSE_DOC}")

    print(f"\nDone! {ok_count}/{total} CC0 samples ready in {OUT_DIR}")
    print("Next step: ./gradlew assembleDebug")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
