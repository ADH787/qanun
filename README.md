# Qanun — قانون

Qanun is a Material 3 Expressive Android companion for the qanun (and, as a test feature, the oud and guitar): live tuner, metronome, Arabic maqam theory with a mandal map, sheet-music library, composer, audio-to-notation, flashcards, ear training and recordings — fully in English and Arabic (RTL).

The interface follows the ii-tools / Download Navi Expressive design language: Google Sans Flex for Latin, **Marhey** for Arabic, Material You dynamic colour, tonal hero cards, Material Shapes, and a floating pill navigation bar.

![Tuner](docs/screenshots/tuner.png)
![Maqams](docs/screenshots/maqams.png)

## Features

- **Tuner** — always-listening live YIN pitch detection, cents gauge, rolling cents graph, A4 tuning reference (415–466 Hz), and open-string reference tones for Qanun (26 courses), Oud (test) and Guitar (test).
- **Metronome** — tempo 30–260 BPM, tap tempo, time signatures, accents, subdivisions and count-in.
- **Maqams & scales** — 23 Arabic maqams and 15 Western scales, ajnas, scale notes with playback, and the 26-course qanun mandal map (104 mandals, four per course, natural at two pulled). Experimental oud fretless quarter-tone fingerboard map and guitar tablature with ½ quarter-tone bends.
- **Library** — built-in public-domain and original melodies with staff engraving and playback, a composer with quarter tones, and WAV audio → notation with MusicXML/MIDI export.
- **Practice** — staff-reading flashcards (tap or play answer with pitch detection; play-answer requires a clear, steady note held for ~1.2 s), ear training (intervals, scales/maqams, chords, notes), and private waveform recordings.
- **Themes** — System / Light / Dark / AMOLED, Material You dynamic colour toggle.
- **Languages** — English and Arabic, full RTL layout and complete translation of the interface, maqam/scale descriptions, scores, quizzes and errors. The Arabic UI uses Marhey; the launcher name is قانون on Arabic devices.

## Download

- **Current:** [v2.0 release](../../releases/tag/v2.0) — `Qanun-2.0.apk` (version 2.0 / 7, `com.qanunnative.app`).
- **Original pre-redesign builds:** [v1.2 debug](../../releases/tag/v1.2) and [v1.3 release](../../releases/tag/v1.3), preserved unchanged from 22 November 2026 in [`archive/`](archive/README.md).

> The APK is signed with the Android debug key, matching earlier development builds.

## History

| When (real dates) | What |
| --- | --- |
| 2026-10-27/28 | QanunNative project scaffolded and first Kotlin sources written (`audio/`, `data/`, screens). |
| 2026-11-22 | Pre-redesign builds installed on the device: v1.2 debug (18:37) and v1.3 release (18:43), preserved in `archive/`. |
| 2026-12-30 | Material 3 Expressive redesign, full Arabic support, Marhey, corrected mandal model, guitar tabs, pill nav; repository created on GitHub. |
| 2026-12-31 | Play-answer sensitivity setting, instrument icons cleanup, archive releases, repository made public. |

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
- Design language follows ii-tools and the Download Navi Expressive fork.

Font preview specimens live in [`font-specimens/`](font-specimens/).
