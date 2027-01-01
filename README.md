# CEE Medico Nepal — Native Android App

Native Kotlin + Jetpack Compose + Material 3 Android application for **CEE Medico Nepal** (`https://ceemediconepal.xyz`), connected directly to existing Firebase project `nmcle-94a3d`.

---

## Key Features

- **3 Independent Exam Modules:** `NMCLE` (`mcq_sets`), `PGCEE` (`neetpg_mcq_sets`), and `Nursing License` (`nursing_license_mcq_sets`) with isolated progress, analytics, bookmarks, mistakes, and leaderboards.
- **Google Authentication & 5-State Access Control:** Credential Manager Google Sign-In, 1-day free demo policy, Approved/Premium, Pending Verification, Blocked Account lock screen, and Expired subscription gating.
- **Practice MCQ Engine:** Subject -> Chapter -> Question drill, Instant / Silent / Exam Simulation modes, option strike-out, bookmarking, personal notes, and zoomable diagram viewer.
- **Full Mock Examination Engine:** Countdown timer, Room auto-save & interrupted exam restoration, 5-state interactive Question Palette, configurable negative marking, duplicate-submit guard, and subject breakdown review.
- **Daily PYQ Challenge (NST `Asia/Kathmandu`):** Daily scheduled quizzes with live NST midnight countdown and single-attempt enforcement.
- **Study Cards & Clinical Notes:** Structured pearls, mnemonics, flip flashcards, zoomable clinical images, adjustable font scale, and Resume Last Read.
- **Wrong Answer Notebook, Bookmarks, Analytics & Leaderboards:** Custom Compose Canvas activity charts, weak/strong subject insights, and deterministic leaderboard rankings.
- **eSewa Subscription Workflow:** Launch offer plans (NPR 199 – 1499), Android Photo Picker screenshot upload to Firebase Storage, and admin approval status tracking.
- **Offline Caching & Background Sync:** Room SQLite cache + WorkManager periodic/immediate sync + FCM push notification channels.

---

## Tech Stack

- **UI:** Kotlin, Jetpack Compose, Material 3 (Light/Dark + Ocean Blue, Medical Teal, Indigo presets), Adaptive NavigationBar / NavigationRail, Plus Jakarta Sans + Lora typography.
- **Architecture:** MVVM + Repository pattern + Manual DI (`AppContainer`).
- **Backend & Auth:** Firebase Authentication (Credential Manager Google Sign-In), Firebase Realtime Database (`nmcle-94a3d`), Firebase Storage, Firebase Cloud Messaging.
- **Local Persistence & Sync:** Room Database (with Paging 3), DataStore Preferences, Coil, WorkManager, Kotlin Serialization.

---

## Important Firebase Console Setup (Debug Google Sign-In)

`app/google-services.json` is configured for package **`com.ceemediconepal.app`** in Firebase project **`nmcle-94a3d`**.

If you test a **debug** APK with Google Sign-In, register this repository's debug SHA-1 fingerprint in **Firebase Console -> Project Settings -> Your Apps (`com.ceemediconepal.app`) -> Add fingerprint**:

- **Debug SHA-1:** `94:D6:97:45:EF:FE:7C:30:51:1E:8B:84:09:3F:CD:A6:97:0D:42:F5`
- **Debug SHA-256:** `83:D9:59:94:31:FF:86:8B:04:37:51:AD:91:02:C9:98:43:41:F4:EC:6B:AD:6B:78:C1:69:50:4D:A3:7B:70:8C`

Also register your **release upload keystore SHA-1 / SHA-256** (and Play App Signing SHA-1 if distributing on Google Play) in the same Firebase Console app entry.

---

## Cloud Build with GitHub Actions (No Android Studio Required)

The repository includes `.github/workflows/android-build.yml`, which runs automatically on push/PR to `main`/`master` or via manual **Run workflow** dispatch:

1. Runs unit & Robolectric tests (`./gradlew testDebugUnitTest`).
2. Builds an installable **Debug APK** (`app-debug.apk`).
3. Builds a **Release APK** (`app-release.apk`) and **Android App Bundle** (`app-release.aab`) when signing secrets are configured.
4. Uploads all build artifacts cleanly under the GitHub Actions run summary.

### Required GitHub Repository Secrets for Signed Release APK / AAB

Add these under **GitHub Repository -> Settings -> Secrets and variables -> Actions**:

| Secret Name | Value |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | Base64-encoded `.jks` upload keystore (`base64 -w 0 my-upload-key.jks`) |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password for key alias `upload` |

*(If signing secrets are not yet added, the workflow still builds and uploads `app-debug.apk` and skips signed release artifacts cleanly.)*

---

## Documentation

- See `docs/FIREBASE_SCHEMA_MAPPING.md` for full RTDB paths, payload mappings, and access control field rules.
