# FraudShield 🛡️

**On-device AI spam & fraud detection for Android**

FraudShield analyzes incoming SMS messages using a Multinomial Naive Bayes model running entirely on-device. No message content leaves your device.

---

## Architecture

```
com.fraudshield/
├── data/
│   ├── db/
│   │   ├── dao/           — Room DAOs (FlaggedMessageDao, ReportedNumberDao)
│   │   ├── entities/      — Room entities (FlaggedMessage, ReportedNumber)
│   │   └── FraudShieldDatabase.kt
│   └── model/
│       └── NaiveBayesModel.kt  — JSON model data class
├── ml/
│   └── SpamClassifier.kt       — MNB inference engine
├── receiver/
│   └── SmsReceiver.kt          — BroadcastReceiver for incoming SMS
├── repository/
│   ├── FirebaseRepository.kt   — Firebase Realtime DB operations
│   └── FraudShieldRepository.kt — Unified data layer
├── ui/
│   ├── components/             — Reusable Compose components
│   ├── screens/                — 4 screens: Dashboard, Messages, Detail, Test
│   ├── theme/                  — Material3 theme
│   └── Navigation.kt           — NavHost + bottom navigation
├── utils/
│   ├── Extensions.kt
│   └── NotificationHelper.kt
├── viewmodel/
│   └── FraudShieldViewModel.kt
└── MainActivity.kt
```

---

## Setup Instructions

### Step 1: Prerequisites

- Android Studio Hedgehog or later
- JDK 17+
- Android SDK 35
- Python 3.10+ (for model training only)

### Step 2: Clone & Open

```bash
git clone <repo-url>
cd FraudShield
```

Open in Android Studio and let Gradle sync complete.

### Step 3: Firebase Setup

1. Go to [Firebase Console](https://console.firebase.google.com)
2. Create a new project called **FraudShield**
3. Add an Android app:
   - Package name: `com.fraudshield`
   - Download `google-services.json`
4. Replace `app/google-services.json` with your downloaded file
5. In Firebase Console → **Realtime Database** → Create database
6. Go to **Rules** tab and paste the contents of `firebase_database_rules.json`

### Step 4: Train the Model (Optional — app ships with a pre-built model.json)

```bash
# Download dataset
wget https://archive.ics.uci.edu/ml/machine-learning-databases/00228/smsspamcollection.zip
unzip smsspamcollection.zip

# Install dependencies
pip install scikit-learn pandas numpy

# Train and export
python train_model.py --input SMSSpamCollection --output app/src/main/assets/model.json --top-words 5000
```

The `--top-words 5000` flag selects the 5000 most discriminative words to keep model.json under 2MB.

A pre-built `model.json` is already included in `app/src/main/assets/`. You only need to retrain if you want to use a different dataset.

### Step 5: Build & Run

```bash
./gradlew assembleDebug
```

Or press **Run ▶** in Android Studio.

### Step 6: Grant Permissions

On first launch, grant:
- **Receive SMS** — required for automatic detection
- **Read SMS** — required for message body analysis
- **Notifications** — for spam alerts

---

## How the ML Model Works

### Multinomial Naive Bayes

The classifier uses Bayes' theorem to compute the posterior probability of each class (spam/ham) given the observed words:

```
log P(spam | message) = log P(spam) + Σ log P(word_i | spam)
log P(ham  | message) = log P(ham)  + Σ log P(word_i | ham)
```

All computations are in log-space to avoid numerical underflow with very small probabilities.

**Laplace (add-1) smoothing** handles words not seen during training:
```
log P(word | class) = log((count(word, class) + 1) / (total_words + vocab_size))
```

### Hybrid Risk Scoring

The final 0–100% risk score combines multiple signals:

| Signal | Boost |
|--------|-------|
| ML spam probability (base, 0–60%) | Variable |
| URL / short link detected | +15% |
| OTP / verification keyword | +20% |
| Banking keywords | +10% |
| Urgency language | +8% |
| Firebase community reports | +2% per report (max +25%) |

**Classification threshold:** SPAM if risk score ≥ 50% OR ML spam probability > 60%.

### Preprocessing Pipeline

Mirrors exactly between Python training and Kotlin inference:

1. Lowercase entire message
2. Remove all non-alphanumeric characters (replace with space)
3. Tokenize by whitespace
4. Drop tokens with length < 2

---

## Privacy

- ✅ All spam detection runs **on-device**
- ✅ Message content is **never uploaded** to any server
- ✅ Firebase stores **only phone numbers** and report counts
- ✅ No third-party analytics or ML cloud APIs

---

## Firebase Database Structure

```
flagged_numbers/
  "+447700900123"/
    reportCount: 5
    lastReported: 1728000000000
  "ALERT"/
    reportCount: 12
    lastReported: 1728001234567
```

---

## Dependencies

| Library | Purpose |
|---------|---------|
| Jetpack Compose | UI |
| Room 2.6 | Local database |
| Firebase Realtime DB | Community report counts |
| Gson | model.json deserialization |
| Kotlin Coroutines | Async operations |
| Lifecycle ViewModel | MVVM state management |
| Navigation Compose | Screen routing |
| Material3 | Design system |

---

## Testing Spam Detection

Use the **Test** tab in the app to analyze messages manually. Sample spam messages are pre-loaded for quick testing.

Example spam message that should score high:
```
URGENT: Your bank account has been suspended. Verify KYC immediately at http://bit.ly/secure-bank
```

Example legitimate message:
```
Hey, are you free for lunch today? Let me know!
```

---

## Building for Release

1. Generate a signing keystore: `keytool -genkey -v -keystore fraud_shield.jks -keyAlg RSA -keysize 2048 -validity 10000`
2. Add signing config to `app/build.gradle.kts`
3. `./gradlew assembleRelease`

---

## License

MIT License — see LICENSE file.
