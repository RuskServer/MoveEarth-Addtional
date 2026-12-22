"""Build the CC0 shell-impact and explosion one-shots used by MoveEarth.

Source recordings are HQ MP3 previews published by Freesound under CC0 1.0.
They are downloaded into a local cache (never into the repository) and mixed
into mono 48 kHz Ogg Vorbis files for Minecraft.

Usage:
    python tools/audio/process_explosion_impacts.py [--source DIR]

The default cache is D:/opencode-temp/sfx_src2 when it exists, then
%MOVEEARTH_SFX_CACHE%, then %TEMP%/moveearth-sfx. Only the processed OGG
files are written into the mod resources.

Requires numpy, scipy, soundfile (with libsndfile 1.2+) and requests.
"""

from __future__ import annotations

import argparse
import math
import os
import sys
from pathlib import Path

import numpy as np
import soundfile as sf
from scipy.signal import butter, resample_poly, sosfilt

REPO = Path(__file__).resolve().parents[2]
OUT_DIR = REPO / "src/main/resources/assets/moveearth_addtional/sounds/flight/impact"
RATE = 48_000
# Keep headroom for Vorbis encoder overshoot so the decoded file never clips.
MAX_PEAK = 0.88
# libsndfile Vorbis: lower compression_level means higher quality (0.5 is default).
VORBIS_QUALITY = 0.1

# Only clean, full-bandwidth recordings are used: every source below has a
# strong signal-to-noise ratio and usable content above 10 kHz. Several
# earlier candidates (209772, 430977, 350977, 151076) were rejected for
# 2.7-3.1 kHz bandwidth caps or audible noise floors.
SOURCES = {
    "145400": "https://cdn.freesound.org/previews/145/145400_2580450-hq.mp3",  # gasExplosion
    "251759": "https://cdn.freesound.org/previews/251/251759_960618-hq.mp3",   # BOOMING PUNCHY EXPLOSION
    "337298": "https://cdn.freesound.org/previews/337/337298_181941-hq.mp3",   # Explosion008
    "388329": "https://cdn.freesound.org/previews/388/388329_5937039-hq.mp3",  # Explosion
    "430058": "https://cdn.freesound.org/previews/430/430058_7718300-hq.mp3",  # Explosion (low body)
    "522696": "https://cdn.freesound.org/previews/522/522696_11584853-hq.mp3", # Short impact, break gravel
    "528258": "https://cdn.freesound.org/previews/528/528258_11537497-hq.mp3", # Missile Blast 1
    "587887": "https://cdn.freesound.org/previews/587/587887_5487341-hq.mp3",  # Explosion in a can
    "732089": "https://cdn.freesound.org/previews/732/732089_8908475-hq.mp3",  # Boom and Rattle
    "734099": "https://cdn.freesound.org/previews/734/734099_15956618-hq.mp3", # Oxyhydrogen Detonation
    "855247": "https://cdn.freesound.org/previews/855/855247_71257-hq.mp3",    # Explosion and Shockwave 2
}

# name: (attack target as the loudest 20 ms RMS, fade-out seconds, layers)
# layer: (source id, start seconds, end seconds, gain, offset seconds)
# Every layer is trimmed, high-passed and peak-normalized to 1.0 before its
# gain is applied, so gains are relative mix levels. The finished mix is
# level-matched to the attack target (existing cannon reports sit around
# 0.50-0.70) with the mildest soft-knee saturation that reaches it, then
# limited to MAX_PEAK. A tiny drive (or zero) means no audible saturation.
RECIPES = {
    "cannon_burst.ogg": (0.48, 0.30, [
        ("587887", 0.00, 0.95, 1.00, 0.00),   # metallic container burst
        ("734099", 0.00, 0.35, 0.45, 0.00),   # sharp detonation crack
        ("732089", 0.00, 0.35, 0.30, 0.00),   # short high crack
    ]),
    "shell_impact_medium_1.ogg": (0.48, 0.30, [
        ("337298", 0.35, 1.85, 1.00, 0.00),   # Explosion008
        ("732089", 0.00, 0.35, 0.45, 0.08),   # aligned crack
    ]),
    "shell_impact_medium_2.ogg": (0.46, 0.30, [
        ("522696", 1.08, 2.25, 1.00, 0.00),   # gravel impact with debris tail
        ("145400", 0.18, 0.72, 0.55, 0.04),   # gasExplosion punch, attack aligned
        ("337298", 0.35, 1.65, 0.55, 0.02),   # mid-band body, attack aligned
        ("734099", 0.00, 0.30, 0.30, 0.12),   # sharp crack
    ]),
    "shell_impact_heavy_1.ogg": (0.50, 0.35, [
        ("251759", 0.00, 1.30, 1.00, 0.00),   # close punchy explosion
        ("430058", 0.38, 1.20, 0.50, 0.00),   # low body, attack aligned
        ("734099", 0.00, 0.35, 0.35, 0.00),   # sharp crack
    ]),
    "shell_impact_heavy_2.ogg": (0.56, 0.50, [
        ("855247", 0.00, 2.80, 1.00, 0.00),   # explosion and shockwave
    ]),
    "explosion_charge.ogg": (0.52, 0.80, [
        ("734099", 0.00, 3.05, 1.00, 0.00),   # oxyhydrogen detonation
        ("251759", 0.08, 1.30, 0.65, 0.00),   # punch, attack aligned
        ("430058", 0.46, 1.35, 0.65, 0.00),   # low body, attack aligned
    ]),
    "explosion_core.ogg": (0.60, 1.00, [
        ("388329", 0.00, 3.20, 1.00, 0.00),   # large clean explosion
        ("528258", 0.00, 3.80, 0.35, 0.00),   # missile blast sub tail
    ]),
}


def cache_dir(explicit: str | None) -> Path:
    if explicit:
        return Path(explicit)
    env = os.environ.get("MOVEEARTH_SFX_CACHE")
    if env:
        return Path(env)
    d_drive = Path("D:/opencode-temp/sfx_src2")
    if d_drive.is_dir():
        return d_drive
    return Path(os.environ.get("TEMP", ".")) / "moveearth-sfx"


def load_source(source_id: str, cache: Path) -> tuple[np.ndarray, int]:
    path = cache / f"{source_id}_hq.mp3"
    if not path.exists():
        import requests

        cache.mkdir(parents=True, exist_ok=True)
        response = requests.get(SOURCES[source_id], timeout=90,
                                headers={"User-Agent": "MoveEarthSoundBuild/1.0"})
        response.raise_for_status()
        path.write_bytes(response.content)
    data, rate = sf.read(path, always_2d=True)
    return data.mean(axis=1), rate


def to_rate(samples: np.ndarray, rate: int) -> np.ndarray:
    if rate == RATE:
        return samples
    divisor = math.gcd(rate, RATE)
    return resample_poly(samples, RATE // divisor, rate // divisor)


def trim(samples: np.ndarray, start: float, end: float) -> np.ndarray:
    first = max(0, int(start * RATE))
    last = min(len(samples), int(end * RATE))
    if last <= first:
        raise ValueError(f"empty slice {start}..{end}")
    return samples[first:last].astype(np.float64)


def high_pass(samples: np.ndarray, cutoff: float = 30.0) -> np.ndarray:
    sos = butter(2, cutoff, btype="highpass", fs=RATE, output="sos")
    return sosfilt(sos, samples)


def fade(samples: np.ndarray, fade_in: float, fade_out: float) -> np.ndarray:
    out = samples.copy()
    n_in = min(len(out), int(fade_in * RATE))
    if n_in > 0:
        out[:n_in] *= np.linspace(0.0, 1.0, n_in) ** 1.5
    n_out = min(len(out), int(fade_out * RATE))
    if n_out > 0:
        out[-n_out:] *= np.linspace(1.0, 0.0, n_out) ** 1.5
    return out


def attack_level(samples: np.ndarray) -> float:
    """Loudest 20 ms RMS, used to match perceived impact strength."""
    window = int(0.02 * RATE)
    if len(samples) < window:
        return float(np.sqrt(np.mean(samples ** 2)))
    frames = np.lib.stride_tricks.sliding_window_view(samples, window)[::window // 4]
    return float(np.max(np.sqrt(np.mean(frames ** 2, axis=1))))


def soft_knee(samples: np.ndarray, drive: float) -> np.ndarray:
    """Normalize to unit peak, then saturate only the loudest transient region."""
    peak = float(np.max(np.abs(samples))) or 1.0
    unit = samples / peak
    if drive < 1e-4:
        return unit
    return np.tanh(drive * unit) / math.tanh(drive)


def match_attack(samples: np.ndarray, target: float) -> tuple[np.ndarray, float]:
    """Match the attack target, saturating the loudest transient only when needed."""
    peak = float(np.max(np.abs(samples))) or 1.0
    samples = samples / peak
    base = attack_level(samples) * MAX_PEAK
    if base >= target:
        # Already louder than the target at MAX_PEAK without saturation: trim.
        return samples * (target / attack_level(samples)), 0.0
    low, high = 0.0, 2.0
    for _ in range(24):
        mid = (low + high) / 2.0
        level = attack_level(soft_knee(samples, mid)) * MAX_PEAK
        if level < target:
            low = mid
        else:
            high = mid
    shaped = soft_knee(samples, high) * MAX_PEAK
    return shaped, high


def build(layers: list[tuple[str, float, float, float, float]],
          cache: Path) -> np.ndarray:
    length = 0
    parts: list[tuple[np.ndarray, int]] = []
    for source_id, start, end, gain, offset in layers:
        raw, rate = load_source(source_id, cache)
        piece = trim(to_rate(raw, rate), start, end)
        piece = high_pass(piece)
        peak = float(np.max(np.abs(piece))) or 1.0
        piece = piece / peak * gain
        at = int(offset * RATE)
        length = max(length, at + len(piece))
        parts.append((piece, at))
    mix = np.zeros(length, dtype=np.float64)
    for piece, at in parts:
        mix[at:at + len(piece)] += piece
    return mix


def limit_decoded_peak(path: Path, samples: np.ndarray) -> tuple[np.ndarray, float]:
    """Write Vorbis, decode it again, and lower the gain if the encoder overshoots 1.0."""
    peak = 0.0
    for _ in range(4):
        sf.write(path, samples.astype(np.float32), RATE, format="OGG", subtype="VORBIS",
                 compression_level=VORBIS_QUALITY)
        decoded, _ = sf.read(path, always_2d=True)
        peak = float(np.max(np.abs(decoded)))
        if peak <= 0.99:
            return samples, peak
        samples = samples * (0.98 / peak)
    return samples, peak


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", help="directory holding <id>_hq.mp3 source previews")
    args = parser.parse_args()
    cache = cache_dir(args.source)
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    for name, (attack_target, fade_out, layers) in RECIPES.items():
        mix = build(layers, cache)
        mix = fade(mix, 0.002, fade_out)
        mix, drive = match_attack(mix, attack_target)
        path = OUT_DIR / name
        written, decoded_peak = limit_decoded_peak(path, mix)
        final_attack = attack_level(written)
        rms = float(np.sqrt(np.mean(written ** 2)))
        print(f"{name}: {len(written) / RATE:.2f}s drive={drive:.2f} attack={final_attack:.3f} "
              f"peak={decoded_peak:.3f} rms={rms:.4f} {path.stat().st_size} bytes")
    return 0


if __name__ == "__main__":
    sys.exit(main())
