# Verification Guide

Use this guide after completing:
- `docs/SETUP_FIREBASE.md`
- `SETUP_CHECKLIST.md`

## Preconditions
1. Firebase project is configured.
2. `app/google-services.json` is present locally.
3. Firestore rules are published from `firestore.rules`.
4. Initial admin auth user + `users/{uid}` admin profile exist.
5. At least two test devices/emulators are available (recommended).

## A) Admin login
1. Launch app.
2. Enter admin phone and password.
3. Tap login.

Expected result:
- Dashboard opens successfully.
- Admin modules are visible, including `Users`, `Performance`, `Diagnostics`.

If it fails:
- `PERMISSION_DENIED`: [Troubleshooting 1](./TROUBLESHOOTING.md#1-permission_denied-on-users-query)
- Ask admin error: [Troubleshooting 2](./TROUBLESHOOTING.md#2-ask-admin-to-create-account)
- Invalid login: [Troubleshooting 3](./TROUBLESHOOTING.md#3-login-fails-phonepassword)

## B) Create School Staff + Field Staff users
1. Open `Users` as admin.
2. Create one `SCHOOL_STAFF` user (active) with password.
3. Create one `FIELD_STAFF` user (active) with password.
4. Tap `Sync Now`.

Expected result:
- Both users appear in users list.
- Firestore `users` collection has both user documents.
- Firebase Auth contains mapped internal email users.

## C) Login as School Staff (new emulator/device)
1. On second emulator/device, login with school staff phone + password.
2. Open navigation drawer.

Expected result:
- Login succeeds.
- `Tasks` module is hidden.
- `Users` and `Performance` remain admin-only and are not shown.

If it fails:
- [Troubleshooting 3](./TROUBLESHOOTING.md#3-login-fails-phonepassword)

## D) Create lead + follow-up (School Staff)
1. Open `Leads`.
2. Create a lead with parent details and at least one student.
3. Open lead detail.
4. Add follow-up from follow-up dialog.

Expected result:
- Lead appears in list immediately.
- Follow-up appears in lead timeline/history.
- Parent phone remains immutable when editing existing lead.

## E) Login as Field Staff
1. Login with field staff phone + password.
2. Open navigation drawer.

Expected result:
- `Tasks` module is visible.
- Role-scoped data behavior is applied for field user.

## F) Start task + create leads under active task
1. Ensure a task is assigned to field user (create/assign from admin if needed).
2. Field user opens task and taps `Start`.
3. While task is active, create lead(s).
4. Stop/complete/done task.

Expected result:
- Task status updates are reflected.
- Task status history logs include time and location.
- Location fallback values (including `0.0`) are accepted when permission/location is unavailable.

## G) Export PDF + Excel(CSV) + open viewer + share
1. In `Leads`, apply tab/filter/search.
2. Tap export action.
3. Export once as `PDF`, once as `Excel` (CSV).
4. In Report Viewer, tap `Open`.
5. Tap `Share` and choose WhatsApp/Email app.

Expected result:
- Files are generated in cache exports path.
- Report Viewer opens with file details.
- Open and share intent flows work.

If it fails:
- [Troubleshooting 5](./TROUBLESHOOTING.md#5-export-shareopen-fails)

## H) Sync now + verify Firestore collections updated
1. Create/update data in app (users/leads/followups/tasks).
2. Tap `Sync Now` from Dashboard or Diagnostics.
3. Verify updated docs in Firestore.

Expected result:
- Firestore data updates for relevant collections.
- App continues incremental sync correctly.

Expected collections:
- `users`
- `leads`
- `students`
- `followups`
- `tasks`
- `taskStatusLogs`
- `authLinks` (if used)

If it fails:
- [Troubleshooting 4](./TROUBLESHOOTING.md#4-sync-issues)

## I) Notifications (permission + daily reminder)
1. On Android 13+, allow notifications when prompted.
2. Confirm reminder scheduling is enabled.
3. Keep app/background policy permissive for test device.
4. Validate reminder trigger (scheduled or forced test path).

Expected result:
- Reminder channel exists and notification is delivered.
- If permission denied, app prompts settings guidance and reminder is not scheduled.

If it fails:
- [Troubleshooting 6](./TROUBLESHOOTING.md#6-notifications-not-firing)

