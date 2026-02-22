# Lead Management

## Project Overview
Lead Management is an Android app for school/field operations:
- Leads (parents) and students
- Follow-ups and reminders
- Field tasks and task status logs
- User management (admin)
- Performance reports
- Export reports as PDF/Excel (CSV) and share
- Online sync with local-first Room storage

Supported roles:
- `ADMIN`
- `SCHOOL_STAFF`
- `FIELD_STAFF`

## Tech Stack
- Android: Java + XML
- Architecture: MVVM + Room + Repository
- Firebase:
  - Firestore
  - Firebase Auth (Email/Password used behind phone+password UI)
- WorkManager: daily follow-up reminders
- Export: PDF + CSV (Excel-compatible) + share intents

## Quick Start
1. Clone this repository.
2. Open in Android Studio.
3. Copy `local.properties.example` to `local.properties` and set your SDK path.
4. Use `app/google-services.json.example` as reference, then add real `app/google-services.json` locally (not included in repo).
5. Complete Firebase setup using `docs/SETUP_FIREBASE.md`.
6. Build and run on emulator/device.

## Important Notes (Public Repo)
- `google-services.json` is intentionally excluded from Git.
- Do not commit keystores, service accounts, or credentials.
- `local.properties` is local-only; use `local.properties.example` as template.
- Phone login uses internal email mapping from phone digits. See `docs/CONFIG.md`.

## Verification
- End-to-end verification steps: `docs/VERIFICATION_GUIDE.md`
- Firebase-specific test flow: `FIREBASE_TEST_PLAN.md`

## Release Notes
- Current release notes and known limitations: `docs/RELEASE_NOTES.md`

## Community
- License: MIT (`LICENSE`)
- Contributing guide: `CONTRIBUTING.md`
- Code of Conduct: `CODE_OF_CONDUCT.md`

## Documentation
- `docs/SETUP_FIREBASE.md`
- `FIREBASE_TEST_PLAN.md`
- `docs/VERIFICATION_GUIDE.md`
- `docs/RELEASE_NOTES.md`
- `docs/CONFIG.md`
- `docs/SECURITY_NOTES.md`
- `docs/TROUBLESHOOTING.md`
