# Troubleshooting

## 1) `PERMISSION_DENIED` on users query
Symptoms:
- Login/profile lookup fails
- Users list fails for non-admin

Checks:
1. Verify Firestore rules are published from `firestore.rules`.
2. Verify `users/{uid}` exists for current Firebase UID.
3. Verify user role and active flags:
   - `role` is valid
   - `isActive=true`
   - `isDeleted!=true`
4. If auth links are used, verify `authLinks/{uid}` is valid and active.

## 2) “Ask admin to create account”
Symptoms:
- Login accepted at Auth layer but app blocks account access

Checks:
1. Ensure Firestore `users/{uid}` exists.
2. Ensure role is set and account is active (`isActive=true`).
3. Ensure account is not soft deleted (`isDeleted=false`).

## 3) Login fails (phone+password)
Common causes:
- Wrong password
- Wrong phone normalization
- Internal email mapping mismatch

Checks:
1. Confirm phone normalization to E.164 (`+91XXXXXXXXXX` for India inputs).
2. Confirm Firebase Auth user email matches mapping from phone.
3. Confirm app mapping constants match your setup:
   - `PhoneEmailMapper.DEFAULT_CC`
   - `PhoneUtils.DEFAULT_COUNTRY_CODE`
4. If migrating old users, verify fallback/legacy mapping records.

## 4) Sync issues
Symptoms:
- `Sync Now` fails or data not visible across devices

Checks:
1. Confirm network connectivity.
2. Confirm Firestore rules allow your role access.
3. Verify user role scoping (field users only see scoped data).
4. Review incremental sync cursor behavior (`lastServerSyncAt`).
5. Run Diagnostics screen checks as admin.

## 5) Export share/open fails
Symptoms:
- No app appears in chooser
- Open/share action errors

Checks:
1. Ensure exported file exists in cache `exports/`.
2. Verify FileProvider config:
   - Manifest provider entry
   - `res/xml/file_paths.xml` includes `<cache-path path="exports/" />`
3. Verify URI permission flag is set in intents.
4. Install a compatible app for PDF/CSV (Drive/Docs/Excel/Email/etc.).

## 6) Notifications not firing
Symptoms:
- No daily follow-up reminder shown

Checks:
1. On Android 13+, grant notification permission.
2. Ensure reminder-eligible role is logged in.
3. Check battery optimization/background restrictions.
4. Re-open app and trigger scheduler path again.
5. Confirm reminder channel is enabled in system notification settings.

