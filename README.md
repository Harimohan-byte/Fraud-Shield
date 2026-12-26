<p align="center">
  <img src="banner.png" alt="FraudShield" width="100%">
</p>

<h1 align="center">FraudShield</h1>

<p align="center">
  <b>On-device SMS fraud detection for Android</b><br>
  Every incoming message is scored for risk. Its text never leaves the phone.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/platform-Android-111418?style=flat-square" alt="Platform: Android">
  <img src="https://img.shields.io/badge/language-Kotlin-111418?style=flat-square" alt="Language: Kotlin">
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-111418?style=flat-square" alt="UI: Jetpack Compose">
  <img src="https://img.shields.io/badge/license-MIT-111418?style=flat-square" alt="License: MIT">
  <img src="https://img.shields.io/badge/HackSecure'26-First%20Prize-c0392b?style=flat-square" alt="First Prize, HackSecure'26">
</p>

<p align="center">
  <a href="#overview">Overview</a> ·
  <a href="#how-it-works">How it works</a> ·
  <a href="#getting-started">Getting started</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#privacy">Privacy</a>
</p>

---

## Overview

SMS fraud relies on urgency: a blocked account, an expiring KYC, a link that must be opened now. FraudShield inspects each message as it arrives and warns you before you act on it.

It combines a Multinomial Naive Bayes classifier running on the device with rule-based signals and community reports, producing a single risk score from 0 to 100%.

| | |
|---|---|
| **Private by design** | Classification runs locally. No cloud ML APIs. |
| **Layered scoring** | Machine learning, message heuristics and community reports. |
| **Automatic** | Incoming SMS are analysed in the background with instant alerts. |
| **Testable** | A built-in Test screen scores any message you paste. |

Developed for HackSecure'26 (NIT Hamirpur, MeitY ISEA Phase-III), where it won First Prize.

## How it works

```mermaid
flowchart LR
    A[Incoming SMS] --> B[Preprocessing]
    B --> C[Naive Bayes classifier]
    A --> E[Rule-based signals]
    F[(Community reports)] --> D
    C --> D[Risk score]
    E --> D
    D --> G{Threshold}
    G -->|Spam| H[Alert user]
    G -->|Safe| I[No action]
```

### Risk scoring

| Signal | Contribution |
|:--|:--|
| Classifier spam probability | Base score, 0–60% |
| URL or short link | +15% |
| OTP or verification keyword | +20% |
| Banking keyword | +10% |
| Urgency language | +8% |
| Community reports | +2% per report, up to +25% |

A message is marked as spam when its **risk score is at least 50%**, or the **classifier's spam probability exceeds 60%**.

### The classifier

Each class (spam or ham) is scored in log space, which avoids numerical underflow:

$$\log P(c \mid m) \propto \log P(c) + \sum_{i} \log P(w_i \mid c)$$

Laplace smoothing handles words unseen during training:

$$P(w \mid c) = \frac{\text{count}(w, c) + 1}{N_c + |V|}$$

Here $N_c$ is the total number of words in class $c$ and $|V|$ is the vocabulary size.

Preprocessing is identical in Python training and Kotlin inference: lowercase the text, replace non-alphanumeric characters with spaces, split on whitespace, and drop tokens shorter than two characters.

## Getting started

### Requirements

- Android Studio Hedgehog or later
- JDK 17 or later
- Android SDK 35
- Python 3.10 or later (only for retraining)

### Installation

**1. Clone the repository**

```bash
git clone <repo-url>
cd FraudShield
```

Open the project in Android Studio and let Gradle sync.

**2. Configure Firebase**

1. Create a project named `FraudShield` in the [Firebase Console](https://console.firebase.google.com).
2. Add an Android app with the package name `com.fraudshield`.
3. Download `google-services.json` and replace `app/google-services.json`.
4. Create a Realtime Database.
5. Paste the contents of `firebase_database_rules.json` into the **Rules** tab.

**3. Build**

```bash
./gradlew assembleDebug
```

Alternatively, press **Run** in Android Studio.

**4. Grant permissions**

| Permission | Purpose |
|:--|:--|
| Receive SMS | Automatic detection |
| Read SMS | Message analysis |
| Notifications | Spam alerts |

### Try it

Open the **Test** screen and paste either message.

| Expected | Message |
|:--|:--|
| Spam | `URGENT: Your bank account has been suspended. Verify KYC immediately at http://bit.ly/secure-bank` |
| Safe | `Hey, are you free for lunch today? Let me know!` |

<details>
<summary><b>Retraining the model</b></summary>
<br>

A pre-built `model.json` ships in `app/src/main/assets/`. To train your own:

```bash
wget https://archive.ics.uci.edu/ml/machine-learning-databases/00228/smsspamcollection.zip
unzip smsspamcollection.zip
pip install scikit-learn pandas numpy
python train_model.py --input SMSSpamCollection --output app/src/main/assets/model.json --top-words 5000
```

`--top-words 5000` keeps the most discriminative words so the model stays under 2 MB.

</details>

<details>
<summary><b>Release build</b></summary>
<br>

```bash
keytool -genkey -v -keystore fraud_shield.jks -keyalg RSA -keysize 2048 -validity 10000
# add the signing config to app/build.gradle.kts, then:
./gradlew assembleRelease
```

Keep the keystore out of version control.

</details>

## Architecture

The app follows MVVM, with a repository layer over Room and Firebase.

```
com.fraudshield/
├── data/
│   ├── db/              Room database, DAOs and entities
│   └── model/           Model data class
├── ml/                  Naive Bayes inference engine
├── receiver/            Incoming SMS broadcast receiver
├── repository/          Unified data layer and Firebase operations
├── ui/                  Compose screens, components, theme, navigation
├── utils/               Extensions and notification helper
├── viewmodel/           UI state
└── MainActivity.kt
```

**Built with** Kotlin Coroutines, Jetpack Compose, Material 3, Navigation Compose, Room 2.6, Firebase Realtime Database and Gson.

## Privacy

- Spam detection runs entirely on the device.
- Message content is never uploaded.
- Firebase stores only sender numbers or IDs, report counts and report times.
- No third-party analytics.
