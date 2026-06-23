# Drishva Web

Next.js (App Router) + TypeScript + Tailwind v4 + Framer Motion.

Two surfaces in one app:

- **Marketing** (public, animated) — attract creators; the sample Creator Diagnosis is the hook.
- **App** (authenticated) — onboarding (Google sign-in → questionnaire → ingestion progress) and
  the Creator Diagnosis view. Clean and credible, not flashy. _(Added in feature PRs.)_

## Getting started

```bash
npm install
npm run dev
```

Open http://localhost:3000.

## Notes

- The backend intelligence engine lives in `../engine` (Spring Boot). This app is the frontend +
  thin BFF; it calls the engine's REST API.
- See `../docs/` for product and architecture docs, and `../docs/CREATOR_DIAGNOSIS.md` for the
  spec behind the sample report shown on the landing page.
