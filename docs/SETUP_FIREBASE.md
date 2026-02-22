# Firebase Setup From Scratch

This repository does **not** include `google-services.json`.  
You must set up Firebase locally before running the app.

Before Firebase steps:
1. Copy `local.properties.example` to `local.properties`.
2. Set `sdk.dir` in `local.properties` to your local Android SDK path.

## 1) Create Firebase project
1. Open Firebase Console.
2. Create a new project.
3. Enable Google Analytics only if your team needs it.

## 2) Add Android app in Firebase
1. In Firebase project settings, add Android app.
2. Use package name: `com.krishigyan.LeadManagement`.
3. Register app.
4. Download `google-services.json`.
5. Use `app/google-services.json.example` as a reference template.
6. Place the real file at:
   - `app/google-services.json`

## 3) Enable Firestore
1. Open Firestore Database.
2. Create database (Native mode).
3. Choose region as per your deployment requirements.

## 4) Enable Auth (Email/Password)
1. Open Authentication.
2. Go to Sign-in methods.
3. Enable `Email/Password`.

## 5) Publish Firestore rules from repo
Rules file location:
- `firestore.rules` (repository root)

If Firebase CLI is configured:
1. `firebase login`
2. `firebase use <project-id>`
3. `firebase deploy --only firestore:rules`

Or copy rules manually in Firebase Console Rules tab and publish.

## 6) Create initial admin account

### 6.1 Compute internal auth email from phone
App login uses phone in UI, but Firebase Auth uses internal email mapping.

Current code mapping format:
- `u_<digits>@dwps.local`

Examples:
- `9876543210` -> normalized `+919876543210` -> `u_919876543210@dwps.local`
- `+919876543210` -> `u_919876543210@dwps.local`

Note:
- Some documentation/examples may use `@dwps.com`.
- This codebase currently uses `@dwps.local` in mapper constants.

### 6.2 Create Firebase Auth user
1. Go to Firebase Authentication -> Users.
2. Add user:
   - Email: mapped internal email
   - Password: your admin password
3. Copy generated UID.

### 6.3 Create Firestore admin profile
Create document:
- Path: `users/{uid}`

Recommended fields:
- `userId`: UID
- `firebaseUid`: UID
- `name`: Admin Name
- `phoneE164`: `+91XXXXXXXXXX`
- `role`: `ADMIN`
- `isActive`: `true`
- `isDeleted`: `false`
- `createdAt`: epoch millis
- `updatedAt`: epoch millis
- `createdByUserId`: UID (or bootstrap value)
- `updatedByUserId`: UID

If your rules rely on auth links, also create:
- `authLinks/{uid}` with active role mapping fields (`appUserId`, `role`, `isActive`, `isDeleted`, `firebaseUid`)

## 7) Run app and login
1. Open project in Android Studio.
2. Sync Gradle.
3. Run app on emulator/device.
4. Use admin phone + password at login screen.

## 8) Common setup checks
- `google-services.json` matches package name.
- Firestore rules are published.
- Admin Auth user exists.
- `users/{uid}` exists and `isActive=true`.
- Role is exactly one of:
  - `ADMIN`
  - `SCHOOL_STAFF`
  - `FIELD_STAFF`
