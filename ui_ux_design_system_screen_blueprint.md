# UI/UX Design Specification (`design.md`)

This design system is tailored for **Wake Bolt**—a clean, high-utility Android alarm app focused strictly on **Normal Alarms**, a **Math Wake-Up Mission**, and **Loud Music** playback. It prioritizes instant half-asleep readability and unmistakable touch targets.

---

## 1. Visual Identity & Color Palette

The interface uses a **High-Contrast Soft Light** default theme with an **AMOLED Dark** mode for nighttime comfort.

### Light Mode (Primary)
| Token | Hex | Usage |
| :--- | :--- | :--- |
| `bg_canvas` | `#F4F6FA` | Main screen background |
| `bg_surface` | `#FFFFFF` | Alarm cards, bottom sheets, modals |
| `bg_surface_variant` | `#E9EDF5` | Unselected category pills, inactive toggle tracks |
| `text_primary` | `#1C212B` | Alarm times (`7:00 AM`), headings |
| `text_secondary` | `#6E7787` | Inactive alarm times, "Mission" labels, subtitles |
| `text_muted` | `#A9B2C3` | Inactive days of the week (`S`, `S`) |
| `accent_cyan` | `#21B8E0` | Active toggle switch, active weekday letters, selected radio buttons |
| `accent_coral` | `#F23847` | Primary FAB (`+`), urgent/dismiss actions |
| `accent_dark_pill` | `#1C212B` | Active sound category pill (`Loud Music`) |
| `overlay_scrim` | `#80000000` | Background dim behind modals |

### Dark Mode (Night-Friendly)
| Token | Hex | Usage |
| :--- | :--- | :--- |
| `bg_canvas` | `#0F1218` | Main screen background |
| `bg_surface` | `#1A1F29` | Alarm cards & modals |
| `text_primary` | `#F4F6FA` | Active alarm times |
| `accent_cyan` | `#2AC8F0` | Active toggles & highlights |
| `accent_coral` | `#FF4757` | FAB & urgent CTAs |

---

## 2. Typography

Use a clean geometric sans-serif (**Inter**, **Plus Jakarta Sans**, or **Roboto Flex**) with **tabular numerals (`tnum`)** enabled so digits never jitter during countdowns or time wheels.

- **Alarm Card Time:** `36sp` Bold, letter-spacing `-0.5sp` (`7:00`) + `18sp` Medium (`AM`)
- **Active Ring Clock:** `56sp` ExtraBold (`07:00`)
- **Math Equation:** `42sp` Bold (`47 + 86 = ?`)
- **Next Alarm Header:** `20sp` Bold (`Ring in 13hr 28min`)
- **Section / App Bar Title:** `18sp` SemiBold (`Sound`)
- **Body / List Item:** `15sp` Medium (`Hyper Bass Drop`)
- **Micro / Weekday Row:** `12sp` Bold (`S M T W T F S`)
- **Bottom Nav Label:** `11sp` Medium (`Alarms`, `Settings`)

---

## 3. Core UI Components

### A. Alarm Card
- **Shape:** Rounded rectangle, `20dp` corner radius, subtle elevation (`2dp` shadow in light mode).
- **Padding:** `20dp` horizontal, `18dp` vertical.
- **Layout:**
  - **Top-left:** Weekday row (`S M T W T F S`). Active days in `accent_cyan`, inactive in `text_muted` (shows `One-time` or `Tomorrow` if no repeat days are selected).
  - **Middle-left:** Large time display (`7:00 AM`) + optional alarm label. Uses `text_primary` when enabled, `text_secondary` when disabled.
  - **Middle-right:** Oversized pill toggle switch (`56dp × 32dp`). Active track: `accent_cyan`; Inactive track: `#C2C8D4`; Thumb: `#FFFFFF`.
  - **Bottom-left:** Mode badge — `Normal` (bell icon) or `Math` (`+-×` badge + difficulty/count, e.g., `Math · Normal · 3`).
  - **Bottom-right:** Vertical 3-dot overflow menu (`⋮`) for Duplicate, Preview, or Delete.

### B. Sound Picker & Loud Music Controls
- **Top Tabs:** Underlined tab bar (`Built-in`, `My Music`) with a `2dp` `accent_cyan` indicator.
- **Built-in Category Filter Row:** Horizontally scrollable rounded chips (`8dp` radius): `Loud Music`, `Upbeat`, `Alarm Tones`. Active chip uses `accent_dark_pill` with white text.
- **My Music Tab:**
  - Prominent **`+ Add Music from Device`** button (launches Android file picker, copies audio into private storage).
  - Shows copied track name, duration, and delete icon.
- **Track Row:** Full-width clickable row with `accent_cyan` radio button on the left, track title + duration in the middle, and an animated **audio waveform icon** on the right when previewing.

### C. Floating Action Button (FAB)
- **Style:** Circular (`56dp × 56dp`), `accent_coral` (`#F23847`) background, crisp white `+` icon (`24dp`), soft colored drop shadow.
- **Placement:** Bottom-right, `16dp` above the Bottom Navigation Bar.

### D. Bottom Navigation Bar
- **Height:** `64dp`, surface (`bg_surface`) with subtle top hairline divider.
- **Tabs (2):**
  1. **Alarms** (Alarm clock icon — alarm list & next-ring countdown)
  2. **Settings** (Gear icon — volume lock, default fade-in, loudness boost defaults, permission/battery reliability checklist)

---

## 4. Key Screen Flows

### 1. Home Screen (Alarm List)
- **Header:** Pill badge `Next alarm` above bold countdown text (`Ring in 13hr 28min`) and top-right overflow menu (`...`) for quick test alarm / sort.
- **Body:** Vertically scrolling `LazyColumn` of Alarm Cards with `12dp` spacing (and clean empty state when no alarms exist).
- **Footer:** Coral `+` FAB and 2-tab Bottom Navigation Bar.

### 2. Create / Edit Alarm Sheet
- **Time Picker:** Tactile vertical scroll wheel (Hour / Minute / AM-PM) with haptic tick feedback.
- **Repeat Selector:** Interactive circular day chips (`S M T W T F S`) + quick presets (`Weekdays`, `Weekends`, `Every day`).
- **Dismiss Mode (Segmented Control):**
  - **`Normal`** — Standard Slide-to-Dismiss / Dismiss button.
  - **`Math Mission`** — Reveals Difficulty selector (`Easy`, `Normal`, `Hard`, `Extreme`) + Problem Count stepper (`1–10`) + live sample preview (`14 × 6 + 19 = ?`).
- **Sound & Loudness Section:**
  - Selected track row opening the **Sound Picker** (`Built-in` / `My Music`).
  - Volume slider (`STREAM_ALARM` target level).
  - **Loudness Boost** selector (`Off`, `+4 dB`, `+8 dB`).
  - **Gradual Fade-In** selector (`Instant Loud` default, `5s`, `15s`, `30s`).
  - **Vibration** toggle.
- **Snooze Settings:** Snooze interval (`5`, `10`, `15 min`) and max snoozes (`Off`, `1`, `3`, `5`, `Unlimited`).

### 3. Active Ringing Screen (Full-Screen Lock-Screen Overlay)
Displayed directly over the lock screen without forcing PIN/biometric entry first.

* **Mode A — Normal Alarm:**
  - High-contrast dark background (`#0F1218`) with large clock (`07:00`), alarm label, and active music title.
  - Large pill **Slide to Dismiss** (or prominent `accent_coral` **Dismiss** button).
  - Secondary **Snooze (`10 min`)** button showing remaining snoozes (hidden if snooze is disabled or exhausted).

* **Mode B — Math Mission:**
  - Top bar: Current time, progress indicator (`Problem 1 / 3`), and optional small **Snooze** pill (if remaining).
  - Center: Large high-contrast equation card (`47 + 86 = ?`) + typed answer box (shakes & clears on wrong answer).
  - Bottom: Oversized custom numeric keypad (`0–9`, `Backspace`, `Submit` in `accent_cyan` — all answers are non-negative integers).
  - Optional **brief volume duck** indicator while actively typing answers.
