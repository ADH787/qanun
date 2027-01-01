# Qanun — قانون

Qanun is a Material 3 Expressive Android companion for the qanun (and, as a test feature, the oud and guitar): live tuner, metronome, Arabic maqam theory with a mandal map, sheet-music library, composer, audio-to-notation, flashcards, ear training and recordings — fully in English and Arabic (RTL).

The interface uses Material 3 Expressive: Google Sans Flex for Latin, **Marhey** for Arabic, Material You dynamic colour, tonal hero cards, Material Shapes, and a floating pill navigation bar.

![Tuner](docs/screenshots/tuner.png)
![Maqams](docs/screenshots/maqams.png)

## Features

- **Tuner** — always-listening live YIN pitch detection, cents gauge, rolling cents graph, A4 tuning reference (415–466 Hz), open-string reference tones for Qanun (26 courses), Oud and Guitar, a step-by-step **tuning wizard** (with mandal-aware quarter-tone targets when a maqam is chosen for the qanun), and a **drone** (root + fifth, selectable root and volume).
- **Metronome** — tempo 30–260 BPM, tap tempo, time signatures, accents, subdivisions, count-in, **Arabic iqaʿat** (Maqsum, Baladi, Saidi, Masmudi, Ayyub, Wahda with dum/tak patterns) and **rhythm training** (tap-the-beat accuracy).
- **Maqams & scales** — 23 Arabic maqams and 15 Western scales, **maqam of the day**, **root/key picker** (transpose any maqam to 14 roots), scale notes, **sayr phrase** playback, **jins playback with map highlighting** (lower/upper jins), **interactive mandal lab** (tap levers to change the tuning and identify matching maqams), and the 26-course qanun mandal map (104 mandals, four per course, natural at two pulled). Experimental oud fretless quarter-tone fingerboard with 4 tuning presets; guitar tablature with 5 tunings, capo 0–7, tab playback and chord ideas.
- **Library** — 21 built-in public-domain and original melodies (including new Saba, Kurd, Sikah, Hijazkar studies and sayr phrases), staff engraving with **tempo/speed (0.5×–1×), A-B bar looping**, **transpose** (−3…+3 semitones, save a copy), **share composition**, a composer with quarter tones, **MusicXML import**, and WAV audio → notation with MusicXML/MIDI export.
- **Practice** — daily goal & streak card, staff-reading flashcards (tap or play answer with pitch detection and **weak-note prioritisation**; play-answer sensitivity slider in Settings), ear training (**quarter-tone intervals, maqam identification by sayr phrase in random keys, chords, notes, jins ear training, melodic dictation with 3–5 notes, weak-area prioritisation**), and private waveform recordings with **metronome click while recording**, **practice loops, speed 0.5×–1×, rename, trim and share**.
- **Data & reference** — **backup & restore** (settings, scores and recordings as a zip), **Arabic music glossary**, home-screen **maqam-of-the-day widget**, **font size (85–130%)**, landscape/tablet-friendly layout.
- **Themes** — System / Light / Dark / AMOLED, Material You dynamic colour toggle.
- **Languages** — English and Arabic, full RTL layout and complete translation of the interface, maqam/scale descriptions, scores, quizzes, settings and errors. The Arabic UI uses Marhey; the launcher name is قانون on Arabic devices.

## Download

- **Current:** [v2.2 release](../../releases/tag/v2.2) — `Qanun-2.2.apk` (version 2.2 / 9, `com.qanunnative.app`).
- **Original pre-redesign builds:** [v1.2 debug](../../releases/tag/v1.2) and [v1.3 release](../../releases/tag/v1.3), preserved unchanged from 22 November 2026 in [`archive/`](archive/README.md).

> The APK is signed with the Android debug key, matching earlier development builds.

## History

| When (real dates) | What |
| --- | --- |
| 2026-10-27/28 | QanunNative project scaffolded and first Kotlin sources written (`audio/`, `data/`, screens). |
| 2026-11-22 | Pre-redesign builds installed on the device: v1.2 debug (18:37) and v1.3 release (18:43), preserved in `archive/`. |
| 2026-12-30 | Material 3 Expressive redesign, full Arabic support, Marhey, corrected mandal model, guitar tabs, pill nav; repository created on GitHub. |
| 2026-12-31 | Play-answer sensitivity setting, instrument icons cleanup, nav/button/icon polish, notation fixes, v2.1 release, archive releases, repository made public. |
| 2027-01-02 | v2.2: jins/sayr playback, root picker, mandal lab, iqaʿat, tuning wizard, drone, quarter-tone ear training, jins & dictation, rhythm training, MusicXML import, transpose/practice loops, take management, backup/restore, glossary, widget, tunings/capo, font size, landscape. |

The pre-redesign source was not under Git, so the original APKs are archived as releases rather than backdated commits.

## Build

Requirements: JDK 17+ (JDK 21 tested), Android SDK with platform 37 and build-tools 36.

```bash
JAVA_HOME=/path/to/jdk-21 ANDROID_HOME=/path/to/Android/Sdk ./gradlew :app:assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Run the unit tests:

```bash
JAVA_HOME=/path/to/jdk-21 ANDROID_HOME=/path/to/Android/Sdk ./gradlew :app:testDebugUnitTest
```

`local.properties` (pointing at your Android SDK) is not committed.

## Notes on the mandal model

- A standard Arabic qanun layout: 26 courses from G2 to D6, four mandals on every course (104 total).
- Each course rests at the C-major natural with two mandals pulled (52 at rest); each quarter-tone alteration moves one mandal, and pulled levers light from the outer end in.
- All maqams and scales are checked by unit tests to fit their mandal positions.

## Fonts and credits

- **Google Sans Flex** — © Google LLC, SIL Open Font License 1.1 (`app/src/assets/fonts/OFL-GoogleSansFlex.txt`).
- **Marhey** — SIL Open Font License 1.1 (`app/src/assets/fonts/OFL-Marhey.txt`).
- **Material Symbols Rounded** — © Google LLC, Apache License 2.0 (subset bundled).
- **Noto Music** — SIL Open Font License 1.1 (staff clef glyphs).
- Maqam intervals and ajnas follow the jins-driven model used by <https://github.com/joetessy/qanun>.

Font preview specimens live in [`font-specimens/`](font-specimens/).
