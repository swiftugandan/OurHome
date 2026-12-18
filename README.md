# OurHome

**Plan. Share. Get it done.**

OurHome is an Android household operations app built with Kotlin, Jetpack Compose, and Firebase. Its goal is to eliminate single-point-of-failure family administration by pairing every task, routine, and goal with structured **Execution Context**—portal links, vault tags, provider contacts, reference numbers, and step-by-step instructions—so any household member can pick up and finish any item without back-and-forth messaging.

---

## Key Features

### 1. Three Core Modules
- **To-Dos:** Single-occurrence tasks with assignees, beneficiaries, priorities, due dates, and strict cutoff reminders.
- **Admin Routines:** Cyclical household operations with recurrence cadences, cutoff rules, and inactivity check-ins.
- **Values & Growth:** Non-task family principles, developmental goals, and progress trackers.

### 2. Zero Form-Fatigue & Multi-Task Smart Capture
- **Natural Language Single-Line Input:** Type or dictate sentences like *"Book Daniel's cello lesson with Sarah for Tuesday, assigned to Faith"* to automatically extract structured tasks.
- **Multi-Task Smart Parse:** Extract and batch-review multiple tasks at once from pasted notes, voice recordings, multi-photo gallery selections, camera scans, PDFs, or shared emails/attachments.
- **Android Share Sheet & Email Intents:** Share plain text, HTML emails, `.eml` messages, PDFs, or images directly from other apps (such as Gmail or Drive) into OurHome to create tasks.
- **Provider Templates:** Reusable profiles (School, Swim Club, Music Teacher, Doctor, Landlord, etc.) that pre-populate portal URLs, contacts, vault keys, reference codes, and instructions.

### 3. Execution Detail Cards (Hand-Off Ready)
- **Open Portal / Link** directly in the browser or linked app.
- **Call / Message Contact** via one-tap dialer or SMS launcher.
- **Copy Vault Tag / Reference Code** to the clipboard in one tap.
- **Markdown Instructions & Status Tracking:** `Not Started`, `In Progress`, `Waiting On Reply`, and `Completed`.

### 4. AI Household Co-Pilot (Firebase AI Logic)
- **Multi-Task Smart Parsing & Auto-Enrichment** using household history and provider templates.
- **One-Tap Message Drafter** for polite emails/texts to teachers, coaches, or clinics.
- **Workload Balance Insights** across household members.
- **Follow-Up Prompts** when items sit in *Waiting On Reply* for more than 72 hours.

### 5. Shared Household, Alerts & Backup
- **Google Sign-In & Role-Based Access:** Built on Firebase Auth + Credential Manager with **Admin**, **Member**, and **Read-Only** roles.
- **6-Character Invite Code & QR Sharing:** Create or join households seamlessly.
- **Dynamic Beneficiaries:** Assign items to individual children, adults, pets, properties, or **Whole Family**.
- **Cutoff Notifications & CSV Export:** Schedule deadline lead-time alerts and export active/completed history as Google Sheets-ready CSV snapshots.

---

## Tech Stack

- **UI:** Kotlin, Jetpack Compose, Material Design 3, Navigation Compose
- **Architecture:** MVVM with `StateFlow` and lifecycle-aware collection (`collectAsStateWithLifecycle`)
- **Backend & Auth:** Firebase Authentication (Google Sign-In via Jetpack Credential Manager), Cloud Firestore, Firebase App Check
- **Generative AI:** Firebase AI Logic (`com.google.firebase:firebase-ai`)
- **Preferences & Media:** Jetpack DataStore, Coil, Android Photo Picker, FileProvider
- **Testing:** JUnit 4, Kotlin Coroutines Test, Robolectric

---

## Project Structure

```text
├── .github/workflows/
│   ├── ci.yml                 # PR & main branch unit tests + debug APK build
│   └── release.yml            # Tagged release signing, checksums, GitHub Release & Play upload
├── app/
│   ├── build.gradle.kts       # App module config, dependencies, release/debug signing configs
│   └── src/
│       ├── main/java/com/example/
│       │   ├── MainActivity.kt
│       │   ├── data/          # Firestore, AI Co-Pilot, and DataStore repositories
│       │   ├── export/        # CSV / Google Sheets backup engine
│       │   ├── firebase/      # Firebase initialization & App Check provider
│       │   ├── model/         # Domain models (HouseholdItem, Household, ProviderTemplate, etc.)
│       │   ├── notifications/ # Cutoff reminder scheduling & BroadcastReceiver
│       │   ├── share/         # Share sheet / .eml / PDF / image intent parser
│       │   └── ui/            # Auth, Screens, Modals, Components, Theme, ViewModels
│       └── test/java/com/example/ # JVM unit & Robolectric tests
├── firebase-blueprint.json    # Firestore collection & schema specification
├── firestore.rules            # Zero-trust Firestore security rules
├── firestore.test.js          # Firestore rules verification suite
└── LICENSE                    # MIT License
```

---

## Local Development Setup

### Prerequisites
- **JDK 21** (Temurin 21 recommended)
- **Android SDK** (`compileSdk 37`, `minSdk 24`, `targetSdk 37`)
- A Firebase project configured with Authentication (Google provider), Cloud Firestore, App Check, and Firebase AI Logic

### Configuration
1. **Firebase Config:** Place your Firebase `google-services.json` inside `app/`. (The project uses `googleServices.missing.passthrough=true` in `gradle.properties` so compilation still succeeds in CI environments without it.)
2. **Firestore Security Rules:** Deploy `firestore.rules` to your Firebase project:
   ```bash
   firebase deploy --only firestore:rules
   ```
3. **Environment File (optional):** Copy `.env.example` to `.env` if adding custom Secrets Gradle Plugin properties. Never commit `.env` or signing keystores.

### Build & Test Commands
```bash
# Run JVM unit and Robolectric tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug

# Build release APK and Android App Bundle (requires release signing env vars)
./gradlew :app:assembleRelease :app:bundleRelease
```

---

## CI & Release Pipeline

This repository includes two GitHub Actions workflows:

### 1. Continuous Integration (`.github/workflows/ci.yml`)
Runs automatically on pushes and pull requests to `main` / `master`:
- Sets up JDK 21 and Gradle caching.
- Runs `:app:testDebugUnitTest` and `:app:assembleDebug`.
- Uploads unit test reports and the debug APK as workflow artifacts.

### 2. Release Pipeline (`.github/workflows/release.yml`)
Triggers on version tag pushes (`v*`, e.g., `v1.0.0`) or manual `workflow_dispatch`:
1. Runs all unit and Robolectric tests (`:app:testDebugUnitTest`).
2. Decodes signing credentials (when configured) and builds signed `.apk` and `.aab` artifacts (`:app:assembleRelease` and `:app:bundleRelease`).
   - *If signing secrets are not yet configured, it logs a warning and builds a debug APK fallback.*
3. Generates `SHA256SUMS.txt` for every release artifact.
4. Publishes a **GitHub Release** with auto-generated release notes and attached `.apk`, `.aab`, and checksums.
5. Optionally uploads the `.aab` to **Google Play** (`internal`, `alpha`, `beta`, or `production` track) when `PLAY_SERVICE_ACCOUNT_JSON` is provided.

#### Generating an Upload Keystore
`app/build.gradle.kts` expects the upload key alias **`upload`**:

```bash
keytool -genkeypair -v \
  -keystore upload-keystore.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000

base64 -w 0 upload-keystore.jks
```

#### Required GitHub Repository Secrets
Configure these under **Settings → Secrets and variables → Actions**:

| Secret | Required For | Description |
| --- | --- | --- |
| `RELEASE_KEYSTORE_BASE64` | Signed Releases | Base64-encoded JKS keystore containing key alias `upload` |
| `STORE_PASSWORD` | Signed Releases | Keystore password |
| `KEY_PASSWORD` | Signed Releases | Key password for alias `upload` |
| `GOOGLE_SERVICES_JSON_BASE64` | Optional Firebase Override | Base64-encoded `app/google-services.json` |
| `PLAY_SERVICE_ACCOUNT_JSON` | Optional Play Store Deploy | Google Play Console service account JSON |

#### Cutting a Release
```bash
git tag -a v1.0.0 -m "Release v1.0.0"
git push origin v1.0.0
```

---

## License

This project is licensed under the **MIT License** — see the [LICENSE](LICENSE) file for details.
