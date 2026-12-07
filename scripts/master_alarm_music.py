#!/usr/bin/env -S uv run --script
# /// script
# requires-python = ">=3.11"
# dependencies = []
# ///
"""Master music tracks into loud, phone-speaker-optimized .ogg files for Android res/raw/.

Applies:
1. Optional intro trimming (--start) and duration limit (--duration) so the alarm hits full energy immediately.
2. High-pass filtering (default 220 Hz) to remove sub-bass that phone speakers cannot reproduce.
3. Presence EQ boost (default +3.5 dB @ 2800 Hz) where phone speakers and human ears are most sensitive.
4. Dynamic range compression, EBU R128 loudness normalization, and brickwall limiting without digital clipping.
5. Android res/raw-safe filenames (lowercase alphanumeric + underscores).
"""

import argparse
import glob
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

AUDIO_EXTENSIONS = {".mp3", ".wav", ".ogg", ".flac", ".m4a", ".aac", ".opus", ".wma"}


def find_ffmpeg(explicit_path: str | None = None) -> str:
    """Locate an ffmpeg binary on Linux, macOS, Windows, or WSL."""
    if explicit_path:
        if Path(explicit_path).is_file():
            return explicit_path
        raise FileNotFoundError(f"Provided ffmpeg binary not found: {explicit_path}")

    for candidate in ("ffmpeg", "ffmpeg.exe"):
        found = shutil.which(candidate)
        if found:
            return found

    wsl_glob = "/mnt/c/Users/*/AppData/Local/Microsoft/WinGet/Packages/Gyan.FFmpeg*/**/bin/ffmpeg.exe"
    matches = sorted(glob.glob(wsl_glob, recursive=True))
    if matches:
        return matches[-1]

    raise FileNotFoundError(
        "Could not find 'ffmpeg' or 'ffmpeg.exe'. Install FFmpeg or pass --ffmpeg /path/to/ffmpeg."
    )


def sanitize_android_res_name(stem: str) -> str:
    """Convert any filename stem into a valid Android res/raw identifier ([a-z0-9_])."""
    cleaned = re.sub(r"[^a-z0-9]+", "_", stem.lower()).strip("_")
    if not cleaned:
        cleaned = "alarm_track"
    if cleaned[0].isdigit():
        cleaned = f"alarm_{cleaned}"
    return cleaned


def build_filter_chain(
    highpass_hz: int,
    presence_db: float,
    target_lufs: float,
) -> str:
    """Build the ffmpeg audio filter chain tuned for small phone loudspeakers."""
    filters = []
    if highpass_hz > 0:
        filters.append(f"highpass=f={highpass_hz}:poles=2")
    if presence_db != 0.0:
        filters.append(f"equalizer=f=2800:width_type=q:width=1.2:g={presence_db}")
    filters.extend([
        "acompressor=threshold=-14dB:ratio=4:attack=5:release=60:makeup=2dB",
        f"loudnorm=I={target_lufs}:TP=-1.0:LRA=5",
        "alimiter=limit=0.95:attack=2:release=25",
    ])
    return ",".join(filters)


def to_ffmpeg_path(ffmpeg_bin: str, path: Path) -> str:
    """Convert POSIX paths to Windows paths when invoking ffmpeg.exe from WSL."""
    resolved = str(path.resolve())
    if ffmpeg_bin.lower().endswith(".exe") and shutil.which("wslpath"):
        res = subprocess.run(["wslpath", "-w", resolved], capture_output=True, text=True)
        if res.returncode == 0 and res.stdout.strip():
            return res.stdout.strip()
    return resolved


def master_track(
    ffmpeg_bin: str,
    input_path: Path,
    output_dir: Path,
    start: str | None,
    duration: float | None,
    highpass_hz: int,
    presence_db: float,
    target_lufs: float,
    vorbis_quality: int,
    fade_out: float,
) -> Path:
    """Master a single audio file into an Android res/raw-ready .ogg loop."""
    res_name = sanitize_android_res_name(input_path.stem)
    output_path = output_dir / f"{res_name}.ogg"

    af_chain = build_filter_chain(highpass_hz, presence_db, target_lufs)
    if fade_out > 0 and duration and duration > fade_out:
        fade_start = duration - fade_out
        af_chain += f",afade=t=in:st=0:d=0.03,afade=t=out:st={fade_start:.3f}:d={fade_out:.3f}"
    else:
        af_chain += ",afade=t=in:st=0:d=0.03"

    cmd = [ffmpeg_bin, "-y"]
    if start:
        cmd.extend(["-ss", start])
    cmd.extend(["-i", to_ffmpeg_path(ffmpeg_bin, input_path)])
    if duration:
        cmd.extend(["-t", str(duration)])
    cmd.extend([
        "-vn",
        "-af", af_chain,
        "-ar", "44100",
        "-ac", "2",
        "-c:a", "libvorbis",
        "-q:a", str(vorbis_quality),
        to_ffmpeg_path(ffmpeg_bin, output_path),
    ])

    result = subprocess.run(cmd, capture_output=True, text=True)
    if result.returncode != 0:
        raise RuntimeError(f"ffmpeg failed for {input_path.name}:\n{result.stderr}")
    return output_path


def collect_inputs(input_path: Path) -> list[Path]:
    """Return all supported audio files from a single file or directory."""
    if input_path.is_file():
        return [input_path]
    if input_path.is_dir():
        files = sorted(
            p for p in input_path.iterdir()
            if p.is_file() and p.suffix.lower() in AUDIO_EXTENSIONS
        )
        return files
    raise FileNotFoundError(f"Input path does not exist: {input_path}")


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Master music files into ultra-loud .ogg loops for Android res/raw/."
    )
    parser.add_argument("input", type=Path, help="Input audio file or folder of music files")
    parser.add_argument(
        "-o", "--output", type=Path, default=Path("mastered_alarms"),
        help="Output directory for .ogg files (default: ./mastered_alarms)",
    )
    parser.add_argument(
        "--start", default=None,
        help="Optional start offset (e.g. '32' or '0:32') to skip quiet song intros",
    )
    parser.add_argument(
        "--duration", type=float, default=None,
        help="Optional output duration in seconds (e.g. 30 for compact res/raw loops)",
    )
    parser.add_argument(
        "--target-lufs", type=float, default=-8.0,
        help="Target integrated loudness in LUFS (default: -8.0; lower negative = louder)",
    )
    parser.add_argument(
        "--highpass", type=int, default=220,
        help="High-pass cutoff in Hz to remove speaker-wasting sub-bass (default: 220, 0 to disable)",
    )
    parser.add_argument(
        "--presence-db", type=float, default=3.5,
        help="Presence boost in dB at 2.8 kHz for phone speakers (default: 3.5)",
    )
    parser.add_argument(
        "--fade-out", type=float, default=0.1,
        help="Tiny end fade-out in seconds when --duration is set to prevent loop clicks (default: 0.1)",
    )
    parser.add_argument(
        "--quality", type=int, default=5,
        help="Ogg Vorbis quality 0-10 (default: 5)",
    )
    parser.add_argument("--ffmpeg", default=None, help="Explicit path to ffmpeg binary")

    args = parser.parse_args()

    try:
        ffmpeg_bin = find_ffmpeg(args.ffmpeg)
        inputs = collect_inputs(args.input)
    except FileNotFoundError as exc:
        print(f"Error: {exc}", file=sys.stderr)
        return 1

    if not inputs:
        print(f"No supported audio files found in {args.input}", file=sys.stderr)
        return 1

    args.output.mkdir(parents=True, exist_ok=True)
    print(f"Using ffmpeg: {ffmpeg_bin}")

    for track in inputs:
        try:
            out = master_track(
                ffmpeg_bin=ffmpeg_bin,
                input_path=track,
                output_dir=args.output,
                start=args.start,
                duration=args.duration,
                highpass_hz=args.highpass,
                presence_db=args.presence_db,
                target_lufs=args.target_lufs,
                vorbis_quality=args.quality,
                fade_out=args.fade_out,
            )
            size_kb = out.stat().st_size / 1024
            print(f"[OK] {track.name} -> {out} ({size_kb:.1f} KB)")
        except RuntimeError as exc:
            print(f"[FAIL] {exc}", file=sys.stderr)
            return 1

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
