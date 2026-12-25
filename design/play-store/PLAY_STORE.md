# Nirvoy on Google Play

Everything to paste into the Play Console, in the order in which it asks. The rules are from Google's help pages, read in December 2026.

**Files:** `icon.png`, `en/banner.png` and `bn/banner.png` (Google calls it "feature graphic"), and eight screenshots per language, in the order of their numbers. The people, phone numbers and addresses in them are made up. The app itself: `app/build/outputs/bundle/release/app-release.aab`.

## 1. Before the first upload

- [ ] Ask the other authors of the app for their OK. The licence in the README does not allow commercial use without permission.
- [x] The web pages name the developer, Razia Afrin Shraboni, and `shraboni.diit@gmail.com`.
- [x] Anonymous login is on in Firebase, so people can start without an account.
- [x] The web pages are online: `/privacy`, `/delete-account` and the live page `/track`.
- [ ] Test the release build on a real phone: SMS, calls, Google login, SOS with the app closed, restart of the phone.
- [ ] `com.nirvoy.app` is the name of the app for good after the first upload.
- [x] Shaking no longer keeps every phone awake (see "Battery" below).

A personal developer account from after 13 November 2023 first needs a closed test: at least 12 testers for 14 days in a row.

### The Play Console account belongs to somebody else

- **Access without a password:** the owner opens Play Console › Users and permissions, and invites you with the email address of your Google account. For everything in this guide you need: create, edit and delete draft apps; view app information (read-only); manage store presence; manage policy declarations; release apps to testing tracks; and for the release itself, release to production.
- **Privacy policy:** Google wants the policy to name either the owner of the account or the app. It names the app, so the developer in it may be somebody else. It is clearer for users to add who publishes the app.
- **Permission:** the owner needs the OK of the authors to publish the app (see the first point above).
- **Later:** the app belongs to that account. It can be moved to another one ("Transfer app").

### Battery

Since March 2026, Google Play may show an app less often, and warn about it on its page, when it keeps the phone awake for two hours or more within a day, in more than 5 % of its sessions. Up to version 3.1, shaking needed exactly that, all day, on every phone.

Since version 3.2, it depends on the phone:

- **Phones with a motion sensor that wakes them:** shaking is on, and the phone can sleep. This should no longer count.
- **All other phones:** shaking is off until the user turns it on, and the settings say that it uses battery. Only for people who turn it on (and for those who used the app before 3.2) does the app keep the phone awake.

The power button and Voice SOS do not count: the button needs nothing, and while the microphone is recording, Android itself keeps the phone awake, which Google leaves out.

After the release, look at Play Console › Quality › Android vitals › "Excessive partial wake locks". If the number is above 5 % there, too many people have turned shaking on, on phones without such a sensor. More about the rule in [Android's documentation](https://developer.android.com/topic/performance/vitals/excessive-wakelock).

## 2. Store listing

Category: Lifestyle or Tools. Email: `shraboni.diit@gmail.com`, as in the privacy policy. It is public. Website: `https://nirvoy-app.web.app`

### English (default)

**App name**

```
Nirvoy: SOS & Safety Alert
```

**Short description**

```
One touch sends an SOS with your location to the people you trust, by SMS.
```

**Full description**

```
Nirvoy is an app for personal safety. In an emergency, one touch sends an SOS by SMS to your emergency contacts, with your location.

When you need help
• Press the SOS button, shake the phone, or press the power button several times. The last two also work while the screen is off. On some phones, you first turn on shaking in the settings.
• A countdown gives you time to cancel. If you hold the button, the SOS goes out right away.
• Your contacts get an SMS with your name, your message, a map link and your battery level. Your address follows.
• Your phone calls them one after the other. A ringing phone is harder to miss than an SMS.
• They can follow you on a live map in any browser. They do not need an app.
• You see your own address and the emergency number of the country you are in.
• When you are safe, you stop the SOS, and your contacts get an SMS that says so.

Made for the moment when it counts
• Works without internet. The SOS is a normal SMS, so mobile reception is enough.
• Keeps trying. If an SMS does not get through, Nirvoy sends it again.
• Shows at a glance whether an SOS would work, and helps you fix what is missing.
• Knows the emergency numbers of more than 200 countries and territories.
• Explains the settings that some phones need to keep the protection running.
• A test message shows you and your contacts that everything works.

Also useful every day
• Share your live location, or tell everyone "I'm safe", in the app you like best.
• Set a PIN, so that nobody else can stop the SOS.
• Record a video as evidence. It stays on your phone.
• Keep your blood group, allergies and medicines ready for someone who helps you.
• English and Bangla, light and dark.

Your data is yours
No advertising, no tracking, and your data is never sold. You can use Nirvoy without an account, and delete everything in the app at any time.

Why Nirvoy asks for permissions
• SMS: to send the SOS to your emergency contacts, even without internet. Nirvoy does not read your messages.
• Location: Nirvoy collects location data to send your position to your emergency contacts during an SOS, and to people you share it with, even when the app is closed or not in use.
• Phone: to call your emergency contacts during an SOS.
• Camera and microphone: for the video, and for Voice SOS (beta) if you turn it on.

Please note
Nirvoy does not replace the police or an ambulance. If you can, call the emergency number yourself. SMS and calls need a SIM card and reception, and your network may charge for them. Set everything up and test it before you need it.

Nirvoy means "without fear" in Bangla.
```

**What is new**

```
The first version on Google Play. Please set up your contacts and send them a test message.
```

### Bangla (bn-BD)

**App name**

```
নির্ভয়: SOS ও নিরাপত্তা
```

**Short description**

```
এক ছোঁয়ায় বিশ্বস্ত মানুষদের কাছে এসএমএসে যায় SOS ও আপনার লোকেশন।
```

**Full description**

```
নির্ভয় ব্যক্তিগত নিরাপত্তার একটি অ্যাপ। জরুরি মুহূর্তে এক ছোঁয়ায় আপনার জরুরি কন্টাক্টদের কাছে এসএমএসে SOS চলে যায়, সঙ্গে আপনার লোকেশন।

যখন সাহায্য দরকার
• SOS বাটনে চাপ দিন, ফোন ঝাঁকান, অথবা পাওয়ার বাটন কয়েকবার চাপুন। শেষ দুটি স্ক্রিন বন্ধ থাকলেও কাজ করে। কিছু ফোনে আগে সেটিংসে ঝাঁকুনি চালু করতে হয়।
• কাউন্টডাউন চলার সময় বাতিল করতে পারেন। বাটন চেপে ধরে রাখলে SOS সঙ্গে সঙ্গে চলে যায়।
• কন্টাক্টরা এসএমএসে আপনার নাম, বার্তা, ম্যাপের লিংক ও ব্যাটারির চার্জ পান। এরপর যায় আপনার ঠিকানা।
• আপনার ফোন একে একে তাঁদের কল করে। এসএমএস চোখ এড়াতে পারে, কিন্তু ফোন বাজলে খেয়াল হয়।
• যেকোনো ব্রাউজারে লাইভ ম্যাপে তাঁরা আপনাকে দেখতে পারেন। কোনো অ্যাপ লাগে না।
• আপনি নিজের ঠিকানা এবং যে দেশে আছেন তার জরুরি নম্বর দেখতে পান।
• নিরাপদ হলে আপনি SOS বন্ধ করেন, আর কন্টাক্টরা এসএমএসে তা জানতে পারেন।

দরকারের মুহূর্তের জন্য তৈরি
• ইন্টারনেট ছাড়াও চলে। SOS একটি সাধারণ এসএমএস, তাই মোবাইল নেটওয়ার্ক থাকলেই হয়।
• চেষ্টা চালিয়ে যায়। কোনো এসএমএস না গেলে নির্ভয় আবার পাঠায়।
• SOS কাজ করবে কি না, তা এক নজরে দেখায়, আর যা বাকি তা ঠিক করতে সাহায্য করে।
• ২০০টির বেশি দেশ ও অঞ্চলের জরুরি নম্বর জানে।
• কিছু ফোনে সুরক্ষা চালু রাখতে যে সেটিংস লাগে, তা বুঝিয়ে দেয়।
• পরীক্ষামূলক বার্তা পাঠিয়ে দেখে নিতে পারেন, সব ঠিক আছে কি না।

প্রতিদিনের কাজেও
• আপনার পছন্দের অ্যাপে লাইভ লোকেশন শেয়ার করুন, বা সবাইকে জানান “আমি নিরাপদ”।
• একটি পিন দিন, যাতে অন্য কেউ SOS বন্ধ করতে না পারে।
• প্রমাণ হিসেবে ভিডিও রেকর্ড করুন। এটি আপনার ফোনেই থাকে।
• রক্তের গ্রুপ, অ্যালার্জি ও ওষুধের তথ্য সাহায্যকারীর জন্য হাতের কাছে রাখুন।
• বাংলা ও ইংরেজি, লাইট ও ডার্ক।

আপনার তথ্য আপনারই
বিজ্ঞাপন নেই, ট্র্যাকিং নেই, আর আপনার তথ্য কখনো বিক্রি করা হয় না। অ্যাকাউন্ট ছাড়াই নির্ভয় ব্যবহার করতে পারেন, আর যেকোনো সময় অ্যাপ থেকেই সব মুছে ফেলতে পারেন।

কেন অনুমতি চাওয়া হয়
• এসএমএস: ইন্টারনেট ছাড়াও জরুরি কন্টাক্টদের কাছে SOS পাঠাতে। নির্ভয় আপনার এসএমএস পড়ে না।
• লোকেশন: SOS চলার সময় জরুরি কন্টাক্টদের কাছে এবং আপনি যাঁদের সঙ্গে শেয়ার করেন তাঁদের কাছে আপনার অবস্থান পাঠাতে নির্ভয় লোকেশন সংগ্রহ করে, অ্যাপ বন্ধ থাকলে বা ব্যবহার না করলেও।
• ফোন: SOS চলার সময় জরুরি কন্টাক্টদের কল করতে।
• ক্যামেরা ও মাইক্রোফোন: ভিডিওর জন্য, আর চালু করলে কণ্ঠে SOS-এর (পরীক্ষামূলক) জন্য।

মনে রাখুন
নির্ভয় পুলিশ বা অ্যাম্বুলেন্সের বিকল্প নয়। পারলে নিজেই জরুরি নম্বরে কল করুন। এসএমএস ও কলের জন্য সিম কার্ড ও নেটওয়ার্ক লাগে, আর অপারেটর এর খরচ নিতে পারে। দরকার হওয়ার আগেই সব ঠিক করে পরীক্ষা করে রাখুন।
```

**What is new**

```
Google Play-এ প্রথম সংস্করণ। কন্টাক্ট যোগ করে তাঁদের একটি পরীক্ষামূলক বার্তা পাঠান।
```

## 3. App content

| Question | Answer |
|---|---|
| Privacy policy | `https://nirvoy-app.web.app/privacy` |
| Ads | No |
| App access | Everything is available without a login. Say how: "Tap Get started on the first screen. An SOS needs a SIM card. Add your own number as the emergency contact." |
| Advertising ID | No |
| News, government, financial features | No |
| Health | "Emergency and First Aid". The user can also store medical details to show to a helper. |
| Target age | 13 and older. The privacy policy says the same. |
| Content rating | No violence, sexuality, drugs, gambling or bad language. The app shares the user's location with people the user chooses: yes. |

### Data safety

Encrypted in transit: **yes**. Users can ask for deletion: **yes**, `https://nirvoy-app.web.app/delete-account`. Accounts: email and password, or Google.

Nothing is **shared** in Google's sense: Firebase works on our behalf, and the emergency contacts get data because the user wants it.

| Collected | Required? | Purpose |
|---|---|---|
| Approximate and precise location | Required | App functionality |
| Name | Required | App functionality, account management |
| Email address | Optional | Account management |
| User IDs (random number of the account) | Required | App functionality, account management |
| Address, phone number | Optional | App functionality |
| Health info (blood group, allergies, illnesses, medicines) | Optional | App functionality |
| Photos (profile photo) | Optional | App functionality |
| Contacts (names and numbers of the emergency contacts) | Required | App functionality |
| Other user-generated content (the SOS message) | Optional | App functionality |

Firebase also notes IP addresses, against misuse. If the form has an entry for them, tick it, with the purpose "Fraud prevention, security, and compliance". Nirvoy does not use them to find out where somebody is.

None of it is only processed for a moment ("ephemerally"). Not collected: videos (they stay on the phone), SMS, app activity, crash logs, device IDs. Voice SOS listens on the phone itself: the sound is neither stored nor sent, so it is not "collected" in Google's sense. The voice file that it loads from GitHub contains only data. Google does not allow apps to load program code from anywhere else.

## 4. Permissions that Google checks by hand

Each of these needs a video, on YouTube (unlisted is enough) or as an MP4 link. Two are enough. Shaking has to be on for both, see Settings › "Shake to send an SOS":

- **Video A, about a minute, for everything except background location.** Home screen with "SOS is ready" › tap SOS › countdown › SMS going out › the contact's phone with the SMS and the live map › a call comes in › "I'm safe, stop the SOS". Then: lock the phone, shake it, and the countdown appears over the lock screen. Then: Share location, with its notification and Stop. Then: Record video, with its notification. Then: Settings › Voice SOS › turn it on › leave the app, call "Help me! Help me!", and the countdown appears.
- **Video B, at most 30 seconds, for background location.** Settings › Permissions › "Location all the time" › the app's own explanation › Android's question › "Allow all the time". Then close the app, shake the phone, and show that the SMS contains the location.

### SMS (`SEND_SMS`)

Core function: **Physical safety / emergency alerts to send SMS**

```
Nirvoy is a personal safety app. When the user presses the SOS button, shakes the phone or presses the power button several times, it sends an SOS by SMS to the emergency contacts the user has chosen, with the user's name, message and location.

The SMS must go out by itself. In an emergency the user cannot open a messaging app and confirm a message to every contact, and the phone may be locked. It must also work without internet. An SMS intent can do neither.

Nirvoy only sends: the SOS, its updates (address, live link, new position), the message that the SOS is over, and a test message that the user starts. "Share location" and "I'm safe" open the user's own messaging app instead. Nirvoy does not read or receive SMS.
```

### Location in the background (`ACCESS_BACKGROUND_LOCATION`)

Google wants **one** feature here, so name only the SOS.

```
SOS alert. The user can start an SOS while the app is closed or the phone is locked, by shaking it or pressing the power button several times. Nirvoy then sends the user's position to their emergency contacts, by SMS and on a live map, until the user stops the SOS.

Without background location, an SOS that starts this way could not say where the user is, which is the most important part of it. Nirvoy needs this permission only for the SOS.
```

### Foreground services

| Type | Description | If it is delayed or interrupted |
|---|---|---|
| Special use | Watches for the user's emergency gesture (shake or power button), then runs the countdown and the SOS: SMS with retries, and calls. No other type fits, because it waits for a gesture, not for a time or a message. | The gesture would do nothing in an emergency, or a running SOS would stop halfway. |
| Location | Sends the position to the emergency contacts during an SOS, and to people the user shares it with. The user starts and stops both. | The contacts would see an old position. |
| Camera, microphone | Records one minute of video with sound as evidence, after a tap or at the start of an SOS. It stays on the phone. | The evidence would be lost. |
| Microphone (Voice SOS, beta) | Background audio access for voice commands: listens for a call for help ("Help me!" two times) and then starts the SOS countdown. Only if the user has turned it on. The phone does this offline, without recording or sending any sound. A notification is shown the whole time. | A call for help would not be heard. |

### Full-screen alerts (`USE_FULL_SCREEN_INTENT`)

Nirvoy is neither an alarm clock nor a phone app, so Google does not allow this in advance. That is fine: the app asks the user, and otherwise shows a notification with a Cancel button.

## 5. After the first upload

- [ ] Play Console › Test and release › App integrity: copy the **SHA-1 of the app signing key** to Firebase › Project settings › Nirvoy Play Store › Add fingerprint. Without it, Google login fails in the version from the store.
- [ ] Install the app from the test track, and try the Google login and an SOS once more.
- [ ] Testers who have installed the APK from GitHub must remove it before they install the app from Google Play, because Google signs it with a key of its own.
- [ ] Every new upload needs a higher `versionCode` in `app/build.gradle.kts`.
