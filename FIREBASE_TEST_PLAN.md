# Firebase End-to-End Test Plan (Phone + Password Flow)

This project currently uses phone+password login UI backed by Firebase Auth Email/Password mapping.  
SMS OTP is not required for normal login flow.

Detailed step execution with expected UI outcomes:
- `docs/VERIFICATION_GUIDE.md`

## 1) Firebase setup completed (Firestore + Email/Password Auth)
1. Create/configure Firebase project and Android app with package `com.krishigyan.LeadManagement`.
2. Enable Firestore.
3. Enable Firebase Auth provider: Email/Password.
4. Place `google-services.json` at `app/google-services.json` locally.
5. Publish Firestore rules from repository root: `firestore.rules`.

## 2) Admin bootstrap
1. Build internal auth email from admin phone (see `docs/CONFIG.md`):
   - Current mapping is `u_<digits>@dwps.local` (for example `+919876543210` -> `u_919876543210@dwps.local`).
2. In Firebase Auth, create user with:
   - Email = mapped internal email
   - Password = chosen admin password
3. Copy generated Firebase UID.
4. In Firestore create `users/{uid}` document with:
   - `userId`: same as UID (recommended)
   - `firebaseUid`: UID
   - `name`: admin name
   - `phoneE164`: `+91XXXXXXXXXX`
   - `role`: `ADMIN`
   - `isActive`: `true`
   - `isDeleted`: `false`
   - timestamps: `createdAt`, `updatedAt` (epoch millis)
5. (If your rules/flow uses auth links) create/update `authLinks/{uid}` with active role mapping.

## 3) App login as admin (phone+password UI)
1. Launch app.
2. Enter admin phone and password.
3. Confirm login succeeds and Dashboard opens.
4. If login fails, check `users/{uid}` role/active flags and internal email mapping.

## 4) Admin creates users (Field/School) with password
1. Go to `Users`.
2. Create one `FIELD_STAFF` user and one `SCHOOL_STAFF` user with password.
3. Trigger `Sync Now` from Dashboard/Diagnostics.
4. Verify in Firestore:
   - User docs exist in `users`.
   - Auth records exist in Firebase Auth with mapped internal email.

## 5) New user login (phone+password)
1. On another device/emulator, login with created user phone + password.
2. Confirm role-based visibility is applied:
   - `SCHOOL_STAFF`: no Tasks module.
   - `FIELD_STAFF`: Tasks visible.
   - `ADMIN`: Users/Performance/Diagnostics visible.
3. Confirm disabled users cannot login.

## 6) Leads verification
1. Create lead (parent) with student rows.
2. Edit lead and verify parent phone remains immutable in edit mode.
3. Add/remove students and save.
4. Add follow-up from lead detail dialog.
5. Verify local list/tabs update.

## 7) Tasks verification (Field role)
1. Login as `FIELD_STAFF`.
2. Start assigned task.
3. Complete/Done task and verify status history is created.
4. Verify task logs include timestamp and location data.
5. Confirm fallback location (`0.0`/missing permission) is handled and still logs status change.

## 8) Performance verification (Admin)
1. Login as `ADMIN`.
2. Open Performance.
3. Apply filters and verify KPIs/staff breakdown populate.
4. Open drill-down leads and verify list matches selected metric/filter.

## 9) Export verification
1. Open Leads screen and apply tab/filter/search.
2. Tap export action and choose PDF and Excel (CSV) in separate runs.
3. Verify report generation completes.
4. Verify Report Viewer opens and shows metadata.
5. Verify `Open` and `Share` actions work (WhatsApp/Email available in chooser).

## 10) Sync verification
1. Create/edit data while online and offline.
2. Tap `Sync Now`.
3. Verify Firestore docs update for users/leads/students/followups/tasks/taskStatusLogs.
4. Verify app continues incremental sync using stored sync cursor (`lastServerSyncAt`).

## 11) Notifications verification
1. On Android 13+, grant notification permission when prompted.
2. Confirm daily follow-up reminder scheduling is enabled for eligible roles.
3. Verify notification appears at scheduled time (or via forced test path).
4. Deny permission and confirm app shows permission/settings guidance and reminder stops.

## Expected Firestore collections
- `users`
- `leads`
- `students`
- `followups`
- `tasks`
- `taskStatusLogs`
- `authLinks` (if used in your deployment)
- export logs collection (if your deployment adds one)

For troubleshooting by symptom, use:
- `docs/TROUBLESHOOTING.md`
