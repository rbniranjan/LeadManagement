# Release Notes

## Current Version

### Features
- Phone + password login UI backed by Firebase Auth Email/Password (internal phone-to-email mapping)
- Leads management (parent + students)
- Follow-up creation and history
- Tasks with start/complete/done flow
- Task status logs with timestamp and location metadata
- Users management (admin scope)
- Performance reporting (admin scope)
- Leads export:
  - PDF
  - Excel-compatible CSV
- Report preview + share intents (WhatsApp/Email/other apps)
- Firestore sync (upload/download)
- Daily follow-up reminder notifications

### Known Limitations
- “Excel” export currently uses CSV format unless XLSX support is added later.
- Task/location logs may contain `0.0` coordinates on emulator or when permission/location is unavailable.
- Reminder/background reliability depends on device battery optimization and OEM restrictions.

