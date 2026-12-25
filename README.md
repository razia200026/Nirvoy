# Nirvoy (নির্ভয়) - Personal Safety Application

<div align="center">

**One touch sends an SOS with your location to the people you trust**

[![Android](https://img.shields.io/badge/Platform-Android-green.svg)](https://www.android.com/)
[![API](https://img.shields.io/badge/API-24%2B-brightgreen.svg?style=flat)](https://android-arsenal.com/api?level=24)
[![Version](https://img.shields.io/badge/Version-3.2.0-blue.svg)](https://github.com/razia200026/Nirvoy/releases)
[![License](https://img.shields.io/badge/License-Educational-orange.svg)](LICENSE)

</div>

---

## 📋 Table of Contents

- [Overview](#-overview)
- [Key Features](#-key-features)
- [Technology Stack](#-technology-stack)
- [System Architecture](#-system-architecture)
- [Emergency Trigger Mechanisms](#-emergency-trigger-mechanisms)
- [Installation & Setup](#-installation--setup)
- [Project Structure](#-project-structure)
- [Permissions Required](#-permissions-required)
- [How It Works](#-how-it-works)
- [Database Design](#-database-design)
- [Security & Privacy](#-security--privacy)
- [Publishing](#-publishing)
- [Testing & Performance](#-testing--performance)
- [Future Enhancements](#-future-enhancements)
- [Troubleshooting](#-troubleshooting)
- [Contributing](#-contributing)
- [Contact & Support](#-contact--support)

---

## 🔍 Overview

**Nirvoy** (নির্ভয়), meaning "Fearless" in Bengali, is an Android app for personal safety, for use in any country. In an emergency it alerts the people the user trusts, by SMS and by phone calls, and shows them on a live map where the user is. It needs neither an account nor the internet to send an SOS.

### Problem Statement

In emergency situations, victims often face critical challenges:
- 🚫 **Inability to manually call for help** during physical attacks or medical emergencies
- 📍 **Difficulty communicating precise location** information under duress
- 📹 **Inability to collect evidence** during assault or harassment incidents
- ⏱️ **Delayed response time** from traditional emergency systems
- 📱 **Background monitoring limitations** of existing safety apps

### Our Solution

Nirvoy addresses these challenges through:
- ✅ **Several ways to start an SOS** - SOS button, shaking the phone, the power button, and voice (beta)
- ✅ **SMS to every emergency contact**, with retries, then **a phone call to one after the other**
- ✅ **Live map in any browser** - contacts need no app, and are told what they can do
- ✅ **The right emergency number** in more than 200 countries and territories
- ✅ **Evidence Collection** - 60-second video with sound, which stays on the phone
- ✅ **Keeps running in the background**, with a guide for phones that close apps to save battery
- ✅ **Bangla and English**, light and dark mode, large text and screen readers

---

## 🚀 Key Features

### 1. Starting an SOS

#### 🆘 SOS Button
- **A tap** starts the countdown (10 seconds by default) with Cancel and Send now
- **Holding it for 2 seconds** sends the SOS right away
- **A status card** above it says whether an SOS would work, and fixes what is missing: contacts,
  permissions, location, SIM card, flight mode
- **Works without internet**: contacts, message and settings are kept on the phone

#### 🤝 Shake Detection
- **Triple shake pattern** (3 shakes, at most 3 seconds apart)
- **Configurable shake count** (1 to 5, or off)
- **Foreground service** for 24/7 monitoring
- **The phone can sleep meanwhile** if it has a motion sensor that wakes it. A shake is then noticed up to
  3 seconds later while the screen is off
- **Off until the user turns it on** on phones without such a sensor, because they have to stay awake all day.
  The home screen always shows which gestures work

#### 🔘 Power Button Trigger
- **Triple press detection** (3 presses, at most 1 second apart)
- **Works when screen is off**
- **Bypass lock screen** for emergency access
- **Customizable press count** (2 to 5, or off)

#### 🎤 Voice SOS (beta, off by default)
- **Call loudly, again and again, with a short pause after each call:** "Help me! Help me!" or "আমাকে বাঁচাও! আমাকে বাঁচাও!"
- **Works offline and with the screen off.** The phone listens by itself: no sound is recorded or sent
- **Can be tried out** on its screen, without sending anything
- **An extra, not a guarantee:** it can miss a call in loud noise or from far away, see [the tests](#4-voice-beta)

### 2. Location Services

#### 📍 Live GPS Tracking
- **5-second update intervals**, every 30 seconds after the first 15 minutes of an SOS
- **High accuracy mode** (8-15 meters in urban areas)
- **Battery efficient** location requests
- **Live page** at `https://nirvoy-app.web.app/track?id={shareId}`, in Bangla and English: the address, how
  old and how exact the position is, the battery level, call buttons, and what the contact can do now
- **Address in words** for the SMS and the SOS screen, to read out in an emergency call
- **Links stop working after 24 hours** for privacy

### 3. Reaching People

#### 📱 SMS
- **To all emergency contacts** (up to ten), in the language of the app
- **Your own message**, with a preview of the exact SMS
- **Google Maps link** with accuracy and time, the battery level, and the emergency number
- **More SMS follow** with the live link, the address, and new positions if there is no internet
- **Delivery status** per contact during an SOS, and a **retry mechanism** for failed sends
- **A last SMS** says that the user is safe
- **Test button** per contact

#### 📞 Calls
- **One contact after the other**, at most twice each, until the user stops it: a ringing phone is harder
  to miss than an SMS
- **Emergency numbers are never called automatically.** Android opens them in the phone app

#### 💬 Other apps
- **"I'm safe"** and **Share my location** open the messaging app of the user's choice

### 4. Evidence Collection

#### 📹 Video Recording
- **60-second background recording**
- **CameraX API** for modern camera implementation
- **720p resolution @ 30 FPS**
- **H.264/AAC encoding**
- **With sound**, if the microphone is allowed
- **Stays on the phone**, in Movies/Safety Evidence

### 5. Additional Features

- 🚀 **Guided start** in four steps: name, emergency contacts, permissions, and a test alert
- 🙋 **No account needed.** Signing up later keeps everything, and brings it to a new phone
- 🔑 **PIN to stop an SOS** (optional), so that nobody else can end it
- 👤 **Profile** with photo and medical details: blood group, allergies, illnesses and medicines
- ☎️ **Emergency numbers** of the country the phone is in, with helplines for women in 34 countries
- 📱 **Guide for phones** from Xiaomi, Samsung, Huawei, Honor, OPPO, realme, OnePlus, vivo, TECNO,
  Infinix, itel and ASUS, which otherwise close apps in the background
- ⏲️ **Countdown Timer** (5, 10 or 30 seconds, or none) for false alarm cancellation
- 🗑️ **Delete account and data**, in the app and [on the web](https://nirvoy-app.web.app/delete-account)
- 🌍 **Bangla and English**, as on the phone or chosen in the app
- 🌙 **Light and dark mode**

---

## 🛠️ Technology Stack

### **Core Technologies**
| Component | Technology | Version |
|-----------|-----------|---------|
| **Language** | Java 8 | built with JDK 17 or later |
| **Min SDK** | Android 7.0 (Nougat) | API 24 |
| **Target and compile SDK** | Android 16 | API 36 |
| **Build System** | Gradle (Kotlin DSL) | 8.11.1 |

### **Libraries**

| Library | Used for |
|---------|----------|
| Firebase Authentication and Realtime Database | Accounts, contacts, live location |
| Google Play services Location | Position |
| Credential Manager | Login with Google |
| CameraX | Video recording |
| Material Components (Material 3), AppCompat, SplashScreen | Design, dark mode, language per app |
| Android Image Cropper | Profile photo |
| sherpa-onnx, ONNX Runtime | Voice SOS: notices calls for help on the phone itself |

The versions are in [`app/build.gradle.kts`](app/build.gradle.kts) and
[`gradle/libs.versions.toml`](gradle/libs.versions.toml). The live page runs on Firebase Hosting and uses
Leaflet with OpenStreetMap. The font is Figtree, the icons are Material Symbols (licences in
`app/src/main/assets/licenses`).

---

## 🏗️ System Architecture

### Layered Architecture

```
┌─────────────────────────────────────────────────────────┐
│                 PRESENTATION LAYER                       │
│     Activities, Fragments, UI Components                 │
│  • MainActivity (Home, Contacts, Profile, Settings)      │
│  • SosActivity (Countdown and running SOS)               │
│  • WelcomeActivity, OnboardingActivity (Guided start)    │
│  • ScreenActivity (All other screens)                    │
└────────────────┬────────────────────────────────────────┘
                 │
┌────────────────┴────────────────────────────────────────┐
│              BUSINESS LOGIC LAYER                        │
│        Managers, Helpers, Detectors, Algorithms          │
│  • SosEngine (Countdown, Alerts, Follow-ups, Retries)    │
│  • CallChain (Calls one contact after the other)         │
│  • AddressFinder (Position in words)                     │
│  • EmergencyNumbers, Country (Numbers of each country)   │
│  • SmsGateway (SMS with real send/delivery results)      │
│  • LiveLocationSession (Live page on the web)            │
│  • SmsBatch (Test messages)                              │
│  • CallListener (Notices calls for help in the sound)    │
│  • ShakeDetector (Accelerometer Algorithm)               │
└────────────────┬────────────────────────────────────────┘
                 │
┌────────────────┴────────────────────────────────────────┐
│                  SERVICE LAYER                           │
│      Background Services, Broadcast Receivers            │
│  • SosService (Foreground): shake and power button       │
│    triggers, and every SOS                               │
│  • LocationTrackingService (Foreground, manual sharing)  │
│  • VoiceService (Foreground, own process, beta)          │
│  • VideoRecordingService (Foreground)                    │
│  • BootReceiver, Watchdog (Turn protection back on)      │
└────────────────┬────────────────────────────────────────┘
                 │
┌────────────────┴────────────────────────────────────────┐
│                   DATA LAYER                             │
│     Firebase, SharedPreferences, Local Storage           │
│  • Firebase Authentication                               │
│  • Firebase Realtime Database                            │
│  • SharedPreferences                                     │
└─────────────────────────────────────────────────────────┘
```

### Emergency Flow

Every trigger calls `SosService.trigger()`. From there on there is only one path:

1. **Countdown** (`SosActivity`, over the lock screen). Location and video recording start here.
2. **First alert** by SMS: name, message, Google Maps link with accuracy and time, battery level, and what
   to do. It uses only data stored on the phone, so it does not wait for the internet.
3. **Live link and address** in a second SMS, as soon as they are known. If there was no position yet, it
   follows here as well.
4. **Calls** to one contact after the other, 15 seconds after the first SMS. The user can stop them.
5. **Retries** for every contact separately until the SMS is sent. Android allows an app 30 SMS a minute, and a
   long one counts as several. Before that is used up, Nirvoy waits a little, and alerts those first who have not
   heard anything yet. Otherwise, Android would hold the SMS back and ask the user. The message that the user is
   safe waits in the same way, and is never sent once a new SOS is running.
6. **No internet?** Contacts get a new position by SMS when the user has moved more than 300 m,
   at most every 5 minutes.
7. **"I'm safe, stop the SOS"** ends it, and tells everyone who got the alert.

The SOS runs until the user stops it, and resumes if Android kills the app in the meantime.

---

## 🎯 Emergency Trigger Mechanisms

All of them end in the same call, so they all behave the same:

```java
SosService.trigger(context, SosTrigger.SHAKE); // or BUTTON, POWER_BUTTON, VOICE
```

### 1. SOS Button

**Location:** `ui/SosButton.java`, on `ui/HomeFragment.java`. A tap starts the countdown, holding it for
2 seconds sends the SOS right away.

### 2. Shake Detection

**Location:** `ShakeDetector.java`, registered by `sos/TriggerSensors.java`

- **Threshold:** 2.7 g
- **Required shakes:** 3 (default, configurable, can be turned off)
- **Between shakes:** at least 0.5 and at most 3 seconds
- **Sensor** (`sos/ShakeSensor.java`): the accelerometer that wakes the phone, if there is one and it can hold
  3 seconds of movements. The phone sleeps, and gets them all at once every 3 seconds. While the screen is on,
  they arrive immediately.
- **Other phones:** the usual accelerometer goes quiet when the phone sleeps, so a wake lock keeps it awake. That
  uses battery, and Google Play counts it against the app. There, shaking is off at the start. It stayed on for
  everyone who used the app before version 3.2.
- **If a phone promises too much:** when no movement arrives for 20 seconds, the app changes to the usual sensor.

### 3. Power Button

**Location:** `sos/PowerPressDetector.java`, registered by `sos/TriggerSensors.java`

- **Required presses:** 3 (default, configurable, can be turned off)
- **Between presses:** at most 1 second
- **Works when:** the screen is off or locked, also after a restart of the phone

---

### 4. Voice (beta)

**Location:** `voice/VoiceService.java` in the background, `ui/VoiceFragment.java` for its screen

Two calls for help within 8 seconds start the countdown, and then there are at least 5 seconds to cancel.
The phone listens by itself with [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx), for one language at
a time. No sound is recorded or sent. It is off by default. When somebody turns it on, the app loads a
voice file, once, from the release
[`voice-files-1`](https://github.com/razia200026/Nirvoy/releases/tag/voice-files-1): 23 MB for Bangla,
55 MB for English.

| | Bangla | English |
|---|---|---|
| **Calls** | "আমাকে বাঁচাও!", "আমাকে বাঁচান!", "বাঁচাও!", "বাঁচান!", "সাহায্য করুন!" | "Help me!", "Help!", "Save me!" |
| **Two calls start the countdown, quiet room** | 98% | 98% |
| **Two calls, in noise** (voices, a street, in a pocket) | 85% | 64% |
| **Four calls, quiet room / in noise** | 98% / 94% | 98% / 80% |
| **Two calls in one breath, quiet room** | "আমাকে বাঁচাও!" 100%, "বাঁচাও!" 50% | "Help me!" 95%, "Help!" 48% |
| **One single call starts it by mistake** | 1% | 1% |
| **Wrong alarms in 15 hours of normal talk** | 0 | 1 |

These numbers come from a computer: 5,200 sounds with calls by artificial voices, mixed with noise, and the
talk from recorded meetings and texts read aloud. Nobody has measured it on a phone yet. A real voice, in fear
and from inside a bag, is harder to understand.

The calls are in `app/src/main/assets/voice`. The lines with `@NO_CALL` are sentences in which people say
these words without calling for help, such as "to help you", "দেশ বাঁচাও" or "বাঁচানো". The engine recognises
them, but never reports them. The English word "help" is left out in Bangla: there it was rarely understood, and
"হেল্পার" or "হেল্পলাইন" set it off.

The engine works in steps of 0.64 (Bangla) or 1.28 seconds (English). Whether it understands a call depends on
where in its steps the call is. So after a call, it takes a second look at the last seconds and at the next
ones, with shifted steps (`SherpaEar`). It can also report the same call several times, so every loud moment
counts only once (`CallFinder`).

---

## 📦 Installation & Setup

### Prerequisites

- ✅ **Android Studio** Meerkat (2024.3.1) or later
- ✅ **JDK** 17 or higher
- ✅ **Android SDK** Platform 36
- ✅ **Firebase Account** ([console.firebase.google.com](https://console.firebase.google.com))

### Step 1: Clone Repository

```bash
git clone https://github.com/razia200026/Nirvoy.git
cd Nirvoy
```

### Step 2: Firebase Configuration

The repository is connected to the Firebase project `nirvoy-app`. Google login only works in builds whose
signing key is known there: add the SHA-1 of yours under **Project settings**, then download
`google-services.json` again.

To use a project of your own:

1. **Create Firebase Project**
   - Go to [Firebase Console](https://console.firebase.google.com) and create a project

2. **Enable Firebase Services**
   - **Authentication** → Enable Email/Password, Google, and Anonymous (for people without an account)
   - **Realtime Database** → Create database in **locked mode** (test mode lets anyone read all user data)

3. **Add Android App**
   - Package name `com.nirvoy.app`, with the SHA-1 of your signing key
   - Download `google-services.json` and place it in the `app/` directory

4. **Add Web App** for the web pages, and put your project in these places
   - [`public/live_tracker.html`](public/live_tracker.html) and [`public/delete-account.js`](public/delete-account.js):
     the configuration in `firebase.initializeApp`
   - `LiveLocationSession.java` and `Share.java`: the addresses of the pages
   - `.firebaserc`: the project ID

5. **Deploy the Database Rules and the Web Pages**

   The rules are in [`database.rules.json`](database.rules.json). Never leave the database open:
   ```bash
   firebase deploy --only database,hosting
   ```

### Step 3: Build Project

#### Using Android Studio:
1. Open Android Studio
2. **File** → **Open** → Select the `Nirvoy` folder
3. Wait for Gradle sync
4. **Build** → **Make Project**

#### Using Command Line:
```bash
# Windows
gradlew.bat assembleDebug

# Linux/Mac
sh gradlew assembleDebug

# Tests
sh gradlew testDebugUnitTest
```

Release builds (`assembleRelease`, or `bundleRelease` for Google Play) are only signed on a computer that has the key, in a folder
`Nirvoy-signing-key` next to the project. Android does not install unsigned builds. The signed APK carries the
signatures v1, v2 and v3, because some phones, such as vivo, refuse an APK without v1.

### Step 4: Install APK

```bash
# Connect Android device via USB with USB debugging enabled
adb install app/build/outputs/apk/debug/app-debug.apk
```

### Step 5: Configure Application

1. **Get started**, or log in
2. **Follow the four steps**: name, emergency contacts, permissions, test alert
3. **Home** shows "SOS is ready" when nothing is missing
4. **Settings** has the other choices: message and countdown, calls, shake and power button, PIN, language,
   appearance

---

## 📂 Project Structure

```
Nirvoy/
├── app/src/main/
│   ├── java/com/example/safetyapp/
│   │   ├── MainActivity.java                # The four tabs, and the first screen that opens
│   │   ├── OnboardingActivity.java          # The four steps of the guided start
│   │   ├── ScreenActivity.java              # Shows one of the screens listed in ui/Screen.java
│   │   ├── BaseActivity.java                # Base class of screens for signed-in users
│   │   ├── LanguageActivity.java            # Keeps a screen in one language as a whole
│   │   ├── NirvoyApp.java                   # App start-up
│   │   ├── LocationTrackingService.java     # Location sharing started by hand
│   │   ├── VideoRecordingService.java       # Video in the background
│   │   ├── ShakeDetector.java               # Tells shaking from other movements
│   │   ├── BootReceiver.java                # Turns the protection on after a restart
│   │   ├── account/                         # Welcome, login, signup, guests, deletion
│   │   ├── ui/                              # The content of the screens
│   │   │   ├── HomeFragment.java            # Status, SOS button, quick actions
│   │   │   ├── ContactsFragment.java        # Emergency contacts
│   │   │   ├── ProfileFragment.java         # Own and medical details
│   │   │   ├── SettingsFragment.java        # Settings
│   │   │   ├── SetupFragment.java           # Permission checklist
│   │   │   ├── PhoneGuideFragment.java      # Settings that keep the app running
│   │   │   ├── NumbersFragment.java         # Emergency numbers
│   │   │   └── ...
│   │   ├── sos/                             # Everything an SOS needs
│   │   │   ├── SosService.java              # Triggers and running SOS (foreground service)
│   │   │   ├── SosEngine.java, CallChain.java # The SOS itself, without Android classes
│   │   │   ├── SosActivity.java             # Countdown and status screen
│   │   │   ├── SosMessage.java              # The texts of the SMS
│   │   │   ├── SosStore.java, SosSync.java  # Data on the phone, copied from Firebase
│   │   │   ├── TriggerSensors.java, ShakeSensor.java # Shakes and the power button
│   │   │   ├── SmsGateway.java, PhoneCalls.java # SMS with their results, and calls
│   │   │   ├── LiveLocationSession.java     # Live page on the web
│   │   │   ├── Readiness.java               # Would an SOS work right now?
│   │   │   ├── Watchdog.java                # Notices when the phone has stopped the protection
│   │   │   └── ...
│   │   ├── voice/                           # Voice SOS
│   │   │   ├── VoiceSos.java                # On or off, and in which language
│   │   │   ├── VoiceService.java            # Listens in the background, in a process of its own
│   │   │   ├── CallListener.java            # From the microphone to a call for help
│   │   │   ├── SoundGate.java, CallRule.java # When to listen, and when to start an SOS
│   │   │   ├── SherpaEar.java               # The engine that understands the calls
│   │   │   ├── CallFinder.java              # Counts every call only once
│   │   │   ├── VoiceFiles.java              # Loads the file for a language, once
│   │   │   └── ...
│   │   └── helper/                          # Languages, countries, phone numbers, times, phone makers
│   ├── assets/
│   │   ├── voice/                           # The calls to listen for
│   │   └── licenses/                        # Licences of the works in the app
│   └── res/
│       ├── values/, values-bn/              # English and Bangla texts, colors, styles
│       ├── values-night/                    # Colors of the dark mode
│       ├── raw/emergency_numbers.txt        # Emergency numbers of 238 countries and territories
│       └── ...
├── app/src/test/                            # Tests that run on the computer
├── public/                                  # Web pages on Firebase Hosting
│   ├── live_tracker.html                    # Live page for the contacts
│   ├── privacy.html                         # Privacy policy
│   ├── delete-account.html                  # Deletes an account without the app
│   └── index.html, 404.html
├── design/play-store/                       # Texts, pictures and form answers for Google Play
├── database.rules.json                      # Who may read and write what
└── firebase.json                            # Addresses of the web pages
```

To add a language: translate `res/values/strings.xml` into a new `values-xx` folder, then add its code to
`xml/locales_config.xml`, to `helper/AppLanguage.java`, to `ui/SettingsFragment.java` and to `localeFilters` in
`app/build.gradle.kts`.

---

## 🔒 Permissions Required

The app opens without demanding anything. In the guided start, the third step lists what an SOS
needs, with a reason and a button for each. It stays available under Settings → Permissions.

| Permission | Purpose | For an SOS |
|------------|---------|------------|
| `SEND_SMS` | Alerts the emergency contacts | ✅ Needed |
| `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | Tells them where the user is | ✅ Needed |
| `POST_NOTIFICATIONS` (API 33+) | Shows the countdown with a Cancel button | ✅ Needed |
| `CALL_PHONE`, `READ_PHONE_STATE` | Calls the contacts, and notices when a call has ended | 👍 Recommended |
| `ACCESS_BACKGROUND_LOCATION` | Location when an SOS starts with the app closed | 👍 Recommended |
| `SYSTEM_ALERT_WINDOW` | Opens the SOS screen over other apps | 👍 Recommended |
| `USE_FULL_SCREEN_INTENT` (API 34+) | Opens the SOS screen over the lock screen | 👍 Recommended |
| Battery optimization exemption | Keeps protection running in the background | 👍 Recommended |
| `CAMERA`, `RECORD_AUDIO` | Video evidence, and Voice SOS (beta) | ⚠️ Optional |

Picking an emergency contact needs no permission: the user hands over a single number.

### Foreground Service Types (Android 14+)

```xml
<service android:name=".LocationTrackingService"
         android:foregroundServiceType="location" />

<service android:name=".voice.VoiceService"
         android:process=":voice"
         android:foregroundServiceType="microphone" />

<service android:name=".sos.SosService"
         android:foregroundServiceType="specialUse|location" />

<service android:name=".VideoRecordingService"
         android:foregroundServiceType="camera|microphone" />
```

---

## ⚙️ How It Works

See [Emergency Flow](#emergency-flow) for what happens during an SOS.

### Location Tracking Details

Every position is used, together with its accuracy. Indoors that can be hundreds of metres, which is
still far better than nothing. The live page shows the accuracy as a circle.

See [Database Design](#-database-design) for how it is stored.

---

## 🗄️ Database Design

### Firebase Realtime Database Structure

```
firebase-root/
│
├── Users/
│   └── {userId}/
│       ├── name: "Jane Doe"
│       ├── email: "jane@example.com"
│       ├── mobile: "+8801711111111"
│       ├── address: "Dhaka"
│       ├── photoBase64: "/9j/4AAQ..."
│       ├── medical/
│       │   ├── bloodGroup: "O+"
│       │   └── allergies, conditions, medicines
│       ├── emergencyContacts/
│       │   └── {contactId}/              # c00 to c99, in the order in which they are alerted
│       │       ├── name: "John Doe"
│       │       └── phone: "+8801811111111"
│       ├── emergency_message_template: "I need help!"
│       └── countdown_timer_seconds: 10
│
├── LivePages/
│   └── {userId}/
│       └── p0 to p9: "{shareId}"         # Each user has ten places for live pages
│
└── LiveLocations/
    └── {shareId}/                    # 128 random bits, so a link cannot be guessed
        ├── userId: "user123"
        ├── place: "p0"               # Where the user's LivePages point to this session
        ├── name, phone               # Shown on the live page
        ├── isSos: true               # false when shared by hand
        ├── country: "BD"             # Where the user is, and its emergency number
        ├── emergencyNumber: "999"
        ├── startTime: 1698765432000  # Links stop working 24 hours after this
        ├── isActive: true
        ├── isSafe: true              # Only if the user said so at the end of an SOS
        ├── endTime: 1698769032000
        └── currentLocation/
            ├── latitude: 23.8103
            ├── longitude: 90.4125
            ├── accuracy: 15.2        # In metres
            ├── address: "Road 9 East, Dhaka"
            ├── battery: 45
            ├── timestamp: 1698765434000
            └── publishedAt: 1698765435000  # Time of the server
```

All other settings (shake, power button, PIN, language, appearance) stay on the phone.

---

## 🔐 Security & Privacy

### Security Measures

- ✅ **Firebase Authentication** with secure token management
- ✅ **HTTPS/TLS** for all network communications
- ✅ **Location privacy** - only collected during an SOS, or while the user shares it
- ✅ **Medical details** - never part of an SOS, and not visible to other users
- ✅ **PIN** - stored as a salted hash, on the phone only
- ✅ **Live links expire** after 24 hours, and only show the latest position
- ✅ **No advertising, no tracking**, see the [privacy policy](public/privacy.html)
- ✅ **Everything can be deleted**, in the app and on the web

### Firebase Security Rules

See [`database.rules.json`](database.rules.json):

- Users can only read and write their own data.
- Nobody can list live sessions. A session can be watched by anyone with its link, for 24 hours.
- Only the person sharing can create, change or delete a session.
- Everything has a limit, so that nobody can fill the database: ten live pages and 100 contacts for each user, a
  length for every text, and no unknown fields. The rules cannot count, so contacts have fixed IDs, and a new live
  page takes one of ten places and deletes the page that was there, all in one step.
- **Versions before 3.2** do not know these IDs and places. They work as before until 31 January 2027. After that,
  they can no longer add contacts or open live pages. Their SOS by SMS goes on working.

Deploy the rules before you release an app or a web page that needs them:
`firebase deploy --only database --dry-run` checks them, and the same without `--dry-run` turns them on.

---

## 📢 Publishing

[`design/play-store/PLAY_STORE.md`](design/play-store/PLAY_STORE.md) has the texts, pictures and form answers for
Google Play, and what to do before and after the first upload.

---

## 📊 Testing & Performance

More than 200 tests run on the computer, without a phone: the SOS engine, the texts of the SMS, the
emergency numbers, and every screen, also with a check for screen readers.

| Metric | Value |
|--------|-------|
| **Download from Google Play** | about 14 MB, of which 10 MB are for Voice SOS |
| **APK Size** (release, all phones) | 24 MB |

The team measured these with version 1, and nobody has repeated them since: 0.8 to 2.1 seconds until an
SOS is sent, a location within 8 to 15 meters in cities, about 18% battery per day with all services on,
and 1.2 seconds for a cold start.

---

## 🚀 Future Enhancements

### Planned Features

- 🤫 **Quiet SOS** - no sound, no light, and a dark screen
- 🎭 **Second PIN** that only pretends to stop an SOS
- 🏠 **Timer for the way home** - alerts the contacts if the user does not arrive
- 📲 **Fake call** as an excuse to leave
- 🗺️ **Safe zones** - tells the contacts about arriving and leaving
- 📱 **Home Screen Widget** and ⌚ **Watch app** - quick SOS access
- 🏥 **Medical card** on the lock screen
- 🌐 **More languages**

---

## 🔧 Troubleshooting

### Common Issues

#### SMS Not Sending
- ✅ Home must say "SOS is ready", otherwise it names what is missing
- ✅ Send a test under Contacts
- ✅ The SIM card needs credit and reception

#### Location Not Updating
- ✅ Grant background location permission ("Allow all the time")
- ✅ Enable GPS on device
- ✅ Check Firebase database rules
- ✅ Verify network connectivity

#### Shake Detection Not Working
- ✅ Check if service is running (notification visible)
- ✅ Check in Settings that "Shake to send an SOS" is not Off. On some phones it is off at the start
- ✅ With the screen off, wait a few seconds: some phones notice a shake up to 3 seconds later
- ✅ Shake device more vigorously

#### App Killed in Background
- ✅ Settings → Permissions → Unrestricted battery
- ✅ Settings → What your phone needs, which explains the settings of phones from many makers

---

## 👨‍💻 Contributing

We welcome contributions! Please:

1. Fork the repository
2. Create feature branch (`git checkout -b feature/AmazingFeature`)
3. Commit changes (`git commit -m 'Add AmazingFeature'`)
4. Push to branch (`git push origin feature/AmazingFeature`)
5. Open Pull Request

---

## 📧 Contact & Support

- **Email:** shraboni.diit@gmail.com
- **Project Type:** Educational/Research
- **Version:** 3.2.0
- **Last Updated:** December 2026

---

## 📜 License

This project is developed for **educational and research purposes**.

### Usage Restrictions
- ❌ Not for commercial use without permission
- ✅ Attribution required for academic use
- ✅ Source code modifications must be documented

### Disclaimer

```
THIS SOFTWARE IS PROVIDED "AS IS" WITHOUT WARRANTY OF ANY KIND.
This is a student project and should not be relied upon as a
primary safety solution. Always contact official emergency
services (911, 112, etc.) when in immediate danger.
```

---

## 🙏 Acknowledgments

- **Google Firebase** - Backend infrastructure
- **Material Design** - UI components
- **Open-source community** - Libraries and tools

---

## 📚 References

1. Android Developers - Foreground Services
2. Firebase Documentation - Realtime Database
3. Google Play Services - Location API

---

<div align="center">

## Stay Safe with Nirvoy! 🛡️

**"নির্ভয়ে থাকুন, নিরাপদে থাকুন"**
*("Stay Fearless, Stay Safe")*

---

**Version 3.2.0** | **Last Updated: December 2026**

Made with ❤️ for a safer world

[⬆ Back to Top](#nirvoy-নরভয---personal-safety-application)

</div>
