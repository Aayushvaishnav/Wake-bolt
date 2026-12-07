# Detailed Development Plan (`plan.md`)

This document outlines the engineering plan to build **Wake Bolt**—a focused, ultra-reliable Android alarm app centered on **Normal Alarms**, a **Math Wake-Up Mission**, and **Loud Music** playback.

*(Native Android with **Kotlin & Jetpack Compose** is used for direct, zero-latency control over `AlarmManager`, `ForegroundService`, `AudioManager`, and `Media3`.)*

---

## 1. Tech Stack

| Layer | Technology | Purpose |
| :--- | :--- | :--- |
| **Language** | Kotlin | Concise, coroutine-native Android development |
| **UI** | Jetpack Compose + Material 3 | Declarative UI matching `ui_ux_design_system_screen_blueprint.md` |
| **Architecture** | MVVM + Clean Architecture | Clean separation of UI, Domain, and Data |
| **DI** | Hilt (Dagger) | Dependency injection across Services, Receivers, & ViewModels |
| **Database** | Room (SQLite) | Storing alarms, math mission configs, snooze state, and sound metadata |
| **Audio** | Media3 (`ExoPlayer`) + `LoudnessEnhancer` / `DynamicsProcessing` | Gapless looping, `USAGE_ALARM` routing, speaker-safe volume boost |

*(CameraX, ML Kit, SensorManager, and DevicePolicyManager are intentionally excluded to keep the app lightweight, fast to build, and free of invasive permissions.)*

---

## 2. Core System Architecture & Reliability

Android aggressively kills background apps (Doze Mode, App Standby, OEM battery savers). To guarantee alarms **never** miss:

1. **Exact Scheduling:** Always use `AlarmManager.setAlarmClock(AlarmClockInfo, PendingIntent)`. This is the highest-priority alarm API on Android—it wakes the CPU from Doze Mode and shows the alarm icon in the system status bar.
2. **Reboot, Direct Boot & Timezone Persistence:**
   - Register a `BroadcastReceiver` for `ACTION_BOOT_COMPLETED`, `ACTION_LOCKED_BOOT_COMPLETED` (Direct Boot), `ACTION_TIME_CHANGED`, and `ACTION_TIMEZONE_CHANGED`.
   - Recalculate and reschedule all enabled alarms and any active snoozed alarms immediately on boot, time change, or DST transition.
   - **Direct Boot Storage Note:** Store the Room database (or a lightweight alarm schedule mirror) in **Device Encrypted Storage** via `context.createDeviceProtectedStorageContext()` so `LOCKED_BOOT_COMPLETED` can read schedules before the user unlocks their phone.
3. **Full-Screen Ringing Service & Activity:**
   - When the alarm fires, launch a **Foreground Service** (`foregroundServiceType="mediaPlayback"`) with a high-priority, non-dismissible notification and a `FullScreenIntent` targeting `AlarmRingActivity`. *(Do not use `shortService`, which times out after 3 minutes.)*
   - In `AlarmRingActivity`, use `setShowWhenLocked(true)` and `setTurnScreenOn(true)` so the alarm and Math mission appear directly over the lock screen **without** prompting for the user's PIN/biometric (`requestDismissKeyguard()` is only called after dismissal if navigating into the app).
   - Intercept back navigation via `OnBackPressedCallback` while a Math mission is active so the user cannot back out of an active alarm.
4. **Required Permissions (Android 14+ / API 34+):**
   - `USE_EXACT_ALARM` (auto-granted for alarm clock apps; include a `SCHEDULE_EXACT_ALARM` check/fallback if revoked)
   - `USE_FULL_SCREEN_INTENT` (verify `NotificationManager.canUseFullScreenIntent()` during onboarding and link to `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` if denied)
   - `POST_NOTIFICATIONS`
   - `WAKE_LOCK`
   - `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PLAYBACK` *(mandatory on Android 14+)*
   - `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (guided onboarding prompt)

---

## 3. Feature Specifications

### A. Normal Alarm Function
- **Time & Repeat:** Hour/Minute/AM-PM selection, one-shot or recurring weekday masks (`S M T W T F S`), labels, and next-ring countdown (`Ring in 13hr 28min`).
- **Dismissal:** Clean **Slide to Dismiss** (or large Dismiss button) when `MissionType == NONE`.
- **Snooze:** Configurable snooze duration (e.g., 5, 10, 15 min) and max snooze count (`0` to disable snooze, or `1–5` / unlimited). Active snooze target timestamps are persisted in Room so reboots never lose a snoozed alarm.
- **Vibration:** Toggleable vibration synced to the alarm lifecycle using `VibrationEffect.createWaveform()` with `USAGE_ALARM`.

### B. Math Wake-Up Mission
- **Mission Configuration:** Toggleable per alarm (`None` vs `Math`) with:
  - **Difficulty Tiers:**
    - `Easy`: Single-digit addition/subtraction (e.g., `7 + 5`, non-negative results)
    - `Normal`: Two-digit addition/subtraction (e.g., `47 + 86`, `82 - 39`)
    - `Hard`: Mixed multiplication + addition/subtraction (e.g., `14 × 6 + 19`)
    - `Extreme`: Multi-step two-digit multiplication/division (e.g., `23 × 7 + 48`)
  - **Problem Count:** Configurable `1–10` problems.
- **UX & Edge Cases:**
  - All subtraction problems guarantee `a >= b` so answers are always non-negative integers (keeping the custom numeric keypad fast and simple).
  - Wrong answers trigger haptic error feedback + shake animation and clear only the current input (never resetting already-completed problems).
  - Optional **"Mute briefly while solving"** toggle (ducks music volume for ~8 seconds on each keypress, snapping back to full blast if idle) so loud music doesn't make thinking impossible while still preventing sleeping through it.

### C. Volume Lock & Audio Focus
- **Audio Focus & Alarm Stream:** Play through `AudioAttributes.USAGE_ALARM` and request `AUDIOFOCUS_GAIN_TRANSIENT` so background media pauses cleanly while bypassing Silent/Vibrate modes.
- **Volume Lock (Optional per alarm or global setting):**
  - Inside `AlarmRingActivity`, intercept `KEYCODE_VOLUME_UP` and `KEYCODE_VOLUME_DOWN` in `onKeyDown` to block manual lowering.
  - Inside `AlarmRingService`, register a `ContentObserver` on `Settings.System.CONTENT_URI` to immediately restore `AudioManager.STREAM_ALARM` to the configured target volume if changed externally.

---

## 4. Loud Music Engine & Audio Pipeline

### A. Sound Sources (`Built-in` + `My Music`)
1. **Built-in Loud Music & Tones (`res/raw/`):**
   - Bundle high-energy, royalty-free / CC0 music tracks (e.g., upbeat synth/rock/EDM drops from Pixabay Music, Mixkit, or Free Music Archive CC0) plus 1–2 classic emergency alarm tones.
   - **No quiet intros:** Trim tracks to start immediately on the energetic hook/chorus so they wake the user from second `0`, and loop seamlessly with `ExoPlayer.REPEAT_MODE_ONE`.
2. **User's Own Music (`My Music` via Storage Access Framework):**
   - Let users pick any `.mp3`, `.wav`, `.ogg`, `.m4a`, or `.flac` file via `ACTION_OPEN_DOCUMENT`.
   - **Critical Reliability Rule:** Do **not** rely solely on the temporary SAF `Uri` (which can break after reboot or if the user moves/deletes the file). Immediately **copy the selected audio file into app-private internal storage** (`context.filesDir/custom_alarms/`) when selected, and keep a bundled `res/raw/` track as an automatic fallback if playback ever fails.

### B. Mastering Music for Maximum Phone Speaker Loudness
Phone speakers cannot reproduce sub-bass (`<200 Hz`) and human hearing is most sensitive around `2–4 kHz`. Normal music tracks waste speaker headroom on bass and sound quiet at 100% system volume.

Use the included [master_alarm_music.py](file:///home/aayush/My_files/10_projects/wake_bolt/scripts/master_alarm_music.py) script (powered by `ffmpeg`) to convert any music file into a loud, phone-speaker-optimized `.ogg` loop ready for `res/raw/`:
- **High-pass filter (`220 Hz`):** Cuts wasted sub-bass so the speaker plays louder without muddy distortion.
- **Presence boost (`2.8 kHz`):** Emphasizes frequencies where phone speakers and human ears have peak sensitivity.
- **Dynamic compression + brickwall limiter + EBU R128 normalization (`-8 LUFS`):** Brings quiet sections up and maximizes perceived loudness without digital clipping.
- **Optional intro trim & crossfaded loop:** Starts straight on the loud section.

```bash
uv run scripts/master_alarm_music.py path/to/song.mp3 --start 25 --duration 30 -o mastered_alarms
```

### C. In-App Loudness Boost & Safe Playback
- **Configurable Fade-In:** Default to **Instant Full Volume** (`Off`) when loud music is selected, with optional `5s`, `15s`, or `30s` ramp-up.
- **Loudness Boost (`Off` / `Medium +4 dB` / `Max +8 dB`):**
  - Attach `LoudnessEnhancer(audioSessionId)` for quieter user-imported songs (`My Music`).
  - Pair with Android's `DynamicsProcessing` (API 28+ multiband compressor + limiter) or limit boost to `0–400 mB` on pre-mastered `Built-in` tracks to prevent speaker crackling and clipping.

---

## 5. Phased Development Roadmap (2–3 Weeks)

### Phase 1: Core Reliability & Alarm Engine (Days 1–5)
- Set up Kotlin + Jetpack Compose + Hilt + Room (with Device Encrypted Storage support).
- Implement `AlarmEntity`, `AlarmDao`, `AlarmScheduler` (`setAlarmClock()`), and `BootReceiver` (`BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED`, `TIME_CHANGED`, `TIMEZONE_CHANGED`).
- Build the onboarding permission flow (`USE_EXACT_ALARM`, `USE_FULL_SCREEN_INTENT`, `POST_NOTIFICATIONS`, Battery Optimization).
- Build `AlarmRingService` (`mediaPlayback` FGS) and `AlarmRingActivity` (lock-screen overlay + Back-button guard).

### Phase 2: UI & Loud Music Audio Engine (Days 6–10)
- Implement the `ui_ux_design_system_screen_blueprint.md` theme, Home screen (`Alarm` list), Create/Edit Alarm bottom sheet, and Settings screen.
- Bundle mastered `.ogg` loud music tracks into `res/raw/`.
- Build the Sound Picker (`Built-in` and `My Music` with local file copying + live preview).
- Integrate `ExoPlayer` (`REPEAT_MODE_ONE`, `USAGE_ALARM`, `AUDIOFOCUS_GAIN_TRANSIENT`), optional fade-in, `LoudnessEnhancer` / `DynamicsProcessing`, and Volume Lock (`ContentObserver` + `onKeyDown`).

### Phase 3: Math Mission & Normal Dismissal (Days 11–14)
- Implement `AlarmRingActivity` dual mode: clean **Normal Dismiss/Snooze** UI and **Math Mission** UI (4 difficulty tiers, `1–10` problems, custom keypad, error shake, optional typing volume duck).
- Persist snooze state in Room and verify normal + math end-to-end flows.

### Phase 4: Hardening & Device Testing (Days 15–18)
- Test Doze Mode wake-up via ADB:
  ```bash
  adb shell dumpsys deviceidle force-idle
  ```
- Test device reboot rescheduling, snooze-across-reboot, lock-screen dismissal without PIN prompt, custom `My Music` playback when source file is deleted, and real-speaker loudness distortion limits.
- Add an in-app **Reliability Checklist** in Settings (permission status + OEM battery-saver links for Samsung, Xiaomi, OnePlus, Pixel).
