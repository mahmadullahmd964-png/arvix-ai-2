# ARVIX - build guide (beginner)
1. Unzip ARVIX_AI_ASSISTANT.zip.
2. Android Studio > Open > choose the `android-app` folder. Wait for Gradle sync (needs internet; it downloads the Gradle wrapper).
3. Plug in your phone (USB debugging on) > press Run. For an APK: Build > Build APK(s).
4. Allow Microphone and Contacts when asked.

## Bengali / Hindi voices
Tap "Test voice" for each language. A red cross means the voice is missing.
Settings > System > Languages > Text-to-speech > Google Speech Services > Install voice data > pick Bengali / Hindi.
Speech recognition: Settings > Google > Voice > Languages, add Bengali (India) and Hindi, and download offline languages.

## Honest status
Working: splash (logo, name, "Created by MAHMADULLAH"), speech-to-text, text-to-speech, language detection by script, manual language choice, commands in EN/BN/HI (open apps, call with confirmation, WhatsApp chat with message pre-filled, flashlight, battery, search).
Not yet built: Firebase login, admin dashboard, backend AI chat (Ask shows a setup message), alarms/timers, wake word.
Auto-detect limit: Android cannot identify the language before you speak, so Auto uses your last language; you can switch by chip.

---
## v2: Firebase login, admin, wake word, navigation
### 1. Firebase (free Spark plan is enough)
1. console.firebase.google.com > Add project > Build > Authentication > Get started > enable Email/Password.
2. Build > Firestore Database > Create (production mode) > Rules tab > paste `firebase/firestore.rules` > Publish.
3. Project settings > Add Android app, package name `com.arvix.app` > download `google-services.json` > put it in `android-app/app/`. Sync Gradle.
### 2. Make yourself admin (once)
Register in the phone app (or Firebase console > Authentication > Add user), then on your PC:
`cd backend && npm install && set GOOGLE_APPLICATION_CREDENTIALS=path\to\serviceAccount.json && node scripts/grant-admin.js you@email.com`
(Mac/Linux: `export GOOGLE_APPLICATION_CREDENTIALS=...`). Customers can never set this; rules block the role field.
### 3. Admin website
Project settings > Web app > copy config into `admin-dashboard/.env` (copy `.env.example`). Then `cd admin-dashboard && npm install && npm run dev`. Needs Node.js 18+.
### Wake word - honest notes
Settings > "Wake word" starts a foreground service with a permanent notification. Say "ARVIX"; you get a "tap to talk" notification (Android 10+ will not let background apps open screens). It uses Google speech recognition continuously, may drain battery, may restart with small gaps, and needs internet on some phones. Recognition is English-tuned, so Bengali/Hindi wake words are matched only if the recognizer outputs them.
### Not built yet
AI backend and real chat answers; admin AI/app management pages (providers, limits, announcements, maintenance); usage statistics; suspend is checked at login and app start by the app (client side), so a hardened version needs a Cloud Function to disable the Auth account; alarms/timers; persistent chat history; language/voice settings screen.
