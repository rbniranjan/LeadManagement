# Security Notes

## Never commit secrets
Do not commit:
- `google-services.json`
- keystores (`.jks`, `.keystore`)
- private keys/certs (`.p12`, `.pem`, `.key`)
- service account credentials
- local machine config (`local.properties`)

The repository is configured to ignore these files by default.

## Firebase credentials policy
- Use local-only `app/google-services.json`.
- Keep CI/CD secrets in secret managers, not in Git.
- Rotate compromised credentials immediately.

## Firestore rules overview
Rules are in:
- `firestore.rules`

Design follows least privilege:
- Access requires authenticated user.
- Access is role-aware (`ADMIN`, `SCHOOL_STAFF`, `FIELD_STAFF`).
- Sensitive collection operations are constrained by role and ownership checks.
- Admin-only sections include user management and broad listing operations.

Always publish updated rules before production rollout.

## Role-based access summary
- `ADMIN`: full operational access.
- `SCHOOL_STAFF`: no Tasks module, limited to school-scoped operations.
- `FIELD_STAFF`: field-scoped tasks and own data scope.

UI visibility and backend rules should both be enforced.

## Password handling model
- User passwords are managed by Firebase Auth.
- Passwords are **not** stored in Firestore user documents.
- App uses phone+password UI but resolves to internal Firebase Auth email mapping.

This keeps credential verification inside Firebase Auth security boundary.

