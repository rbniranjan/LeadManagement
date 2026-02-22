# Contributing

Thanks for contributing to Lead Management.

## Setup
1. Follow project setup in `README.md`.
2. Complete local environment checklist in `SETUP_CHECKLIST.md`.

## Branching
- Do not work directly on `main`.
- Create a feature branch for each change.
- Suggested naming:
  - `feature/<short-topic>`
  - `fix/<short-topic>`
  - `docs/<short-topic>`

## Commit Messages
- Keep commit messages clear and scoped.
- Suggested format:
  - `<type>: <short description>`
- Example types:
  - `feat`, `fix`, `docs`, `refactor`, `test`, `chore`
- Example:
  - `fix: correct leads class filter behavior`

## Pull Request Checklist
- [ ] Build passes locally.
- [ ] No secrets committed (`google-services.json` must remain excluded).
- [ ] UI changes use existing common components/styles.
- [ ] Java + XML stack only (no Kotlin, no Compose).
- [ ] Relevant docs are updated if behavior changed.

## Verification
- Run verification steps from `docs/VERIFICATION_GUIDE.md`.

