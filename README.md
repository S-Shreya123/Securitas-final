# 🛡️ Securitas — Real-Time Personal Safety Monitoring System (Android)

Securitas is an Android-based personal safety application designed to continuously monitor user safety status and automatically trigger emergency responses when potential distress is detected. The system combines periodic safety check-ins, behavioral triggers, and real-time location tracking to ensure rapid response during emergencies.

---

## 🚨 Key Features

### ⏱️ 1. Heartbeat Safety Check System
- Periodic safety prompts are shown to the user at fixed intervals
- User responds with:
  - SAFE
  - UNSAFE
  - PANIC
  - No response (MISSED)
- System dynamically escalates based on user response

---

### 📊 2. Escalation-Based Emergency Alerts
- 1 missed response → Notifies Family
- 2 missed responses → Family + Friends
- 3 missed responses → Family + Friends + Community
- 4+ missed responses → Full emergency escalation (Police + All contacts)

---

### 📍 3. Real-Time Location Sharing
- Live GPS tracking during active sessions
- Emergency alerts include Google Maps location links for immediate tracking

---

### 🎤 4. Audio-Based Distress Detection
- Microphone monitoring during emergency state
- Detects abnormal sound patterns indicating distress
- Automatically triggers emergency alert when critical audio threshold is reached

---

### 📱 5. Multi-Signal Panic Detection System
Securitas detects potential emergencies through multiple triggers:
- App force close / screen off events
- Volume button patterns
- Missed safety check-ins
- Manual panic trigger
- Gesture-based unsafe patterns

---

### ✋ 6. Pattern-Based Safety Input
- Custom gesture input system for quick safety confirmation
- Used to validate SAFE / UNSAFE states during prompts

---

### 👥 7. Emergency Contact Management
- Users can configure:
  - Family contacts
  - Friends contacts
  - Community contacts
  - Emergency services (Police)
- Stored locally and synced via Firebase Firestore

---

### 🔁 8. Persistent Background Monitoring
- Foreground service ensures continuous monitoring
- Location updates and safety checks run even when app is minimized

---

## 🏗️ System Architecture

- **Frontend/UI Layer:** Activities (Main, Profile, Heartbeat)
- **Core Engine:** SafeWalkService
- **Alert System:** AlertManager (SMS + escalation logic)
- **Input System:** Pattern recognition + broadcast receivers
- **Data Layer:** SharedPreferences + Firebase Firestore

---

## ⚙️ Tech Stack

- Kotlin (Android)
- Android Services (Foreground Service)
- Firebase Firestore
- Google Location Services (FusedLocationProviderClient)
- SMS Manager API
- Android Broadcast Receivers
- Custom Views (Pattern Detection)

---

## 📌 How It Works

1. User starts SafeWalk session
2. App begins continuous background monitoring
3. Periodic heartbeat prompts appear
4. User responses determine safety state
5. System escalates alerts based on risk level
6. Emergency triggers automatically send location + alerts

---

## 🔐 Permissions Used

- Location (Fine & Coarse)
- SMS Sending
- Microphone Access
- Phone State Access
- Notifications
- Overlay Permission

---

## ⚠️ Disclaimer
This application is a prototype designed for educational and hackathon purposes. It demonstrates safety monitoring concepts and should not be used as a replacement for official emergency systems.

---

## 🚀 Future Improvements

- Machine learning-based anomaly detection
- Cloud-based emergency dashboard
- Wearable integration (smartwatch support)
- Offline emergency fallback system
- End-to-end encrypted alert system

---

## 👩‍💻 Author

Built as a personal safety innovation project focusing on real-time emergency detection and response automation.
