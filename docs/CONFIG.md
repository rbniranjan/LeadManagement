# Configuration Notes

## Phone normalization rules
Phone input is normalized to E.164-style values for login/sync consistency.

Current behavior:
- 10-digit Indian mobile numbers are supported.
- Default country code is India (`+91`).
- Values are sanitized (spaces/symbols removed) and normalized.

Key classes:
- `app/src/main/java/com/krishigyan/LeadManagement/utils/PhoneUtils.java`
- `app/src/main/java/com/krishigyan/LeadManagement/utils/PhoneEmailMapper.java`

Relevant constants:
- `PhoneUtils.DEFAULT_COUNTRY_CODE` (currently `+91`)
- `PhoneEmailMapper.DEFAULT_CC` (currently `91`)

If you need a different default country:
1. Update both constants.
2. Re-test login mapping and user provisioning.

## Internal email mapping (hidden from UI)
UI login is phone + password, but Firebase Auth email is generated internally.

Format:
- `u_<digitsKey>@dwps.local`

Examples:
- `9876543210` -> `u_919876543210@dwps.local`
- `+919876543210` -> `u_919876543210@dwps.local`

Notes:
- Email is not shown to end users.
- Login code tries compatible variants to support legacy/canonical records.

## Role-based UI behavior
Roles:
- `ADMIN`
- `SCHOOL_STAFF`
- `FIELD_STAFF`

Behavior summary:
- Tasks module: visible to `ADMIN` and `FIELD_STAFF`; hidden for `SCHOOL_STAFF`.
- Users module: admin-only.
- Performance module: admin-only.
- Diagnostics module: admin-only.

Role checks are implemented in:
- `app/src/main/java/com/krishigyan/LeadManagement/MainActivity.java`
- `app/src/main/java/com/krishigyan/LeadManagement/utils/UserRoles.java`

## Export formats
Leads export supports:
- PDF report
- CSV (Excel-compatible)

Flow:
- Generate in app cache (`cache/exports`)
- Preview in report viewer
- Open/share via Android intents

