# Audio EQ

A modern, system-wide Android audio equalizer built with **Kotlin** and **Jetpack Compose**, featuring Material Design 3 and dynamic Monet theming. It delivers rich sound customization, headphone calibration, a hearing test and acoustic profiles across Legacy, ADB/Shizuku, and Root modes.

> **This is a fork** of [Lucksom/Audio_EQ](https://github.com/Lucksom/Audio_EQ). Both projects live side by side — pick the one you like better.
> This fork focuses on a clean, reliable effect pipeline and a simple, child-friendly UI: every effect follows its switch, everything is optional.

<p align="center">
  <img src="screenshots/01_presets.png" width="31%" alt="Presets with a standard preset per device" />
  <img src="screenshots/02_equalizer.png" width="31%" alt="10-band equalizer" />
  <img src="screenshots/03_sound.png" width="31%" alt="Sound: tilt, intensity, volume contour and loudness leveler" />
</p>
<p align="center">
  <img src="screenshots/04_effects.png" width="31%" alt="Effects and audio profiles" />
  <img src="screenshots/05_hearing.png" width="31%" alt="AutoEq and hearing profile" />
  <img src="screenshots/06_settings.png" width="31%" alt="Settings with status messages switch" />
</p>

---

## What this fork does differently

### Rebuilt effect pipeline
The whole effect chain was rewired from scratch:
* **Every switch really switches.** Each effect keeps a desired state: *off* releases the effect completely, *on* creates it fresh, enables it first and only then applies its settings. Values that the effect engine would silently drop are no longer lost.
* **Self-healing.** A watchdog checks every 3 seconds that each effect is still attached and enabled and repairs it if Android or another app took it away. On a change of output device all effects are re-armed.
* **3D and Room now work in Legacy mode too.** Android suspends global effects while other apps run their own effects; this fork places them directly on the players' audio sessions instead.
* **Bass without drowning.** An honest bass-enhancer scale, a frequency-weighted bass headroom that only tames big boosts, and no hidden compressor — strong bass stays clean and does not pump.
* Gentler **3D surround** curve: low values give a subtle widening instead of instant "cinema".

### New: Room effect
A subtle small-room reverb — *"like a small stage instead of a dry studio"*. Simply on or off.

### New: Loudness leveler
Evens out quiet and loud radio stations and apps, so you don't have to reach for the volume all the time. A gentle 3:1 leveler with slow release (no pumping in pauses) and an adjustable **boost for quiet sources**.

### Hearing test & sound target
* Yes/no hearing test for each ear with your own headphones (about 4 minutes), with an age reference curve.
* **Sound target**: Neutral, Natural, Warm or Clarity — on the same level, so switching never makes it quieter.

### Standard preset per device
Long-press a preset and tick **"Standard for &lt;device&gt;"**: that headset (or the phone speaker) always starts with this preset when it connects. Without a standard, a device keeps its last sound. Device switching is detected reliably, even while the app is closed.

### Simpler UI
* Long-press a preset for one small dialog: standard for this device, save settings, delete.
* Tips show only once; a **Status messages** switch turns the notes at the top off (problems are still shown).
* Full **German translation** that follows the phone language, with proper hyphenation of long words.

---

## Installation & Important First-Time Setup

### 1. Google Play Protect Notice (Installing the GitHub APK)
Because **Audio EQ** is distributed directly via GitHub Releases (outside the Google Play Store) and includes optional **Root** and **Shizuku** system-level audio access, **Google Play Protect** may flag or block the APK during installation.

* When installing the APK, if a Play Protect warning appears, tap **More details → Install anyway**.
* If Play Protect still blocks installation, temporarily pause Play Protect scanning:
  1. Open **Google Play Store** → tap your **Profile icon** → **Play Protect**.
  2. Tap the **Settings** gear icon in the top-right corner.
  3. Temporarily turn off **Scan apps with Play Protect**, install the Audio EQ APK, and you may turn Play Protect back on afterward.

### 2. Important: Turn Off Your Built-in System Equalizer
> **IMPORTANT (Fresh Install):** Right after installing Audio EQ, please **turn off your phone's built-in system equalizer and audio effects** in **Android Settings → Sound & vibration → Sound effects / Equalizer**.
>
> Running two equalizers at the same time causes distorted, clipped, or buzzy sound — especially when boosting bass, Virtual Bass, or Subwoofer.

---

## Key Features

### 1. Dual Independent Power Controls
* **Master Power Button**: Located in the top header, globally turns all equalizer and audio effects on or off.
* **Equalizer Toggle**: Located on the Equalizer card, toggles only the 10-band equalizer and presets while allowing Tone controls, Enhancers, and Subwoofer to continue working independently.

### 2. 10-Band Graphic Equalizer
* Clean, fluid vertical sliders across 10 octave bands: `31 Hz`, `62 Hz`, `125 Hz`, `250 Hz`, `500 Hz`, `1 kHz`, `2 kHz`, `4 kHz`, `8 kHz`, and `16 kHz`, backed by a 31-band `DynamicsProcessing` DSP pipeline.
* Frequency bands grouped into intuitive sections: **Bass**, **Mids**, **Treble**, and **Air**, with a live frequency response graph.
* Overall **Intensity** control (`50%` to `150%`) to scale the entire equalizer curve smoothly with a single gesture.

### 3. Built-in & Custom Equalizer Presets
* **9 Built-in Presets**: Flat, Rock, Jazz, Pop, Classical, Hip-Hop, Blues, Electronic, and Metal.
* **Custom Presets**: Adjust any slider to customize the curve, and save your own named presets using the **Save preset** button. Long-press a preset to make it the standard of the connected device, save into it or delete it.

### 4. Audio Profiles & Enhancers
* **Audio Profiles** (route-adapted for Built-in Speakers, Wired Headphones, USB DAC, and Bluetooth):
  * **Dynamic**: Adaptive full-range balance combining punchy bass, vocal clarity, and natural spatial width.
  * **Video**: Cinema-tuned 3D binaural surround staging with strong dialogue presence and deep low-end impact.
  * **Music**: Direct hi-fi stereo tuning with warm low-end weight and airy treble detail.
  * **Voice**: Speech-focused formant boost with low-frequency rumble reduction for podcasts, calls, and videos.
  * **Off**: Full manual control over every individual enhancer module.
* **Deep Bass**: 3-stage sub-bass extension (`38 Hz` low-shelf, `47 Hz` fundamental peak, and `210 Hz` anti-mud pocket) that stacks cleanly with Bass Enhancer or Subwoofer.
* **Bass Enhancer**: Punchy low-end boost (`0–6 dB`) with optional **Virtual Bass** harmonic synthesis for deeper bass perception on small drivers and earbuds.
* **Dialogue Enhancer**: Adjustable spoken-voice clarity boost (`0–16`) that lifts vocal formants while cleaning up low-mid mud.
* **3D Surround**: Adjustable binaural spatial width control with HRTF imaging.
* **Room**: Subtle small-room reverb, simply on or off.

### 5. Dedicated Subwoofer Module
* Independent **Subwoofer** card with adjustable **Intensity**, **Sub-Octave Mix**, **Low-Pass Crossover** (`55–120 Hz`), and **Auto Loudness** (Fletcher-Munson equal-loudness compensation at lower listening volumes).
* Automatically coordinates with Bass Enhancer to prevent double-boost distortion while stacking cleanly with Deep Bass.

### 6. AutoEq Headphone & IEM Calibration
* Integrated searchable database of headphone, earbud, and IEM measurement corrections from the AutoEq project.
* Automatic suggestion matching for connected Bluetooth and USB audio devices, with 31-band parametric or 10-band slider mapping and safe automatic headroom management.

### 7. Per-Device Profile Memory
* Automatically detects the active audio route: **Built-in Speaker**, **Wired Headphones**, **Bluetooth Audio**, or **USB DAC**.
* Independently remembers and restores presets, equalizer curves, enhancers, subwoofer settings, and tone levels for each connected output device.
* Optional **standard preset** per device that is always loaded when the device connects.

### 8. Tone & Customization Tools
* **Tone Controls**: Dedicated **Bass** and **Treble** tilt controls, **Volume Contour** (ISO 226 loudness compensation), **Loudness Leveler** (evens out quiet and loud sources), and a switchable **Knobs / Sliders** control style.
* **A/B Compare**: Instant toggle between processed audio and flat bypass.
* **Channel Balance & Split L/R EQ**: Adjust Left/Right stereo balance or tune independent equalizer curves for Left and Right channels.
* **USB DAC Bit-Perfect Mode**: Optional bit-perfect mixer routing for supported external USB DACs on compatible Android versions.
* **Selective Music-App Tracking & Theme Customization**: Choose specific apps to track in privileged modes, customize Material You seed colors and Dark/Light theme, and check for GitHub releases in-app.

### 9. Operating Modes
* **Legacy Mode (No Root / No Shizuku)**: Works universally across all device audio using **Global Mix 0 only** (single-pass processing with smooth low-end headroom management, gentle low-band compression, and an anti-buzz limiter so bass stays clean without double-processing).
* **ADB / Shizuku Mode**: Uses Shizuku to discover active app audio sessions and attach directly to app sessions (keeping Global Mix 0 disabled while app sessions are attached to prevent double-processing, with automatic Mix 0 fallback only when playback is active and no app sessions are exposed).
* **Root Mode**: Direct superuser session discovery and system-level audio control with mutually exclusive session attachment and automatic fallback.

---

## Building Releases

Release APKs are built manually via GitHub Actions (**Actions → Build and Release Android APK → Run workflow**). Pushing edits to documentation or code will not automatically trigger APK builds; manual workflow runs execute the unit test suite (`:app:testDebugUnitTest`) before assembling and publishing a signed release APK.

---

## Credits & Acknowledgements

* **[Shizuku](https://shizuku.rikka.app/)** by **[Rikka](https://github.com/RikkaApps/Shizuku)** — Enables non-root system-level session discovery and management through user-authorized elevated APIs.
* **[Lucksom/Audio_EQ](https://github.com/Lucksom/Audio_EQ)** — The original Audio EQ project this fork is based on.
* **[AutoEq](https://github.com/jaakkopasanen/AutoEq)** by **[Jaakko Pasanen](https://github.com/jaakkopasanen)** — The comprehensive open-source headphone calibration dataset and equalization profiles.

---

## License

This project is licensed under the **GNU General Public License v3.0** (GPL-3.0) — see the [LICENSE](LICENSE) file for details.
