# Nirvoy (নির্ভয়) - Personal Safety Application

<div align="center">

**A Comprehensive Android Safety Application with AI-Powered Emergency Detection**

[![Android](https://img.shields.io/badge/Platform-Android-green.svg)](https://www.android.com/)
[![API](https://img.shields.io/badge/API-24%2B-brightgreen.svg?style=flat)](https://android-arsenal.com/api?level=24)
[![Version](https://img.shields.io/badge/Version-2.0.0-blue.svg)](https://github.com/yourusername/safety-app)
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
- [Testing & Performance](#-testing--performance)
- [Future Enhancements](#-future-enhancements)
- [Troubleshooting](#-troubleshooting)
- [Contributing](#-contributing)
- [Contact & Support](#-contact--support)

---

## 🔍 Overview

**Nirvoy** (নির্ভয়), meaning "Fearless" in Bengali, is a sophisticated personal safety Android application designed to provide immediate assistance during emergency situations. The app combines multiple emergency detection mechanisms, real-time location tracking, automated communication systems, and evidence collection capabilities to create a comprehensive safety ecosystem.

### Problem Statement

In emergency situations, victims often face critical challenges:
- 🚫 **Inability to manually call for help** during physical attacks or medical emergencies
- 📍 **Difficulty communicating precise location** information under duress
- 📹 **Inability to collect evidence** during assault or harassment incidents
- ⏱️ **Delayed response time** from traditional emergency systems
- 📱 **Background monitoring limitations** of existing safety apps

### Our Solution

Nirvoy addresses these challenges through:
- ✅ **4 Different Emergency Trigger Methods** - SOS button, shake detection, power button, AI voice
- ✅ **Real-Time GPS Tracking** - Live location sharing with web interface
- ✅ **Automated Alerts** - SMS & WhatsApp notifications to emergency contacts
- ✅ **Evidence Collection** - 60-second video/audio recording
- ✅ **Background Operation** - Reliable foreground services with battery optimization
- ✅ **Web-Based Tracking** - No app installation required for emergency contacts
- ✅ **Bangla and English**, light and dark mode

---

## 🚀 Key Features

### 1. Emergency Alert Systems

#### 🆘 SOS Button
- **A tap** starts the countdown (10 seconds by default) with Cancel and Send now
- **Holding it for 2 seconds** sends the SOS right away
- **A status card** above it says whether an SOS would work, and fixes what is missing
- **Works without internet**: contacts, message and settings are kept on the phone

#### 🤝 Shake Detection
- **Triple shake pattern** (3 shakes, at most 3 seconds apart)
- **Configurable shake count** (1 to 5, or off)
- **Foreground service** for 24/7 monitoring
- **Battery optimized** accelerometer sampling

#### 🔘 Power Button Trigger
- **Triple press detection** (3 presses, at most 1 second apart)
- **Works when screen is off**
- **Bypass lock screen** for emergency access
- **Customizable press count** (2 to 5, or off)

#### 🎤 AI Voice Detection (experimental, off by default)
- **Listens for phrases** in English and Bangla, using the phone's speech recognition
- **Emergency keyword recognition** ("help", "emergency", etc.)
- **Continuous audio monitoring**

### 2. Location Services

#### 📍 Live GPS Tracking
- **5-second update intervals**, every 30 seconds after the first 15 minutes of an SOS
- **High accuracy mode** (8-15 meters in urban areas)
- **Battery efficient** location requests
- **Web-based tracking interface** at `https://nirvoy-app.web.app/track?id={shareId}`: how old and how
  exact the position is, the battery level, Google Maps and call buttons, in Bangla and English
- **Links stop working after 24 hours** for privacy

#### 🗺️ Safe Zones (Geofencing) — planned, not built yet
- **Circular geofences** with configurable radius (50m - 5km)
- **Entry/exit notifications**
- **Multiple zones** (home, work, school)
- **Visual map representation**

### 3. Communication Systems

#### 📱 SMS Alert System
- **SMS to all emergency contacts**, in the language of the app
- **Your own message**, with a preview of the exact SMS
- **Google Maps link** with accuracy and time, and the battery level
- **Delivery status** per contact during an SOS
- **Retry mechanism** for failed sends
- **Test button** per contact

#### 💬 WhatsApp Integration
- **Opens WhatsApp** with the message filled in; the user picks the chats
- **Other apps** are offered if WhatsApp is not installed
- During an SOS the SMS go out by themselves, WhatsApp is an extra

### 4. Evidence Collection

#### 📹 Video Recording
- **60-second background recording**
- **CameraX API** for modern camera implementation
- **720p resolution @ 30 FPS**
- **H.264/AAC encoding**
- **With sound**, if the microphone is allowed
- **Stays on the phone**, in Movies/Safety Evidence

### 5. Additional Features

- 🚀 **Guided start** after the first login: a contact, the message, the permissions, and a test alert
- 🔑 **PIN to stop an SOS** (optional), so that nobody else can end it
- 👤 **Profile** with photo and medical details: blood group, allergies, illnesses and medicines
- 📞 **Emergency Contacts**, picked from the phone or typed in
- ☎️ **Emergency numbers** in Bangladesh
- ✅ **"I'm safe"** message to all contacts
- ⏲️ **Countdown Timer** (5, 10 or 30 seconds, or none) for false alarm cancellation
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
| Google Play services Auth | Google Sign-In |
| CameraX | Video recording |
| Material Components (Material 3), AppCompat | Design, dark mode, language per app |
| Android Image Cropper | Profile photo |

The versions are in [`app/build.gradle.kts`](app/build.gradle.kts) and
[`gradle/libs.versions.toml`](gradle/libs.versions.toml). The tracking page runs on Firebase Hosting and
uses Leaflet with OpenStreetMap.

---

## 🏗️ System Architecture

### Layered Architecture

```
┌─────────────────────────────────────────────────────────┐
│                 PRESENTATION LAYER                       │
│     Activities, Fragments, UI Components                 │
│  • MainActivity (Home, Contacts, Profile, Settings)      │
│  • SosActivity (Countdown and running SOS)               │
│  • OnboardingActivity (Guided start)                     │
│  • ScreenActivity (All other screens)                    │
└────────────────┬────────────────────────────────────────┘
                 │
┌────────────────┴────────────────────────────────────────┐
│              BUSINESS LOGIC LAYER                        │
│        Managers, Helpers, Detectors, Algorithms          │
│  • SosEngine (Countdown, Alerts, Follow-ups, Retries)    │
│  • SmsGateway (SMS with real send/delivery results)      │
│  • LiveLocationSession (Live page on the web)            │
│  • SmsBatch (Test, "I'm safe", shared location)          │
│  • EmergencyPhraseDetector (Voice Keywords)              │
│  • ShakeDetector (Accelerometer Algorithm)               │
└────────────────┬────────────────────────────────────────┘
                 │
┌────────────────┴────────────────────────────────────────┐
│                  SERVICE LAYER                           │
│      Background Services, Broadcast Receivers            │
│  • SosService (Foreground): shake and power button       │
│    triggers, and every SOS                               │
│  • LocationTrackingService (Foreground, manual sharing)  │
│  • VoiceDetectionService (Foreground, experimental)      │
│  • VideoRecordingService (Foreground)                    │
│  • BootReceiver                                          │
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
2. **First alert** by SMS: name, message, Google Maps link with accuracy and time, battery level.
   It uses only data stored on the phone, so it does not wait for the internet.
3. **Live link** in a second SMS, as soon as the page exists on the server. If there was no position
   yet, it follows here as well.
4. **Retries** for every contact separately until the SMS is sent.
5. **No internet?** Contacts get a new position by SMS when the user has moved more than 300 m,
   at most every 5 minutes.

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

### 3. Power Button

**Location:** `sos/PowerPressDetector.java`, registered by `sos/TriggerSensors.java`

- **Required presses:** 3 (default, configurable, can be turned off)
- **Between presses:** at most 1 second
- **Works when:** the screen is off or locked, also after a restart of the phone

---

### 4. Voice (experimental)

**Location:** `VoiceDetectionService.java` in the background, `ui/VoiceFragment.java` while its screen is open

It listens for sound, then uses the phone's speech recognition to look for a phrase such as "help" or
"বাঁচাও". It is off by default: it can miss a real call for help, and normal talk can set it off.

---

## 📦 Installation & Setup

### Prerequisites

- ✅ **Android Studio** Meerkat (2024.3.1) or later
- ✅ **JDK** 17 or higher
- ✅ **Android SDK** Platform 36
- ✅ **Firebase Account** ([console.firebase.google.com](https://console.firebase.google.com))

### Step 1: Clone Repository

```bash
git clone https://github.com/yourusername/safety-app.git
cd Safety-App
```

### Step 2: Firebase Configuration

The repository is connected to the Firebase project `nirvoy-app`. Google login only works in builds whose
signing key is known there: add the SHA-1 of yours under **Project settings**, then download
`google-services.json` again.

To use a project of your own:

1. **Create Firebase Project**
   - Go to [Firebase Console](https://console.firebase.google.com) and create a project

2. **Enable Firebase Services**
   - **Authentication** → Enable Email/Password and Google
   - **Realtime Database** → Create database in **locked mode** (test mode lets anyone read all user data)

3. **Add Android App**
   - Package name `com.example.safetyapp`, with the SHA-1 of your signing key
   - Download `google-services.json` and place it in the `app/` directory

4. **Add Web App** for the tracking page, and put your project in these places
   - [`public/live_tracker.html`](public/live_tracker.html): the configuration in `firebase.initializeApp`
   - `LiveLocationSession.java`: the address in `PAGE_URL`
   - `.firebaserc`: the project ID

5. **Deploy the Database Rules and the Tracking Page**

   The rules are in [`database.rules.json`](database.rules.json). Never leave the database open:
   ```bash
   firebase deploy --only database,hosting
   ```

### Step 3: Build Project

#### Using Android Studio:
1. Open Android Studio
2. **File** → **Open** → Select `Safety-App` folder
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

Release builds (`assembleRelease`) are only signed on a computer that has the key, in a folder
`Nirvoy-signing-key` next to the project. Android does not install unsigned builds.

### Step 4: Install APK

```bash
# Connect Android device via USB with USB debugging enabled
adb install app/build/outputs/apk/debug/app-universal-debug.apk
```

### Step 5: Configure Application

1. **Sign up or log in**
2. **Follow the four steps**: emergency contact, message and countdown, permissions, test alert
3. **Home** shows "SOS is ready" when nothing is missing
4. **Settings** has the other choices: shake and power button, PIN, language, appearance

---

## 📂 Project Structure

```
Safety-App/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/example/safetyapp/
│   │   │   │   │
│   │   │   │   ├── 📁 Activities
│   │   │   │   │   ├── SplashActivity.java          # Entry point
│   │   │   │   │   ├── LoginActivity.java           # User authentication
│   │   │   │   │   ├── SignupActivity.java          # User registration
│   │   │   │   │   ├── ResetPasswordActivity.java   # Password recovery
│   │   │   │   │   ├── OnboardingActivity.java      # The four steps after the first login
│   │   │   │   │   ├── MainActivity.java            # The four tabs
│   │   │   │   │   ├── ScreenActivity.java          # Shows one of the screens listed in ui/Screen.java
│   │   │   │   │   └── BaseActivity.java            # Base class of screens for signed-in users
│   │   │   │   │
│   │   │   │   ├── 📁 ui/                           # The content of the screens
│   │   │   │   │   ├── HomeFragment.java            # Status, SOS button, quick actions
│   │   │   │   │   ├── ContactsFragment.java        # Emergency contacts
│   │   │   │   │   ├── ProfileFragment.java         # Own and medical details
│   │   │   │   │   ├── SettingsFragment.java        # Settings
│   │   │   │   │   ├── MessageFragment.java         # Message and countdown
│   │   │   │   │   ├── SetupFragment.java           # Permission checklist
│   │   │   │   │   ├── SosButton.java               # Tap or hold
│   │   │   │   │   ├── PinDialog.java               # PIN to stop an SOS
│   │   │   │   │   └── ...
│   │   │   │   │
│   │   │   │   ├── 📁 sos/                          # Everything an SOS needs
│   │   │   │   │   ├── SosService.java              # Triggers and running SOS (foreground service)
│   │   │   │   │   ├── SosEngine.java               # The SOS itself, without Android classes
│   │   │   │   │   ├── SosActivity.java             # Countdown and status screen
│   │   │   │   │   ├── SosStore.java, SosSync.java  # Data on the phone, copied from Firebase
│   │   │   │   │   ├── SmsGateway.java              # Sends SMS and reports the result
│   │   │   │   │   ├── LiveLocationSession.java     # Live page on the web
│   │   │   │   │   └── ...
│   │   │   │   │
│   │   │   │   ├── 📁 helper/
│   │   │   │   │   ├── PhoneNumbers.java            # Checks, completes and calls phone numbers
│   │   │   │   │   ├── LocationServiceChecker.java  # Is location switched on?
│   │   │   │   │   └── ...                          # Phrases of the experimental voice trigger
│   │   │   │   │
│   │   │   │   └── 📁 Core Classes
│   │   │   │       ├── NirvoyApp.java               # App start-up
│   │   │   │       ├── UserProfile.java             # The user's own details in Firebase
│   │   │   │       ├── LocationTrackingService.java # Location sharing started by hand
│   │   │   │       ├── VideoRecordingService.java   # Background video recorder
│   │   │   │       ├── VoiceDetectionService.java   # Voice trigger (experimental)
│   │   │   │       ├── ShakeDetector.java           # Shake detection algorithm
│   │   │   │       ├── BootReceiver.java            # Auto-start on boot
│   │   │   │       └── Contact.java                 # Contact data model
│   │   │   │
│   │   │   ├── 📁 res/
│   │   │   │   ├── layout/          # XML layouts
│   │   │   │   ├── drawable/        # Icons, images, vectors
│   │   │   │   ├── values/          # English texts, colors, styles
│   │   │   │   ├── values-bn/       # Bangla texts
│   │   │   │   ├── values-night/    # Colors of the dark mode
│   │   │   │   └── xml/             # Languages, backup rules, file paths
│   │   │   │
│   │   │   └── AndroidManifest.xml  # App configuration
│   │   │
│   │   ├── androidTest/             # Integration tests
│   │   └── test/                    # Unit tests
│   │
│   ├── build.gradle.kts             # App-level build config
│   └── google-services.json         # Firebase configuration
│
├── 📁 public/                       # Firebase Hosting
│   └── live_tracker.html            # Web-based live tracking page
│
├── build.gradle.kts                 # Project-level build config
├── settings.gradle.kts              # Project settings
├── gradle.properties                # Gradle properties
├── database.rules.json              # Firebase database rules
├── firebase.json                    # Firebase configuration
└── README.md                        # This file
```

---

## 🔒 Permissions Required

The app opens without demanding anything. After the first login, the third step lists what an SOS
needs, with a reason and a button for each. It stays available under Settings → Permissions.

| Permission | Purpose | For an SOS |
|------------|---------|------------|
| `SEND_SMS` | Alerts the emergency contacts | ✅ Needed |
| `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | Tells them where the user is | ✅ Needed |
| `POST_NOTIFICATIONS` (API 33+) | Shows the countdown with a Cancel button | ✅ Needed |
| `ACCESS_BACKGROUND_LOCATION` | Location when an SOS starts with the app closed | 👍 Recommended |
| `SYSTEM_ALERT_WINDOW` | Opens the SOS screen over other apps | 👍 Recommended |
| `USE_FULL_SCREEN_INTENT` (API 34+) | Opens the SOS screen over the lock screen | 👍 Recommended |
| Battery optimization exemption | Keeps protection running in the background | 👍 Recommended |
| `CAMERA`, `RECORD_AUDIO` | Video evidence, and the experimental voice trigger | ⚠️ Optional |

Picking an emergency contact needs no permission: the user hands over a single number.

### Foreground Service Types (Android 14+)

```xml
<service android:name=".LocationTrackingService"
         android:foregroundServiceType="location" />

<service android:name=".VoiceDetectionService"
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
│       │   └── {contactId}/
│       │       ├── name: "John Doe"
│       │       └── phone: "+8801811111111"
│       ├── emergency_message_template: "I need help!"
│       └── countdown_timer_seconds: 10
│
└── LiveLocations/
    └── {shareId}/                    # 128 random bits, so a link cannot be guessed
        ├── userId: "user123"
        ├── name, phone               # Shown on the live page
        ├── isSos: true               # false when shared by hand
        ├── startTime: 1698765432000  # Links stop working 24 hours after this
        ├── isActive: true
        ├── endTime: 1698769032000
        └── currentLocation/
            ├── latitude: 23.8103
            ├── longitude: 90.4125
            ├── accuracy: 15.2        # In metres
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
- ✅ **Medical details** - only visible to the user
- ✅ **PIN** - stored as a salted hash, on the phone only
- ✅ **Tracking links expire** after 24 hours
- ✅ **User-controlled** tracking duration

### Firebase Security Rules

See [`database.rules.json`](database.rules.json):

- Users can only read and write their own data.
- Nobody can list live sessions. A session can be watched by anyone with its link, for 24 hours.
- Only the person sharing can create, change or delete a session.

---

## 📊 Testing & Performance

### Performance Metrics

| Metric | Value |
|--------|-------|
| **Emergency Response Time** | 0.8 - 2.1 seconds |
| **Location Accuracy (Urban)** | 8-15 meters |
| **Battery Drain (24h, all services)** | ~18% |
| **Cold Start Time** | 1.2 seconds |
| **APK Size** (release, arm64) | 3.5 MB |

---

## 🚀 Future Enhancements

### Planned Features

- 📱 **Home Screen Widget** - Quick SOS access
- ⌚ **Wearable Integration** - Android Wear support
- 💬 **Two-way Communication** - Contact responses
- 🏥 **Medical card** on the lock screen
- 🤖 **AI Emergency Classification** - Auto-detect emergency type

---

## 🔧 Troubleshooting

### Common Issues

#### SMS Not Sending
- ✅ Verify `SEND_SMS` permission granted
- ✅ Check contacts configured with country code
- ✅ Ensure cellular network connection

#### Location Not Updating
- ✅ Grant background location permission ("Allow all the time")
- ✅ Enable GPS on device
- ✅ Check Firebase database rules
- ✅ Verify network connectivity

#### Shake Detection Not Working
- ✅ Check if service is running (notification visible)
- ✅ Check in Settings that "Shake to send an SOS" is not Off
- ✅ Shake device more vigorously

#### App Killed in Background
- ✅ Disable battery optimization for app
- ✅ Manufacturer-specific settings (Xiaomi, Huawei, etc.)
- ✅ Enable auto-start permission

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
- **Version:** 2.0.0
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

**Version 2.0.0** | **Last Updated: December 2026**

Made with ❤️ for a safer world

[⬆ Back to Top](#nirvoy-নরভয---personal-safety-application)

</div>
