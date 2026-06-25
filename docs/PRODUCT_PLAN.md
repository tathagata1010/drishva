# Product Plan

> **Living document.** Vision, target user, the closed loop, roadmap, and open questions. Update as
> the product direction evolves.

---

## 1. Vision

Build a **creator-centric YouTube growth agent** — a "Creator AI OS." It ingests a creator's
channel, builds a per-creator intelligence layer, and runs the **entire content loop**, not just
idea→script.

**Creator-centric, not niche-centric.** We do not build separate "Finance Creator AI" / "Gaming
Creator AI" products. One platform learns each creator's channel, audience, competitors, style, and
performance history. The creator's own data defines their niche.

---

## 2. The moat

Anyone can call an LLM. Our moat is the **accumulated per-creator intelligence**. After ~6 months
the system knows, for a given creator:

- Which title style gets the highest CTR
- Which content style gets the highest retention
- What the audience loves vs. dislikes
- Which competitor is taking their views

That data compounds and becomes **impossible to replicate**. Attribution (proving *why* something
worked, separating signal from confounders) is the **core IP**, not the GPT-wrapping generation.

---

## 3. The closed loop (what we own)

```
Research → Idea → Validation → Script → Storyboard → Thumbnail
   → Publishing → Analytics → Learning → (back to) Next Idea
```

Most tools stop at `Idea → Script`. The loop never ends, and each cycle feeds the Creator Brain.

---

## 4. Target user — **decided**

**Beachhead: creators with 10K–100K subs, ≥1 year of consistent uploads, monetized or business
intent.**

Reasoning:
1. **Moat needs data history.** 100–500 videos + meaningful analytics → real signal on day one.
   Nano/small creators have nothing to learn from.
2. **Right pain, no team.** Below 10K they don't believe they need tooling; above 100K they hire
   editors/researchers and we compete with humans. The 10K–100K creator is solo, serious, drowning.
3. **They pay and don't churn instantly** — channel is a business, $20–100/mo is rational.
4. **Self-serve reachable** — no enterprise sales.
5. **Cleanest evals** — enough videos to actually measure "did our suggested pattern beat baseline?"

The real axis isn't subs — it's **seriousness × data depth**. Subs are the cheapest proxy.

- **Expand up** to 100K–1M after the engine proves out (team/collaboration features).
- **Expand down** later with a lighter, cheaper tier once personalization is strong enough to add
  value on thin data.

### Go-to-market niche — **decided** (architecture horizontal, GTM vertical)

The *platform* stays niche-agnostic. **Go-to-market does not.** Pick **one launch niche** — not
because the product is niche-specific, but because **evaluation is easier**:

- Easier to recruit the first 20 creators
- Easier to compare results across similar channels
- Easier to build benchmarks + evals
- Easier to collect testimonials

Candidate launch niches: **finance** or **tech** creators (high stated-vs-actual gaps, articulate,
active on Twitter/Reddit — good for the shareable "how did you know that?" moment). The platform
remains horizontal underneath; the niche is only a beachhead. **(Final niche: TBD — pick before P0
recruiting.)**

---

## 5. Onboarding (the activation moment) — **decided**

```
Step 1  Sign in with Google + authorize  (youtube.readonly + yt-analytics.readonly)
          → unlocks the moat data. Non-negotiable.

Step 2  Background ingestion (async): channel → videos → analytics → transcripts → comments
          Show progress; don't block the human.

Step 3  Short intent questionnaire (~2 min), runs IN PARALLEL with Step 2:
          • Goal & success definition (subs / watch-time / revenue / leads / brand)
          • Business context (hobby vs personal brand vs product front-end; what they sell)
          • Constraints (solo/team, cadence, budget, on-camera vs faceless)
          • Identity & boundaries (off-limits topics, tone, pivot/rebrand?)
          • Competitor seeds (3–5 channels)
          • Self-assessment (best video & why; biggest struggle)

Step 4  "Creator Brain" first report — combine ingested data + stated intent →
          surprising insight (self-perception vs data gap). ← activation.
```

**API data = what happened. Questionnaire = what they're trying to do. Insight = the gap.** That
gap is impossible to compute from either alone — which is why it feels like magic and is defensible.

---

## 6. Roadmap

> **Full-scope product.** Drishva is built as the **complete** Creator AI OS — the entire loop
> (research → diagnosis → ideas → titles → scripts → storyboards → thumbnails → publishing →
> analytics → learning → autonomy). Nothing below is cut or "out of scope." The phases are a
> **build order**, not a feature reduction: we lay the data + diagnosis foundation first because
> every later capability depends on it, then we layer generation and autonomy on top. We sequence
> to de-risk, not to deprioritize.

### Phase 0 — *Connect → One Report* (foundation + earliest signal)
The single riskiest assumption, validated before the upper layers are stacked on it.
- Google OAuth + authorize
- Async ingestion (channel + videos + core analytics + transcripts)
- Theme/topic taxonomy pipeline
- Intent questionnaire
- **First [Creator Diagnosis](CREATOR_DIAGNOSIS.md)** — the gap report.

**Goal:** get ~20 beachhead creators through this flow and confirm the diagnosis lands. It's the
load-bearing wall — everything above bolts onto it.

### Phase 1 — *Understand → Recommend*
- Everything in Phase 0, hardened
- **Hypothesis Engine** — recommendations framed as bets: claim + confidence + evidence +
  suggested test (see CREATOR_DIAGNOSIS §4). Records predictions for the Feedback Engine.
- **Voice fingerprint** from transcripts (tone, structure, humor placement)
- **Producer interview** (per-idea Q&A; voice-note input) grounding ideation
- Idea + title generation grounded in the creator's own data (cite their data as evidence)

### Phase 2 — *Generate the whole package*
- Script + storyboard engine (in the creator's reverse-engineered voice)
- Thumbnail concept generation
- **Niche outlier detection** (decode 2x–200x videos: hooks, titles, mechanisms)
- Competitor monitoring + competitive positioning
- Comment analysis
- Retention-curve analysis
- Trend detection + trend-matched ideas

### Phase 3 — *Autonomous growth agent + learning loop*
```
Every morning: check trends → check competitors → check my channel →
suggest videos → generate outlines + scripts → generate thumbnails → prepare publishing package
```
- Publishing integration (draft to YouTube)
- Post-publish outcome ingestion → **Feedback Engine** (prediction vs actual → updates
  `creator_facts` confidence + knowledge graph)
- Event-sourced profiles, observability, billing

At this point it's not an "AI tool" — it's a **YouTube growth agent** that runs the whole channel.

> **On script/thumbnail generation:** still built (full scope), but the *moat* remains
> diagnosis-first understanding, not generation. We over-invest in attribution depth and ship
> generation grounded in each creator's data — generation without the gap is commodity; generation
> *driven by* the gap is the product.

---

## 7. Differentiator principle

### 7a. The insight = the gap  *(core principle — the filter for every feature)*

```
Creator Intent  +  Observed Behavior  =  Blind Spot
```

We quantify **what the creator believes vs. what the audience actually rewards**. Anyone can call
YouTube Analytics; anyone can call an LLM; very few systems compute that subtraction. **Every feature
must surface or act on a gap** — if it doesn't, it's noise.

| ❌ No gap (observation) | ✅ Gap-driven (insight) |
|---|---|
| "Generate 20 titles" | "You prefer educational titles; your audience clicks curiosity titles 42% more — here are 5 variants." |
| "Generate a script" | "You believe detail boosts retention; data shows drop-off after 90s of exposition — here's a revised structure." |

### 7b. Cite the data

**Every output cites the creator's own data as evidence.** Not "make a challenge video" but "make
this — your last 3 curiosity-titled videos beat your average CTR by 40%." That's what makes it feel
like a digital twin instead of ChatGPT with a YouTube logo.

### 7c. The product is a loop, not a tool

```
Diagnosis → Hypothesis → Experiment → Measurement → Learning → New Diagnosis
```

That's not an AI writing tool — it's a **creator learning system**. See
[CREATOR_DIAGNOSIS.md](CREATOR_DIAGNOSIS.md).

### 7d. Competitive signal — script-generation agents (e.g. "Nova" on OpenClaw)

A class of open-source agents now automates idea→title→script: niche outlier monitoring, transcript
voice reverse-engineering, a producer-style interview, ranked titles, and an 80%-draft script. They
validate our correlation thesis but optimize the **wrong end** — output volume, not understanding.

**We do not pivot to script generation** (still deprioritized per §6). Two of their ideas do strengthen
our core and are folded into the roadmap:

- **Niche outlier corpus** — the missing *audience-reality* half of our gap thesis. Today the
  diagnosis sees only the creator's own channel; outliers reveal what the algorithm rewards in their
  niche right now. (FEATURES §4, P2.)
- **Transcript voice fingerprint** — populates the already-scaffolded `video_embeddings` and grounds
  authentic-sounding outputs. (FEATURES §1, P1.)

The moat stays the same: **diagnosis-first understanding**, not GPT-wrapped generation.

---

## 8. Success metrics (to refine)

- Activation: % of signups who reach the first Creator Diagnosis
- "Wow" signal: % who rate the first report as surprising/useful
- Retention: weekly active creators after 4 / 8 / 12 weeks
- Value proof: suggested title/idea adoption rate; measured CTR/retention lift vs. baseline

---

## 9. Open questions

- [ ] **Pricing** — deferred (correctly). Don't decide until ~10 creators say *"I'd be upset if
      this disappeared."* Then pricing becomes obvious. Segment 10K–100K; likely $20–100/mo.
- [ ] **Final launch niche** — GTM-vertical decision made; pick finance vs tech before P0 recruiting.
- [x] **Diagnosis defined** — see [CREATOR_DIAGNOSIS.md](CREATOR_DIAGNOSIS.md) (the
      cold-start "wow" is no longer an open question; it's a spec).
- [ ] **Competitor data limits** — public-only stats (no retention/CTR for competitors); how much
      can we infer vs. must caveat?
- [ ] **Attribution rigor** — how to avoid correlation-dressed-as-insight (confounders: topic,
      timing, thumbnail, algorithm). The §4 evidence requirements are the first guardrail.
- [ ] **Transcript availability** — fallback when captions are absent.
- [ ] **Niche outlier sourcing** — how to define a creator's niche corpus and detect outliers
      (2x–200x) from public-only data; cost/quota of monitoring at scale.
