# /// script
# requires-python = ">=3.10"
# dependencies = ["numpy"]
# ///

import os
import wave
import numpy as np

SR = 44100
RAW_DIR = os.path.join("app", "src", "main", "res", "raw")
KT_DIR = os.path.join("app", "src", "main", "java", "com", "wakebolt", "app", "data", "audio")
os.makedirs(RAW_DIR, exist_ok=True)
os.makedirs(KT_DIR, exist_ok=True)


def sawtooth(phase: np.ndarray) -> np.ndarray:
    return 2.0 * (phase / (2.0 * np.pi) - np.floor(0.5 + phase / (2.0 * np.pi)))


def square(phase: np.ndarray) -> np.ndarray:
    return np.sign(np.sin(phase))


def master_loud_wav(filename: str, signal: np.ndarray, drive: float = 2.2) -> None:
    signal = signal - np.mean(signal)
    peak = np.max(np.abs(signal))
    if peak > 0:
        signal = signal / peak
    signal = np.tanh(signal * drive)
    signal = signal / np.max(np.abs(signal)) * 0.966  # -0.3 dBFS brickwall

    fade_n = int(0.008 * SR)
    signal[:fade_n] *= np.linspace(0.0, 1.0, fade_n)
    signal[-fade_n:] *= np.linspace(1.0, 0.0, fade_n)

    out_path = os.path.join(RAW_DIR, filename)
    pcm = np.int16(np.clip(signal, -1.0, 1.0) * 32767)
    with wave.open(out_path, "w") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())
    rms_db = 20.0 * np.log10(max(np.sqrt(np.mean(signal ** 2)), 1e-9))
    print(f"Generated {out_path} ({len(signal)/SR:.2f}s | RMS {rms_db:.2f} dBFS)")


def generate_all() -> None:
    # 01. Nuclear Klaxon (10s)
    t = np.linspace(0, 10.0, int(SR * 10.0), endpoint=False)
    cycle = t % 1.0
    env = np.where(cycle < 0.65, 1.0, 0.0)
    drop = np.where(cycle > 0.55, 1.0 - 0.18 * (cycle - 0.55) / 0.10, 1.0)
    ph1 = 2 * np.pi * np.cumsum(440.0 * drop) / SR
    ph2 = 2 * np.pi * np.cumsum(466.16 * drop) / SR
    ph3 = 2 * np.pi * np.cumsum(880.0 * drop) / SR
    ph4 = 2 * np.pi * np.cumsum(1760.0 * drop) / SR
    master_loud_wav(
        "loud_01_nuclear_klaxon.wav",
        (0.45 * sawtooth(ph1) + 0.45 * sawtooth(ph2) + 0.35 * square(ph3) + 0.25 * np.sin(ph4)) * env,
        drive=1.8,
    )

    # 02. Hyper Digital Beep (8s)
    t = np.linspace(0, 8.0, int(SR * 8.0), endpoint=False)
    sec = t % 1.0
    beep_on = ((sec < 0.10) | ((sec >= 0.15) & (sec < 0.25)) | ((sec >= 0.30) & (sec < 0.40)) | ((sec >= 0.45) & (sec < 0.55))).astype(float)
    freq = np.where((t % 2.0) < 1.0, 2850.0, 3150.0)
    ph = 2 * np.pi * np.cumsum(freq) / SR
    master_loud_wav("loud_02_hyper_digital_beep.wav", (0.65 * square(ph) + 0.35 * np.sin(ph * 0.5)) * beep_on, drive=1.8)

    # 03. Airhorn Stadium Blast (8s)
    t = np.linspace(0, 8.0, int(SR * 8.0), endpoint=False)
    bar = t % 2.0
    horn_env = np.where((bar < 0.18) | ((bar >= 0.24) & (bar < 0.42)) | ((bar >= 0.48) & (bar < 1.45)), 1.0, 0.0)
    vib = 1.0 + 0.008 * np.sin(2 * np.pi * 22.0 * t)
    horn = np.zeros_like(t)
    for base_f, amp in [(392.0, 0.35), (493.88, 0.35), (587.33, 0.30), (783.99, 0.30), (1174.66, 0.25), (1567.98, 0.20)]:
        ph = 2 * np.pi * np.cumsum(base_f * vib) / SR
        horn += amp * (0.7 * sawtooth(ph) + 0.3 * square(ph))
    master_loud_wav("loud_03_airhorn_stadium_blast.wav", horn * horn_env, drive=1.8)

    # 04. Metallic Fire Bell (8s)
    t = np.linspace(0, 8.0, int(SR * 8.0), endpoint=False)
    strike_env = np.exp(-((t * 18.0) % 1.0) * 14.0)
    burst_gate = np.where((t % 2.0) < 1.75, 1.0, 0.0)
    bell = np.zeros_like(t)
    for f, a in [(980.0, 0.3), (1470.0, 0.35), (2120.0, 0.4), (2790.0, 0.45), (3640.0, 0.35), (4410.0, 0.25)]:
        bell += a * np.sin(2 * np.pi * f * t + 1.5 * np.sin(2 * np.pi * 120.0 * t))
    master_loud_wav("loud_04_fire_bell_metal.wav", bell * (0.35 + 0.65 * strike_env) * burst_gate, drive=1.8)

    # 05. Hardstyle Wake-Up Anthem (12.8s, 150 BPM)
    beat_dur = 60.0 / 150.0
    dur = 32 * beat_dur
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    beat_t = t % beat_dur
    kick_ph = 2 * np.pi * np.cumsum(48.0 + 190.0 * np.exp(-beat_t * 32.0)) / SR
    kick = np.tanh(np.sin(kick_ph) * 4.5) * np.exp(-beat_t * 5.0)
    noise = np.random.default_rng(42).uniform(-1.0, 1.0, len(t))
    hat = noise * np.exp(-(((t + beat_dur * 0.5) % beat_dur) * 45.0)) * 0.35
    melody = [
        440.0, 440.0, 523.25, 659.25, 587.33, 523.25, 493.88, 523.25,
        349.23, 349.23, 440.0, 523.25, 659.25, 587.33, 523.25, 440.0,
        392.0, 392.0, 493.88, 587.33, 783.99, 659.25, 587.33, 493.88,
        659.25, 783.99, 880.0, 880.0, 987.77, 880.0, 783.99, 659.25,
    ]
    idx = np.clip((t / beat_dur).astype(int), 0, len(melody) - 1)
    note_f = np.array([melody[i] for i in idx])
    note_t = t % beat_dur
    lead_env = np.where(note_t < beat_dur * 0.85, np.exp(-note_t * 2.2), 0.0)
    supersaw = sum(sawtooth(2 * np.pi * np.cumsum(note_f * d) / SR) for d in [0.992, 0.997, 1.0, 1.003, 1.008, 2.0]) / 6.0
    bass_roots = [110.0] * 8 + [87.31] * 8 + [98.0] * 8 + [82.41] * 8
    bass_ph = 2 * np.pi * np.cumsum(np.array([bass_roots[i] for i in idx])) / SR
    bass_env = np.where((beat_t >= beat_dur * 0.45) & (beat_t < beat_dur * 0.95), 1.0, 0.0)
    bass = (0.6 * sawtooth(bass_ph) + 0.4 * square(bass_ph)) * bass_env
    master_loud_wav("loud_05_hardstyle_wakeup_anthem.wav", 0.55 * kick + 0.50 * supersaw * lead_env + 0.35 * bass + hat, drive=1.8)

    # 06. Emergency Siren Sweep (8s)
    t = np.linspace(0, 8.0, int(SR * 8.0), endpoint=False)
    sweep = 1600.0 + 1100.0 * np.sin(2 * np.pi * 0.5 * t - np.pi / 2)
    ph1 = 2 * np.pi * np.cumsum(sweep) / SR
    ph2 = 2 * np.pi * np.cumsum(sweep * 1.5) / SR
    master_loud_wav("loud_06_emergency_siren_sweep.wav", 0.65 * sawtooth(ph1) + 0.35 * square(ph2), drive=1.8)

    # 07. Submarine Dive Klaxon (10s)
    t = np.linspace(0, 10.0, int(SR * 10.0), endpoint=False)
    cyc = t % 2.0
    freq = np.piecewise(
        cyc,
        [cyc < 0.35, (cyc >= 0.35) & (cyc < 0.80), (cyc >= 0.80) & (cyc < 1.35), cyc >= 1.35],
        [
            lambda x: 240.0 + 300.0 * (x / 0.35) ** 0.7,
            lambda x: 540.0 + 20.0 * np.sin(2 * np.pi * 12.0 * x),
            lambda x: 540.0 - 330.0 * ((x - 0.80) / 0.55) ** 1.2,
            0.0,
        ],
    )
    amp = np.piecewise(
        cyc,
        [cyc < 0.04, (cyc >= 0.04) & (cyc < 1.25), (cyc >= 1.25) & (cyc < 1.38), cyc >= 1.38],
        [lambda x: x / 0.04, 1.0, lambda x: 1.0 - (x - 1.25) / 0.13, 0.0],
    )
    buzz = 1.0 + 0.25 * np.sin(2 * np.pi * 42.0 * t)
    ph1 = 2 * np.pi * np.cumsum(freq) / SR
    ph2 = 2 * np.pi * np.cumsum(freq * 2.0) / SR
    ph3 = 2 * np.pi * np.cumsum(freq * 3.0) / SR
    ph5 = 2 * np.pi * np.cumsum(freq * 5.0) / SR
    master_loud_wav(
        "loud_07_submarine_dive_klaxon.wav",
        (0.50 * sawtooth(ph1) + 0.45 * square(ph2) + 0.40 * sawtooth(ph3) + 0.30 * np.sin(ph5)) * amp * buzz,
        drive=2.6,
    )

    # 08. Turbo Brass Reveille (9.6s)
    step = 0.2
    G4, C5, E5, G5, REST = 392.0, 523.25, 659.25, 783.99, 0.0
    pattern = [
        G4, C5, E5, C5, G4, E5, C5, C5, E5, C5, G4, E5, C5, G4, C5, REST,
        E5, E5, E5, E5, G5, E5, C5, E5, C5, E5, C5, E5, G5, G5, E5, REST,
        G4, C5, E5, G5, G5, E5, C5, G4, G4, C5, E5, G5, C5 * 2, C5 * 2, C5 * 2, REST,
    ]
    dur = len(pattern) * step
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    idx = np.clip((t / step).astype(int), 0, len(pattern) - 1)
    note_f = np.array([pattern[i] for i in idx])
    note_t = t % step
    brass_env = np.where(
        note_f > 0,
        np.minimum(note_t / 0.012, 1.0)
        * np.where(note_t < step * 0.88, 1.0, np.maximum(0.0, 1.0 - (note_t - step * 0.88) / (step * 0.12))),
        0.0,
    )
    vib = 1.0 + 0.004 * np.sin(2 * np.pi * 6.0 * t)
    ph_a = 2 * np.pi * np.cumsum(note_f * vib) / SR
    ph_b = 2 * np.pi * np.cumsum(note_f * 1.005 * vib) / SR
    ph_hi = 2 * np.pi * np.cumsum(note_f * 2.0 * vib) / SR
    brass = (0.50 * sawtooth(ph_a) + 0.45 * sawtooth(ph_b) + 0.35 * square(ph_hi)) * brass_env
    white = np.random.default_rng(101).uniform(-1.0, 1.0, len(t))
    snare_t = t % (step * 2.0)
    snare = 0.32 * (
        0.45 * np.sin(2 * np.pi * (210.0 * np.exp(-snare_t * 25.0)) * snare_t) * np.exp(-snare_t * 18.0)
        + 0.55 * white * np.exp(-snare_t * 28.0)
    )
    master_loud_wav("loud_08_military_bugle_reveille.wav", brass + snare, drive=2.3)

    # 09. Cyber Railgun Pulse (8s)
    t = np.linspace(0, 8.0, int(SR * 8.0), endpoint=False)
    cyc = t % 2.0
    charge_f = 300.0 * (9.5 ** np.clip(cyc / 0.85, 0.0, 1.0))
    charge_ph = 2 * np.pi * np.cumsum(charge_f) / SR
    charge = (0.55 * sawtooth(charge_ph) + 0.35 * np.sin(charge_ph * 1.5)) * (cyc < 0.85) * np.clip(cyc / 0.15, 0.0, 1.0)
    burst_on = (((cyc >= 0.88) & (cyc < 1.06)) | ((cyc >= 1.12) & (cyc < 1.30)) | ((cyc >= 1.36) & (cyc < 1.78))).astype(float)
    fm = 420.0 * np.sin(2 * np.pi * 65.0 * t)
    b1 = 2 * np.pi * np.cumsum(2950.0 + fm) / SR
    b2 = 2 * np.pi * np.cumsum(1475.0 + fm * 0.5) / SR
    burst = (0.60 * square(b1) + 0.45 * sawtooth(b2)) * burst_on
    imp_t = np.maximum(cyc - 0.88, 0.0)
    impact = np.sin(2 * np.pi * (180.0 * np.exp(-imp_t * 22.0)) * imp_t) * np.exp(-imp_t * 14.0) * (cyc >= 0.88) * 0.7
    master_loud_wav("loud_09_cyber_railgun_pulse.wav", charge + burst + impact, drive=2.5)

    # 10. Rooster & Pan Chaos (8s)
    t = np.linspace(0, 8.0, int(SR * 8.0), endpoint=False)
    cyc = t % 2.0
    pan = np.zeros_like(t)
    modes = [(587.0, 0.35), (892.0, 0.40), (1340.0, 0.45), (1985.0, 0.50), (2740.0, 0.45), (3620.0, 0.35)]
    for hit_t in [0.0, 0.22, 0.44]:
        dt_h = cyc - hit_t
        act = (dt_h >= 0.0) & (dt_h < 0.35)
        lt = np.where(act, dt_h, 0.0)
        clang = sum(a * np.sin(2 * np.pi * f * lt + 1.2 * np.sin(2 * np.pi * 175.0 * lt)) for f, a in modes)
        pan += clang * np.where(act, np.exp(-lt * 14.0), 0.0)
    crow_f = np.piecewise(
        cyc,
        [cyc < 0.65, (cyc >= 0.65) & (cyc < 0.80), (cyc >= 0.80) & (cyc < 0.96), (cyc >= 0.96) & (cyc < 1.15), (cyc >= 1.15) & (cyc < 1.82), cyc >= 1.82],
        [
            0.0,
            lambda x: 900.0 + 450.0 * (x - 0.65) / 0.15,
            lambda x: 1150.0 + 650.0 * (x - 0.80) / 0.16,
            lambda x: 1400.0 + 950.0 * (x - 0.96) / 0.19,
            lambda x: 2350.0 - 1150.0 * ((x - 1.15) / 0.67) ** 1.3 + 90.0 * np.sin(2 * np.pi * 34.0 * x),
            0.0,
        ],
    )
    crow_env = np.where((cyc >= 0.65) & (cyc < 1.82), 1.0, 0.0)
    crow_env *= np.where(((cyc >= 0.78) & (cyc < 0.81)) | ((cyc >= 0.94) & (cyc < 0.97)), 0.15, 1.0)
    crow_ph = 2 * np.pi * np.cumsum(crow_f) / SR
    crow = (0.60 * sawtooth(crow_ph) + 0.40 * square(crow_ph * 1.5)) * crow_env
    master_loud_wav("loud_10_rooster_pan_chaos.wav", 0.75 * pan + 0.70 * crow, drive=2.4)

    # 11. Shockwave Wake-Up Drop (13.71s, 140 BPM)
    beat = 60.0 / 140.0
    dur = 32 * beat
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    bar_t = t % (4 * beat)
    kick = np.zeros_like(t)
    for kt in [0.0, 1.5 * beat]:
        dt_k = bar_t - kt
        act = (dt_k >= 0.0) & (dt_k < 0.35)
        lt = np.where(act, dt_k, 0.0)
        kph = 2 * np.pi * np.cumsum(55.0 + 220.0 * np.exp(-lt * 34.0)) / SR
        kick += np.where(act, np.tanh(np.sin(kph) * 4.0) * np.exp(-lt * 8.0), 0.0)
    dt_s = bar_t - 2.0 * beat
    act_s = (dt_s >= 0.0) & (dt_s < 0.30)
    lt_s = np.where(act_s, dt_s, 0.0)
    noise2 = np.random.default_rng(202).uniform(-1.0, 1.0, len(t))
    snare_d = np.where(act_s, (0.55 * np.sin(2 * np.pi * (240.0 * np.exp(-lt_s * 18.0)) * lt_s) + 0.65 * noise2) * np.exp(-lt_s * 11.0), 0.0)
    bar_idx = np.clip((t / (4 * beat)).astype(int), 0, 7)
    roots = [164.81, 164.81, 196.00, 196.00, 130.81, 130.81, 146.83, 185.00]
    wobs = [4.0, 6.0, 4.0, 8.0, 4.0, 6.0, 8.0, 12.0]
    root_f = np.array([roots[i] for i in bar_idx])
    wob_hz = np.array([wobs[i] / (4 * beat) for i in bar_idx])
    lfo = 0.5 + 0.5 * np.sin(2 * np.pi * np.cumsum(wob_hz) / SR)
    car_ph = 2 * np.pi * np.cumsum(root_f) / SR
    mod_ph = 2 * np.pi * np.cumsum(root_f * 2.0) / SR
    wobble = np.tanh(np.sin(car_ph + (1.5 + 5.5 * lfo) * np.sin(mod_ph)) * 2.2) * (0.45 + 0.55 * lfo)
    stabs = [1318.5, 0, 1568.0, 1318.5, 1975.5, 0, 1568.0, 1318.5, 1568.0, 0, 1975.5, 1568.0, 2093.0, 0, 1975.5, 1568.0]
    stab_f = np.array([stabs[i] for i in ((t / (beat * 0.5)).astype(int)) % len(stabs)])
    stab_env = np.where(stab_f > 0, np.exp(-(t % (beat * 0.5)) * 9.0), 0.0)
    stab_ph = 2 * np.pi * np.cumsum(stab_f) / SR
    lead = (0.55 * sawtooth(stab_ph) + 0.45 * square(stab_ph * 1.004)) * stab_env
    master_loud_wav("loud_11_shockwave_wakeup_drop.wav", 0.55 * kick + 0.65 * snare_d + 0.60 * wobble + 0.45 * lead, drive=2.4)


if __name__ == "__main__":
    generate_all()
    print("\nDone! Drop app/src/main/res/raw/*.wav into your Android project (or convert to .ogg with ffmpeg).")