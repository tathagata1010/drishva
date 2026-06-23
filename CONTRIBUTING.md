# Contributing to Drishva

## Branch → PR → merge (mandatory)

We never commit directly to `main`. Every change follows the same flow:

1. **Branch** off `main` using a typed prefix:
   - `feat/…` new feature · `fix/…` bug fix · `chore/…` tooling/infra · `docs/…` docs
2. **Commit** small, focused changes with clear messages.
3. **Push** the branch and open a **Pull Request**.
4. **CI** must pass (engine build/test + web build).
5. **Merge** the PR (squash) into `main`, then delete the branch.

## Local setup

```bash
# 1. Start infra (Postgres + pgvector, Redis)
docker compose up -d

# 2. Engine (Spring Boot, Java 17)
cd engine
./mvnw spring-boot:run        # http://localhost:8080/api/ping

# 3. Web (Next.js)
cd ../web
npm install
npm run dev                   # http://localhost:3000
```

## Repository layout

```
engine/   Spring Boot intelligence engine (modular monolith)
web/      Next.js marketing + app (BFF)
docs/     Product, architecture, deployment, and the Creator Diagnosis spec
```

## Module seams (engine)

`auth · ingestion · memory · analysis · planning · generation · feedback · workflow · api`

Modules talk through service interfaces and never reach into each other's tables, so any module can
later be extracted into its own service. See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
