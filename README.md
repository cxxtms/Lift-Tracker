# Lift Tracker

An Android strength-training log with a Wear OS companion. Plan routines, log every set in the gym, follow your progress over time, and ask an AI coach (with your own API key) about your training. Workouts go to **Health Connect**, and your data stays on your phone unless you back it up.

<p>
  <img src="docs/screenshots/01_workout.png" width="24%" alt="Workout tab">
  <img src="docs/screenshots/02_active_workout.png" width="24%" alt="Logging a workout">
  <img src="docs/screenshots/03_routines.png" width="24%" alt="Routines">
  <img src="docs/screenshots/06_profile.png" width="24%" alt="Profile dashboard">
</p>

<sub>Screenshots show the app's built-in sample data.</sub>

## Features

**Logging workouts**
- Start an empty workout or a routine, then log each set: weight & reps, bodyweight reps, duration, or weight & distance.
- Set types: warm-up, normal, failure and drop set. Previous values are shown next to each set.
- Rest timer per exercise, with an alert notification and a live workout notification while you train.
- Plate loading guide on barbell sets: which plates to put on each side for the set's weight, with your bar weight and the plate sizes your gym has (kg or lb). When the plates can't make the weight exactly, it offers the nearest load.
- Reorder, replace or add exercises mid-workout; add notes; save a finished workout as a new routine.

**Routines and exercises**
- Routines organised in folders, with an editor for exercises, sets, rest times and notes.
- Alternatives for an exercise in a routine: swipe its card left or right during the workout to choose which one to do today.
- An exercise library with pictures, animations, how-to steps and target muscles, filterable by muscle group and equipment.
- Per-exercise summary (best set, estimated 1RM, volume records), full history and charts.
- Create your own exercises, or link one as an alias of a library exercise so its history counts together.

**Progress**
- Profile dashboard: workouts, volume, duration and sets per week, month or year.
- Statistics, a monthly report, a training calendar with each day's routine name, and a muscle heat map of what you trained.
- Body weight and body fat, read from and written to Health Connect.

**AI coach (bring your own model)**
- Providers: Anthropic Claude, OpenAI, Google Gemini, or any OpenAI-compatible API (OpenRouter, DeepSeek, Qwen, Kimi, GLM, SiliconFlow, Groq, xAI, Mistral, Ollama, LM Studio…). API keys are encrypted with the Android Keystore.
- Chat with a coach that sees your recent training.
- Coach's note: injuries, goals and preferences that every AI request reads. Write them yourself, or let the coach add them from the chat.
- Ask the coach to adjust a routine in the chat; you review the change and accept it before anything is saved.
- AI help that writes into the app: fill in a new exercise, set up a routine from a description, or optimise an existing routine.

**Voice input**
- A microphone in the exercise searches, the coach chat, routine notes and the AI forms: speak English, Chinese or both in one sentence.
- Recognises offline with a speech model you download once in Settings → Voice Input (136 MB), or with the phone's own recognizer.
- Knows lifting words in both languages (bodybuilding, powerlifting, Olympic weightlifting, CrossFit and more), the exercises in your library and words you add, and puts misheard ones right ("front squad" → front squat).

**English and Chinese**
- The phone and watch apps are in English and Simplified Chinese, exercise names included. The phone app follows the phone or your choice in Settings → Language; the watch app follows the watch.
- Exercises are found by their Chinese or English name in either language. Step-by-step instructions are in English.

**Wear OS watch app**
- Start an empty workout or a routine from the watch, follow the current exercise, complete sets and adjust weight or reps.
- Rest timer with −15 / skip / +15 and a vibration when rest ends.
- Heart rate from the watch is recorded with the workout and written to Health Connect.

**Your data**
- Import workout history from CSV (Hevy-style export columns) and routines from JSON.
- Export workouts and routines to CSV or JSON.
- Backups encrypted with a password, to a file or a WebDAV folder (Nextcloud, a NAS…), manually or on a schedule.

## Screenshots

| Workout | Logging | Routines | Exercises | Exercise detail |
| --- | --- | --- | --- | --- |
| ![](docs/screenshots/01_workout.png) | ![](docs/screenshots/02_active_workout.png) | ![](docs/screenshots/03_routines.png) | ![](docs/screenshots/04_exercises.png) | ![](docs/screenshots/05_exercise_detail.png) |

| Profile | Statistics | Calendar | AI coach | Settings |
| --- | --- | --- | --- | --- |
| ![](docs/screenshots/06_profile.png) | ![](docs/screenshots/07_statistics.png) | ![](docs/screenshots/08_calendar.png) | ![](docs/screenshots/09_coach.png) | ![](docs/screenshots/10_settings.png) |

## Install

Download the APKs from the [latest release](https://github.com/sunrisewestern/Lift-Tracker/releases/latest):

- `LiftTracker-<version>.apk`: the phone app, Android 8.0 (API 26) or newer. The offline speech model needs a 64-bit ARM phone (nearly all current ones); others dictate with the phone's own recognizer.
- `LiftTracker-Wear-<version>.apk`: the watch app, Wear OS 3 (API 30) or newer. Install it on the watch with `adb install` (Wireless debugging on the watch). Phone and watch apps are signed with the same key, which the Wearable Data Layer requires.

Health Connect features need the Health Connect app (built into Android 14 and newer). Grant permissions in Settings → Health Connect.

## Build

The Gradle project lives in `app/` and has two modules: `app` (phone) and `wear` (watch). Both share code in `app/shared/`.

Speech recognition uses [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx), which isn't on Maven. Download its AAR once (50 MB) before the first build:

```bash
curl -fL --create-dirs -o app/app/libs/sherpa-onnx-1.13.8.aar https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.13.8/sherpa-onnx-1.13.8.aar
```

```bash
cd app
./gradlew :app:assembleDebug :wear:assembleDebug
```

Run the unit tests:

```bash
cd app
./gradlew testDebugUnitTest
```

Run the Compose UI tests on an emulator:

```bash
cd app
./gradlew :app:connectedDebugAndroidTest
```

`ReadmeScreenshotsTest` regenerates the screenshots above from the sample data and saves them to `/sdcard/Android/data/com.lifttracker.app/files/readme-screenshots/` on the device.

### Release signing

Release builds are signed when these properties are set in `~/.gradle/gradle.properties` (never in the project):

```properties
HEALTHANALYZER_STORE_FILE=/path/to/release.jks
HEALTHANALYZER_STORE_PASSWORD=…
HEALTHANALYZER_KEY_ALIAS=…
HEALTHANALYZER_KEY_PASSWORD=…
```

Without them, `assembleRelease` produces unsigned APKs.

## Releases (GitHub Actions)

[`.github/workflows/release.yml`](.github/workflows/release.yml) runs the unit tests and builds signed release APKs for the phone and the watch:

- On a push to `main` that changes `app/version.properties` (the version of both apps), it tags `v<version>` and publishes a GitHub release (skipped when that tag already exists).
- Pushing a `v*` tag does the same for that tag.
- Pull requests and manual runs build the APKs as workflow artifacts.

Release notes come from `release-notes/<version>.md` when present. The workflow needs these repository secrets: `RELEASE_KEYSTORE_BASE64` (the keystore, base64-encoded), `HEALTHANALYZER_STORE_PASSWORD`, `HEALTHANALYZER_KEY_ALIAS` and `HEALTHANALYZER_KEY_PASSWORD`.

## Credits

- Muscle map drawing in `com.fittribe.musclemap` (see its `LICENSE`).
- Offline speech recognition: [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) and the X-ASR model (both Apache-2.0), and Silero VAD (MIT).
