# Deployment — SaaS on Google Cloud from Day 1

> **Living document.** How and where we deploy so the product is a real, public SaaS website from
> day one.

---

## TL;DR — why Google Cloud

You're going to need a **Google Cloud project anyway** — the YouTube Data API, YouTube Analytics
API, and the OAuth **consent screen** all live in Google Cloud Console. Co-locating hosting there
means one project, one IAM model, one billing account, secrets next to the services that use them.

So: **the whole SaaS runs on Google Cloud.** It's a normal public website with your own domain and
automatic HTTPS — "in Google" the way you meant it.

---

## 1. Topology (Phase 1 — MVP)

```
                        yourdomain.com
                              │  (DNS — any registrar; Cloudflare or Google)
                              ▼
                ┌─────────────────────────────┐
                │   Cloud Run: web (Next.js)  │  public, autoscaling, scale-to-zero
                │   frontend + thin BFF       │
                └──────────────┬──────────────┘
                               │  internal HTTPS (service-to-service auth)
                ┌──────────────▼──────────────┐
                │ Cloud Run: engine (Spring)  │  intelligence + ingestion + jobs
                │ min-instances ≥ 1 (workers) │
                └──────┬───────────────┬──────┘
          ┌────────────▼───┐   ┌───────▼────────┐   ┌──────────────────┐
          │ Cloud SQL      │   │  Memorystore   │   │ Secret Manager   │
          │ Postgres +     │   │  (Redis)       │   │ OAuth secret,    │
          │ pgvector       │   │  queue/cache   │   │ LLM keys         │
          └────────────────┘   └────────────────┘   └──────────────────┘
                    │
          ┌─────────▼─────────┐
          │ Cloud Storage     │  thumbnails / generated assets (later)
          └───────────────────┘
```

### Service mapping

| Concern | GCP service | Why |
|---|---|---|
| Next.js web + BFF | **Cloud Run** | Container, autoscaling, scale-to-zero, custom domain + auto TLS |
| Spring engine | **Cloud Run** (min-instances ≥ 1) | Same simplicity; keep ≥1 warm so background workers run |
| Postgres + pgvector | **Cloud SQL for PostgreSQL** | Managed; pgvector supported |
| Redis (queue/cache) | **Memorystore for Redis** | Managed; or **Upstash** if cheaper at low scale |
| Secrets | **Secret Manager** | OAuth client secret, LLM keys — never in repo |
| Object storage | **Cloud Storage** | Thumbnails / assets (V2+) |
| Container images | **Artifact Registry** | Build target for both services |
| DNS / domain | Any registrar (**Cloudflare** recommended) | Cloudflare also gives CDN + WAF |

> **Cost note:** Cloud Run scales to zero (web), but the engine needs `min-instances ≥ 1` so
> scheduled jobs and queue workers keep running. Budget for one always-on small instance + Cloud
> SQL (smallest tier) + Memorystore (smallest tier). All comfortably small at MVP.

---

## 2. Domain & HTTPS

1. Buy a domain (any registrar). Cloudflare recommended for DNS + free CDN/WAF.
2. **Cloud Run custom domain mapping** (or a Google Cloud Load Balancer in front) → automatic
   managed TLS certificate. No manual cert handling.
3. `app.yourdomain.com` → web service. Marketing site can be the same Next.js app or a separate
   static page.

---

## 3. OAuth / Google APIs setup (must-do, gated)

1. Create the **GCP project**.
2. Enable **YouTube Data API v3** and **YouTube Analytics API**.
3. Configure the **OAuth consent screen**:
   - Scopes: `youtube.readonly`, `yt-analytics.readonly` (defer `yt-analytics-monetary.readonly`).
   - **Verification:** these are sensitive/restricted scopes → Google app verification is required
     before you can serve >100 users. **Start this early — it can take weeks.** Until verified,
     use a test-user allowlist (fine for MVP onboarding of friendly creators).
4. Create OAuth **client credentials**; store the secret in **Secret Manager**.
5. Set authorized redirect URIs to your deployed web domain.

> ⚠️ The scope-verification lead time is the single biggest external dependency. Begin it as soon
> as the consent screen + a privacy policy URL exist.

---

## 4. Environments

| Env | Purpose | Notes |
|---|---|---|
| **local** | dev | Docker Compose: Postgres+pgvector, Redis; both apps run locally |
| **staging** | pre-prod | separate Cloud Run services + Cloud SQL (small); test-user OAuth |
| **production** | live SaaS | verified OAuth app, real domain |

---

## 5. CI/CD

- **GitHub Actions** → build container images → push to **Artifact Registry** → deploy to
  **Cloud Run** (`gcloud run deploy`).
- Separate pipelines (or one matrixed) for `web` and `engine`.
- DB migrations (Flyway/Liquibase for Spring) run on deploy.
- Secrets injected from Secret Manager at runtime (never baked into images).

---

## 6. Day-1 checklist

- [ ] Create GCP project + enable billing
- [ ] Enable YouTube Data + Analytics APIs
- [ ] Configure OAuth consent screen + **start verification**
- [ ] Create OAuth client credentials → Secret Manager
- [ ] Provision Cloud SQL (Postgres + pgvector) + Memorystore (Redis)
- [ ] Artifact Registry repo
- [ ] Deploy empty `web` + `engine` shells to Cloud Run (get the pipeline green before features)
- [ ] Map custom domain + TLS
- [ ] GitHub Actions deploy pipelines

> **Principle:** deploy the empty shells to production on day one. Get the pipeline green before
> building features, so "live in production" is never a big-bang event.

---

## 7. Alternatives considered (not chosen for MVP)

| Option | Verdict |
|---|---|
| Vercel for Next.js | Great DX, but serverless execution limits fight long ingestion jobs; and we'd split hosting away from the GCP project that already holds the YouTube APIs. Keep web on Cloud Run for co-location. |
| Kubernetes (GKE) | Overkill at MVP. Cloud Run until scale forces it. |
| Neon / Supabase Postgres | Viable, cheaper at tiny scale; trade-off is leaving the GCP perimeter. Cloud SQL keeps everything in one project. |
