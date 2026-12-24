# Nirvoy (নির্ভয়) - Personal Safety Application

<div align="center">

**A Comprehensive Android Safety Application with AI-Powered Emergency Detection**

[![Android](https://img.shields.io/badge/Platform-Android-green.svg)](https://www.android.com/)
[![API](https://img.shields.io/badge/API-24%2B-brightgreen.svg?style=flat)](https://android-arsenal.com/api?level=24)
[![Version](https://img.shields.io/badge/Version-1.0.0-blue.svg)](https://github.com/yourusername/safety-app)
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

---

## 🚀 Key Features

### 1. Emergency Alert Systems

#### 🆘 SOS Button
- **One-tap activation** from main screen
- **Visual feedback** with button animation
- **Countdown screen** (10 seconds by default) with Cancel and Send now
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
- **TensorFlow Lite ML models** for scream/distress detection
- **Emergency keyword recognition** ("help", "emergency", etc.)
- **Voice Activity Detection (VAD)** to reduce false positives
- **Continuous audio monitoring**

### 2. Location Services

#### 📍 Live GPS Tracking
- **5-second update intervals**, every 30 seconds after the first 15 minutes of an SOS
- **High accuracy mode** (8-15 meters in urban areas)
- **Battery efficient** location requests
- **Web-based tracking interface** at `https://safetyapp-2042f.web.app/track?id={shareId}`
- **Links stop working after 24 hours** for privacy

#### 🗺️ Safe Zones (Geofencing)
- **Circular geofences** with configurable radius (50m - 5km)
- **Entry/exit notifications**
- **Multiple zones** (home, work, school)
- **Visual map representation**

### 3. Communication Systems

#### 📱 SMS Alert System
- **Bulk SMS** to multiple emergency contacts
- **Custom message templates** stored in Firebase
- **Automatic location URL inclusion**
- **Delivery status tracking**
- **Retry mechanism** for failed sends

#### 💬 WhatsApp Integration
- **Direct WhatsApp messaging** via API
- **Pre-filled emergency message**
- **Fallback to SMS** if unavailable

### 4. Evidence Collection

#### 📹 Video Recording
- **60-second background recording**
- **CameraX API** for modern camera implementation
- **720p resolution @ 30 FPS**
- **H.264/AAC encoding**
- **Stays on the phone**, in Movies/Safety Evidence

#### 🎙️ Audio Recording
- **High-quality recording** (16kHz, 16-bit PCM)
- **Continuous recording** during emergency
- **Automatic noise reduction**
- **Compressed AAC format**

### 5. Additional Features

- 👤 **User Profile Management** with photo upload
- 📞 **Emergency Contacts** management
- 🏥 **ICE (In Case of Emergency)** information display
- ⏲️ **Countdown Timer** (5, 10 or 30 seconds) for false alarm cancellation
- 🔧 **Configurable Settings** for all detection methods
- 🎯 **Personalized Voice Training** for improved accuracy

---

## 🛠️ Technology Stack

### **Core Technologies**
| Component | Technology | Version |
|-----------|-----------|---------|
| **Language** | Java | JDK 11+ |
| **Platform** | Android | API 24-35 |
| **Min SDK** | Android 7.0 (Nougat) | API 24 |
| **Target SDK** | Android 14 | API 34 |
| **Compile SDK** | Android 15 | API 35 |
| **Build System** | Gradle (Kotlin DSL) | 7.0+ |

### **Backend & Cloud Services**
```kotlin
// Firebase Platform
implementation(platform("com.google.firebase:firebase-bom:32.7.0"))
implementation("com.google.firebase:firebase-auth")              // Authentication
implementation("com.google.firebase:firebase-database:21.0.0")   // Realtime Database
implementation("com.google.firebase:firebase-firestore")         // Firestore
implementation("com.google.firebase:firebase-storage:21.0.1")    // File Storage
// Firebase Hosting for live tracking web interface
```

### **Google Play Services**
```kotlin
implementation("com.google.android.gms:play-services-location:21.3.0")  // GPS Tracking
implementation("com.google.android.gms:play-services-maps:19.2.0")      // Map Display
implementation("com.google.android.gms:play-services-auth:21.3.0")      // Google Sign-In
```

### **Machine Learning**
```kotlin
implementation("org.tensorflow:tensorflow-lite:2.14.0")    // TensorFlow Lite Runtime
implementation("com.google.mlkit:face-detection:16.1.7")   // ML Kit Face Detection
```

### **Camera & Media**
```kotlin
// CameraX - Modern Camera API
implementation("androidx.camera:camera-core:1.3.1")
implementation("androidx.camera:camera-camera2:1.3.1")
implementation("androidx.camera:camera-lifecycle:1.3.1")
implementation("androidx.camera:camera-video:1.3.1")
implementation("androidx.camera:camera-view:1.3.1")
```

### **UI & Design**
```kotlin
implementation("com.google.android.material:material:1.9.0")      // Material Design
implementation("androidx.appcompat:appcompat:1.6.1")              // AppCompat
implementation("androidx.constraintlayout:constraintlayout:2.1.4") // ConstraintLayout
implementation("com.github.bumptech.glide:glide:4.16.0")          // Image Loading
implementation("com.vanniktech:android-image-cropper:4.5.0")      // Image Cropper
implementation("jp.wasabeef:blurry:4.0.0")                        // Blur Effects
```

### **Utilities & Support**
```kotlin
implementation("androidx.lifecycle:lifecycle-service:2.6.2")      // Lifecycle Service
implementation("androidx.browser:browser:1.5.0")                  // Browser Support
implementation("com.google.guava:guava:31.1-android")            // Guava (CameraX dependency)
```

### **Machine Learning Models**
- **yamnet.tflite** - Google's audio event classifier (521 classes)
- **scream_classifier.tflite** - Custom distress voice detector

---

## 🏗️ System Architecture

### Layered Architecture

```
┌─────────────────────────────────────────────────────────┐
│                 PRESENTATION LAYER                       │
│     Activities, Fragments, UI Components, Adapters       │
│  • MainActivity (SOS Button & Navigation)                │
│  • LiveLocation (GPS Tracking UI)                        │
│  • ProfileActivity, SettingsActivity, etc.               │
└────────────────┬────────────────────────────────────────┘
                 │
┌────────────────┴────────────────────────────────────────┐
│              BUSINESS LOGIC LAYER                        │
│        Managers, Helpers, Detectors, Algorithms          │
│  • SosEngine (Countdown, Alerts, Follow-ups, Retries)    │
│  • SmsGateway (SMS with real send/delivery results)      │
│  • LiveLocationSession (Live page on the web)            │
│  • EmergencyMessageHelper (Other messages)               │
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
│  • Firebase Storage                                      │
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

**Location:** `MainActivity.java`. One tap starts the countdown.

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

### 4. AI Voice Detection

**Location:** `VoiceDetectionService.java`, `helper/EmergencyPhraseDetector.java`

**ML Pipeline:**
```
Audio Input (16kHz, 16-bit PCM)
         ↓
Voice Activity Detection (VAD)
         ↓
Feature Extraction (MFCC - 40 coefficients)
         ↓
TensorFlow Lite Model Inference
         ↓
Scream Classifier (yamnet.tflite)
         ↓
Confidence Score > Threshold (0.5)
         ↓
Emergency Keyword Detection
         ↓
Trigger Emergency
```

**Supported Keywords:**
- "help", "emergency", "911", "police"
- Custom user-defined phrases

**Configuration:**
- **Confidence Threshold:** 0.5 (50%)
- **RMS Volume:** >0.05 minimum, >0.10 high intensity
- **Cooldown Period:** 30 seconds
- **Service Type:** FOREGROUND_SERVICE_MICROPHONE

---

## 📦 Installation & Setup

### Prerequisites

- ✅ **Android Studio** Arctic Fox (2020.3.1) or later
- ✅ **JDK** 11 or higher
- ✅ **Android SDK** Platform 34 (Android 14)
- ✅ **Gradle** 7.0+
- ✅ **Firebase Account** ([console.firebase.google.com](https://console.firebase.google.com))

### Step 1: Clone Repository

```bash
git clone https://github.com/yourusername/safety-app.git
cd Safety-App
```

### Step 2: Firebase Configuration

1. **Create Firebase Project**
   - Go to [Firebase Console](https://console.firebase.google.com)
   - Create new project named "Safety-App"

2. **Add Android App**
   - Package name: `com.example.safetyapp`
   - Download `google-services.json`
   - Place in `Safety-App/app/` directory

3. **Enable Firebase Services**
   - **Authentication** → Enable Email/Password provider
   - **Realtime Database** → Create database in **locked mode** (test mode lets anyone read all user data)
   - **Hosting** → Initialize for web tracking interface

4. **Deploy Web Tracking Interface**
   ```bash
   firebase init hosting
   firebase deploy --only hosting
   ```

5. **Deploy the Database Rules**

   The rules are in [`database.rules.json`](database.rules.json). Deploy them, never leave the database open:
   ```bash
   firebase deploy --only database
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
./gradlew assembleDebug
```

### Step 4: Install APK

```bash
# Connect Android device via USB with USB debugging enabled
adb install app/build/outputs/apk/debug/app-debug.apk
```

### Step 5: Configure Application

1. **Launch App** → Complete permission requests
2. **Sign Up/Login** using email
3. **Add Emergency Contacts** in Settings
4. **Customize Emergency Message**
5. **Enable Detection Services** (Shake, Voice, Power Button)
6. **Test Emergency Trigger** (countdown enabled for safety)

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
│   │   │   │   │   ├── SplashActivity.java          # Entry point, permissions
│   │   │   │   │   ├── MainActivity.java            # Main UI with SOS button
│   │   │   │   │   ├── LoginActivity.java           # User authentication
│   │   │   │   │   ├── SignupActivity.java          # User registration
│   │   │   │   │   ├── ProfileActivity.java         # Profile management
│   │   │   │   │   ├── LiveLocation.java            # Live tracking UI
│   │   │   │   │   ├── SaveSMSActivity.java         # Emergency contacts
│   │   │   │   │   ├── SafeZoneActivity.java        # Geofence management
│   │   │   │   │   ├── AIVoiceActivity.java         # Voice detection config
│   │   │   │   │   ├── InCaseEmergencyActivity.java # ICE information
│   │   │   │   │   ├── EvidenceRecordingActivity.java # Recording UI
│   │   │   │   │   ├── SettingsActivity.java        # App settings
│   │   │   │   │   ├── VoiceEnrollmentActivity.java # Voice training
│   │   │   │   │   └── ResetPasswordActivity.java   # Password recovery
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
│   │   │   │   ├── 📁 service/
│   │   │   │   │   ├── VoiceDetectionService.java   # AI voice detection
│   │   │   │   │   ├── VoiceMonitorService.java     # Alternative voice monitor
│   │   │   │   │   ├── EmergencyService.java        # Emergency coordinator
│   │   │   │   │   └── EvidenceUploadService.java   # Upload media to cloud
│   │   │   │   │
│   │   │   │   ├── 📁 helper/ (10 files)
│   │   │   │   │   ├── EmergencyMessageHelper.java  # SMS/WhatsApp sender
│   │   │   │   │   ├── SharedPreferencesHelper.java # Local data storage
│   │   │   │   │   ├── PersonalizedVoiceHelper.java # Voice embeddings
│   │   │   │   │   ├── EmergencyPhraseDetector.java # Keyword detection
│   │   │   │   │   ├── EmergencyIntentClassifier.java # Intent classification
│   │   │   │   │   ├── AmbientDistressDetector.java # Environmental sounds
│   │   │   │   │   ├── VocalStressDetector.java     # Voice stress analysis
│   │   │   │   │   ├── EmergencyTypeDetector.java   # Emergency categorization
│   │   │   │   │   ├── FaceDetectionHelper.java     # Face recognition
│   │   │   │   │   └── BackgroundKeywordDetector.java # Background keywords
│   │   │   │   │
│   │   │   │   ├── 📁 adapter/ (2 files)
│   │   │   │   │   ├── ContactsAdapter.java         # Contact list adapter
│   │   │   │   │   └── EmergencyServiceAdapter.java # Service list adapter
│   │   │   │   │
│   │   │   │   ├── 📁 Core Classes
│   │   │   │   │   ├── NirvoyApp.java               # App start-up
│   │   │   │   │   ├── LocationTrackingService.java # Location sharing started by hand
│   │   │   │   │   ├── VideoRecordingService.java   # Background video recorder
│   │   │   │   │   ├── ShakeDetector.java           # Shake detection algorithm
│   │   │   │   │   ├── BootReceiver.java            # Auto-start on boot
│   │   │   │   │   ├── Contact.java                 # Contact data model
│   │   │   │   │   ├── ContactUtils.java            # Contact utilities
│   │   │   │   │   └── BaseActivity.java            # Base activity class
│   │   │   │   │
│   │   │   │   └── 📁 ui/theme/ (Kotlin files)
│   │   │   │       ├── Color.kt                     # Color definitions
│   │   │   │       ├── Theme.kt                     # App theme
│   │   │   │       └── Type.kt                      # Typography
│   │   │   │
│   │   │   ├── 📁 res/
│   │   │   │   ├── layout/          # XML layouts (15+ files)
│   │   │   │   ├── drawable/        # Icons, images, vectors
│   │   │   │   ├── values/          # Strings, colors, styles
│   │   │   │   ├── anim/            # Animations
│   │   │   │   └── xml/             # Preferences, file paths
│   │   │   │
│   │   │   ├── 📁 assets/
│   │   │   │   ├── yamnet.tflite             # Google audio classifier
│   │   │   │   └── scream_classifier.tflite  # Scream detector model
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

### Runtime Permissions (Requested on First Launch)

| Permission | Purpose | Critical |
|------------|---------|----------|
| `ACCESS_FINE_LOCATION` | Precise GPS coordinates for tracking | ✅ Yes |
| `ACCESS_COARSE_LOCATION` | Approximate location fallback | ✅ Yes |
| `ACCESS_BACKGROUND_LOCATION` | Always-on tracking during emergencies | ✅ Yes |
| `SEND_SMS` | Emergency text messages to contacts | ✅ Yes |
| `READ_CONTACTS` | Select emergency contacts from phone | ⚠️ Optional |
| `RECORD_AUDIO` | Voice detection and audio evidence | ⚠️ Optional |
| `CAMERA` | Video evidence recording | ⚠️ Optional |
| `READ_PHONE_STATE` | Device state monitoring | ⚠️ Optional |
| `POST_NOTIFICATIONS` (API 33+) | Show alert notifications | ✅ Yes |
| `READ_MEDIA_IMAGES` (API 33+) | Access photos for profile | ⚠️ Optional |

### Special Permissions

| Permission | Purpose | How to Grant |
|------------|---------|--------------|
| `SYSTEM_ALERT_WINDOW` | Emergency overlay dialogs | Settings activity |
| Battery Optimization Exemption | Ensure background reliability | Settings activity |
| `FOREGROUND_SERVICE` | Background operation | Auto-granted |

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

**Firebase Data Structure:**
```
LiveLocations/
  {shareId}/                 # 128 random bits, so a link cannot be guessed
    userId: "user123"
    startTime: 1698765432000 # Links stop working 24 hours after this
    isActive: true
    currentLocation/
      latitude: 23.8103
      longitude: 90.4125
      timestamp: 1698765434000
      accuracy: 15.2
```

---

## 🗄️ Database Design

### Firebase Realtime Database Structure

```
firebase-root/
│
├── Users/
│   └── {userId}/
│       ├── profile/
│       │   ├── name: "John Doe"
│       │   ├── email: "john@example.com"
│       │   ├── phone: "+1234567890"
│       │   └── createdAt: 1698765432000
│       │
│       ├── emergencyContacts/
│       │   ├── {contactId}/
│       │   │   ├── name: "Jane Doe"
│       │   │   ├── phone: "+1234567891"
│       │   │   └── isPrimary: true
│       │
│       ├── emergencyMessage/
│       │   └── message: "I need help!"
│       │
│       └── settings/
│           ├── shakeDetectionEnabled: true
│           └── countdownDuration: 10
│
├── LiveLocations/
│   └── {shareId}/
│       ├── userId, startTime, isActive
│       └── currentLocation/
│           ├── latitude: 23.8103
│           └── longitude: 90.4125
│
└── EmergencyLogs/
    └── {userId}/
        └── {logId}/
            ├── triggerType: "shake"
            └── timestamp: 1698765432000
```

---

## 🔐 Security & Privacy

### Security Measures

- ✅ **Firebase Authentication** with secure token management
- ✅ **HTTPS/TLS** for all network communications
- ✅ **Location privacy** - only collected during emergencies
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
| **APK Size** | 42 MB |

---

## 🚀 Future Enhancements

### Planned Features

- 📱 **Home Screen Widget** - Quick SOS access
- ⌚ **Wearable Integration** - Android Wear support
- 🌍 **Multi-language Support** - Regional languages
- 💬 **Two-way Communication** - Contact responses
- 🏥 **Medical Information** - ICE data sharing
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
- ✅ Check in Settings that Shake Count is not Off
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
- **Version:** 1.0.0
- **Last Updated:** January 2025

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
- **TensorFlow** - ML framework
- **Material Design** - UI components
- **Open-source community** - Libraries and tools

---

## 📚 References

1. Android Developers - Foreground Services
2. Firebase Documentation - Realtime Database
3. TensorFlow Lite - Mobile ML
4. Google Play Services - Location API

---

<div align="center">

## Stay Safe with Nirvoy! 🛡️

**"নির্ভয়ে থাকুন, নিরাপদে থাকুন"**
*("Stay Fearless, Stay Safe")*

---

**Version 1.0.0** | **Last Updated: January 2025**

Made with ❤️ for a safer world

[⬆ Back to Top](#nirvoy-নরভয---personal-safety-application)

</div>
