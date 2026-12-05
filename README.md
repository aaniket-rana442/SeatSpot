# Smart Library – Seat Booking & Library Management (Android)

A smart library app for college students and the librarian, built with **Kotlin**, **Jetpack Compose** and **Firebase Cloud Firestore**. Students can book seats floor by floor, reserve group study chambers, issue or request books, ask for iMac lab access, and chat with a data-driven assistant. The librarian manages requests, books, seats and chambers from a separate dashboard.


## Features

### Student portal
- **Seats:** floor-wise seat map (Ground, 2, 4, 5) laid out as study tables, with live status colours: green available, red occupied, blue yours, grey maintenance.
- **Release on leaving:** a student books a seat when they arrive and releases it when they leave, so everyone sees it free again straight away.
- **Private chambers (Floor 5):** 200 individual chambers, each booking lasts 60 minutes, one booking per student per day, and the chamber frees itself when the hour ends.
- **Books:** search by title, author, ISBN or category, filter by category, request an issue, or suggest a book for purchase.
- **Facilities:** request access to any of 20 iMac workstations (Floor 3, needs librarian approval) and book one of the 5 group study chambers (Floor 4, up to 10 students).
- **AI Assistant:** ask about free seats, chambers, books and your issued books. Answers come from live database data.
- **Activity:** your current seat with a release button, your requests with their status and due dates, and a history log.

### Librarian portal
- **Overview:** total and occupied seats, occupancy per floor, pending requests, book copies and chamber usage.
- **Requests:** approve or reject book issue, book purchase and iMac access requests. Approving an issue lowers the book's copy count and sets a 14-day due date.
- **Books:** add books and see copy counts.
- **Seats:** view every floor, mark seats as under maintenance, or cancel a booking.
- **Chambers:** monitor all group cubicles and cancel bookings.

### Library floors

| Floor | Purpose | How it works in the app |
|---|---|---|
| Ground | Collaborative study area | 40 seats, book on arrival, release on leaving |
| 2 | General reading hall | 100 seats, book on arrival, release on leaving |
| 3 | iMac and computer lab | 20 workstations, request access and wait for approval |
| 4 | Study hall and group chambers | 85 seats plus 5 group chambers (up to 10 students each) |
| 5 | Private study chambers | 200 chambers, 60 minutes, once per day |

---

## Tech stack

| Layer | Technology |
|---|---|
| Language | Kotlin 1.9 |
| UI | Jetpack Compose with Material 3 |
| Database | Firebase Cloud Firestore (real-time) |
| Async | Kotlin Coroutines and Flow |
| Build | Gradle (Kotlin DSL), Android Gradle Plugin 8.5 |
| Min SDK | 26 (Android 8.0) |

---

## How it works

```
Screens (App.kt)  --calls-->  Repo.kt  --read / write / transactions-->  Cloud Firestore
       ^                                                                       |
       +------------------------------ live updates --------------------------+
```

- **App.kt:** all screens (splash, login, student and librarian portals).
- **Repo.kt:** every Firestore read, write and transaction, plus the sample-data seeding.
- **Real-time updates:** screens listen to Firestore, so a seat booked on one phone turns red on every other phone within a second or two.
- **No double booking:** booking a seat or chamber runs as a Firestore transaction that checks the seat is still free before saving.
- **Auto-expiry:** Floor 5 bookings store an expiry time, and the app treats the chamber as free once that time passes.
- **Sample data:** on first launch the app fills an empty database with sample students, a librarian, books, seats and chambers.

### Firestore collections (1 database, 7 collections)

| Collection | Purpose | Main fields |
|---|---|---|
| `students` | Student accounts (document ID = student ID) | name, password, lastChamberDate |
| `librarians` | Librarian accounts | name, password |
| `books` | Book catalogue | title, author, isbn, category, quantity |
| `seats` | Every seat and its status | floor, number, status, bookedBy, expiresAt |
| `chambers` | The 5 group study chambers | name, bookedBy, team, purpose, size |
| `requests` | Issue, purchase and iMac requests | type, studentId, detail, ref, status, time, due |
| `activity` | Student activity history | studentId, text, time |

### AI assistant

The assistant is **rule-based**, not a language model. It lowercases the question, detects a floor, then checks keyword rules in order and builds the reply from live Firestore data (free seats, free chambers, matching books, issued books and due dates, iMac steps). It only reads data and never books anything for you.

---

## Sample login credentials (test data)

These accounts are created automatically on first launch.

| Role | ID | Password |
|---|---|---|
| Student | `S101` | `1234` |
| Student | `S102` | `1234` |
| Student | `S103` | `1234` |
| Librarian | `L482` | `lib@482` |

- New students can also register from the login screen with their own ID, name and password, and they are saved in the `students` collection.
- To sign in as the librarian, tap **Librarian login** under the Log In button.

---

## Installation

The Firebase configuration file `google-services.json` is **not included** in this repository for security reasons. You need to create your own Firebase project.

### Option 1: Run from source in Android Studio

**Requirements:** Android Studio (recent version), JDK 17 (bundled with Android Studio), and an Android emulator or a phone running Android 8.0 or later.

1. **Clone the repository**
   ```
   git clone https://github.com/aaniket-rana442/SeatSpot.git
   ```
2. **Create a Firebase project** at [console.firebase.google.com](https://console.firebase.google.com).
3. **Add an Android app** to the project with the package name `com.example.smartlibrary`.
4. **Download `google-services.json`** and place it inside the `app/` folder (next to `app/build.gradle.kts`).
5. **Create the database:** in the Firebase console open **Databases and storage → Firestore → Create database**, choose a location and start in **test mode**.
6. **Set the rules** (Firestore → **Rules** tab → paste → **Publish**):
   ```
   rules_version = '2';
   service cloud.firestore {
     match /databases/{database}/documents {
       match /{document=**} {
         allow read, write: if true;
       }
     }
   }
   ```
   These rules are open to everyone and are for testing only.
7. **Open the project:** in Android Studio choose **File → Open** and select the folder that contains `settings.gradle.kts`. Wait for the Gradle sync to finish.
8. **Run** the app on an emulator or a phone with the green Run button. On first launch the app seeds the sample data, then you can log in with the credentials above.

## Project structure

```
SeatSpot/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       └── java/com/example/smartlibrary/
│           ├── MainActivity.kt   # entry point
│           ├── App.kt            # all screens and the AI assistant logic
│           └── Repo.kt           # Firestore access, transactions, sample data
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
└── gradle/wrapper/gradle-wrapper.properties
```

---

