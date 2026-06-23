# Creator Diagnosis — Specification

> **Living document. This is the heart of the product.** *(Renamed from "First Insight Report" — we
> call it a **Diagnosis** because we diagnose `Creator Intent` vs `Audience Reality`.)*
> Everything in V0 exists to produce this one artifact. If creators don't find the Diagnosis
> genuinely valuable, the rest of the roadmap does not matter.

---

## 0. Core product principle

```
The insight = the gap.

   Creator Intent  (what they believe / are trying to do)
 + Observed Behavior (what the audience actually rewards)
 = Blind Spot       (the quantified gap)
```

**This is the filter for every feature we will ever build.** A feature that doesn't surface or act
on a gap is noise.

| ❌ No gap (observation) | ✅ Gap-driven (insight) |
|---|---|
| "Generate 20 titles" | "You prefer educational titles; your audience clicks curiosity titles **42% more** — here are 5 curiosity variants." |
| "Generate a script" | "You believe detailed explanations boost retention; data shows retention drops after **90s of exposition** — here's a revised structure." |
| "Your average CTR is 5.4%" | "You think you're a finance educator; your audience behaves like you're a **career-growth** creator." |

Why it's hard to copy: anyone can call YouTube Analytics, anyone can call an LLM — but very few
systems quantify **what the creator believes vs. what the audience rewards**. That subtraction is
the moat.

---

## 1. Why "Diagnosis" — the metaphor that makes the product coherent

A medical diagnosis is: **Observation → Evidence → Hypothesis → Treatment.** That maps exactly onto
this artifact, and onto the product loop:

```
   Observation     →  Part 1 (what you think you are) + Part 2 (what the data says)
   Evidence        →  §5 evidence requirements (with counterfactuals)
   Hypothesis      →  §3 hypothesis frame (the bet)
   Treatment       →  the suggested test / experiment

The loop:
   Diagnosis → Hypothesis → Experiment → Measurement → Learning → New Diagnosis
```

That's not an AI writing tool. **That's a creator learning system.**

---

## 2. The bar

The Diagnosis must make the creator think:

> **"How did you know that?"** — and often, first, **"No, that's wrong…"** then, after the
> evidence, **"…damn, maybe that's true."**

It must **not** read like analytics:

```
❌  "Your average CTR is 5.4%."   ❌  "Your audience likes videos."   ❌  50 charts.
```

**One insight. Not fifty charts.** The whole artifact delivers a single, surprising, defensible
realization.

---

## 3. Structure (exactly three parts + a hypothesis)

### Part 1 — What you think you are  *(Observation: stated)*
From the **onboarding questionnaire** (stated intent).

```
You believe:
 • Your audience comes for investing advice
 • Your goal is subscriber growth
 • Your best video was "How to Pick Stocks"
```

### Part 2 — What the data says  *(Observation: measured)*
From **ingested channel + analytics**. Every line is a claim backed by evidence (§5).

```
The data shows:
 • Career-growth content outperforms investing content by 32% (avg views)
 • Personal-story videos retain viewers 18% longer
 • Upload frequency has little measurable impact on your growth
```

### Part 3 — Biggest blind spot  *(the payload)*
A **single statement** — the quantified gap between Part 1 and Part 2.

```
You think you're a finance educator.
Your audience behaves as if you're a career-growth creator.
Your top 5 videos are career-psychology videos disguised as finance videos.
```

### Hypothesis (the treatment)
See §4.

---

## 4. The Hypothesis frame (recommendations as bets)

Creators think in **bets, not recommendations**. Never output "make this video." Output a
falsifiable hypothesis with confidence, evidence, **counterfactuals**, and a test.

```
Hypothesis:
   Videos about salary progression outperform investing tutorials for your channel.

Confidence:
   78%

Evidence:
   • 4 of your top 5 videos are career-themed
   • +18% retention vs. your investing videos
   • Higher subscriber conversion per view

Alternative explanations considered:   ← NEW (§5d)
   • Career videos were newer            → adjusted for publish date
   • Career videos had stronger thumbnails → effect persists within same-thumbnail cohort
   • Career videos were externally promoted → traffic-source check: mostly organic
   Result: claim remains significant after adjustment.

Suggested test (treatment):
   Publish one salary-growth video this month. We'll score it against your baseline.
```

Every hypothesis is a **recorded prediction** the Feedback Engine later scores (ARCHITECTURE §10).

---

## 5. Evidence requirements (non-negotiable — think like an analyst)

**Every claim in Part 2 and Part 3 must carry evidence.** No unsupported assertions.

| Element | Requirement |
|---|---|
| a. Metric basis | Each claim cites a concrete metric (views, retention %, CTR, subs, traffic source) |
| b. Comparison | Claims are comparative ("X outperforms Y by N%"), not absolute ("CTR is 5.4%") |
| c. Sample | Note how many videos/data points back the claim; suppress claims below a minimum sample |
| **d. Counterfactuals** | **List the alternative explanations / confounders considered (recency, thumbnail strength, external promotion, topic, timing) and whether the claim survives adjustment.** |
| e. Confidence | Each hypothesis gets a confidence score from sample size + effect size **after** counterfactual adjustment |
| f. Provenance | Trace each claim to the `creator_facts` row(s) and source job that produced it |
| g. Honesty | If data is thin or a confounder can't be ruled out, **say so** rather than overclaim |

A claim that cannot meet these is **dropped**, not softened. The moment creators start paying they
will challenge the insights — the system must already have done the adversarial thinking.

---

## 6. The real V0 engineering challenge: topic/theme classification

> **This — not the LLM — is where most V0 engineering effort goes.** Most teams underestimate it.

The blind-spot engine is only as good as its ability to say *what a video is actually about*.
Without a reliable **taxonomy pipeline**, the gap analysis collapses.

```
"Why Your First Promotion Doesn't Matter"
   → Career · Salary Growth · Work Psychology · Self Improvement

"How I Built ₹20 Lakhs By 25"
   → Investing · Personal Story · Career · Wealth Psychology
```

Then a theme like **Career** can be correlated against **CTR / retention / subscribers** across the
channel — which is what produces "career outperforms investing by 32%."

Pipeline requirements:
- Consistent, multi-label theme tagging per video (title + description + transcript signals).
- Stable taxonomy (themes mean the same thing across videos) so correlations are valid.
- Confidence per tag; low-confidence tags don't feed correlations.
- Themes stored as `creator_facts` / knowledge-graph nodes (`Topic`) linked to `Video`.

**If topic classification is weak, every downstream insight is weak.** Budget accordingly.

---

## 7. Inputs

| Input | Source | Used for |
|---|---|---|
| Stated intent | Onboarding questionnaire | Part 1 |
| Channel + video metadata | YouTube Data API | Part 2 |
| Per-video analytics (views, CTR, retention, traffic, subs) | YouTube Analytics API (OAuth) | Part 2, Part 3, confidence |
| Transcripts | Captions API (ASR fallback TBD) | topic classification (§6) |
| Inferred themes | Taxonomy pipeline (§6) | correlations behind every claim |
| `creator_facts` | `[memory]` module | every backed claim |

---

## 8. The Diagnosis is a permanent, versioned artifact

Each Diagnosis is **stored**, not ephemeral — this is the bridge into the Feedback Engine and shows
the creator the system **learns over time**.

```
Diagnosis #1   generated 2026-07-15
  Blind spot:  Audience sees you as a career creator, not a finance educator
  Confidence:  78%
  Evidence:    … (with counterfactuals)
  Hypotheses:  [H1: salary content outperforms investing]   status: PROPOSED

… six months later …

Diagnosis #7   generated 2027-01-20
  H1 status:   VALIDATED  →  career videos +41% CTR, +23% retention since the test
  New blind spot: …
```

Data: a `diagnoses` table (versioned per creator) + linkage to `predictions` (§ARCHITECTURE 10).
The creator watches predictions get confirmed/refuted → trust compounds → moat compounds.

---

## 9. Cold-start (must work with zero feedback history)

The Diagnosis runs on **day one**, before any prediction-vs-reality loop exists. It relies entirely
on the creator's **existing history** (past videos + analytics), not on our accumulated learning.
This is why the 10K–100K beachhead matters: 100–500 videos give enough signal for a real Part 2
immediately. On thin channels it must **degrade gracefully** (strongest supportable observation +
what more data would reveal) rather than fabricate.

---

## 10. What the Diagnosis is NOT (anti-scope)

- ❌ A dashboard / grid of charts.   ❌ A list of 20 tips.
- ❌ Generic best-practices ("post consistently").   ❌ Anything not backed by *this* creator's data.
- ❌ Multiple insights competing for attention — surface **one** blind spot.

---

## 11. Acceptance criteria (the V0 build target)

The Diagnosis is "done enough to test" when:

- [ ] It produces Parts 1–3 + ≥1 hypothesis from a real connected channel.
- [ ] Part 3 is a single, specific, surprising statement (not generic).
- [ ] Every Part 2 / Part 3 claim passes the §5 evidence checklist, **including counterfactuals**.
- [ ] Topic classification (§6) is reliable enough that theme→metric correlations are trustworthy.
- [ ] It degrades gracefully on thin channels instead of overclaiming.
- [ ] Each Diagnosis is stored as a versioned artifact (§8).

### The two validation metrics (V0 gate)
1. **Value:** ~20 beachhead-niche creators run through it — *"I'd be upset if this disappeared."*
2. **Tension (brutal metric):** **Did the creator initially _disagree_, then concede to the
   evidence?** If every creator instantly agrees with every report, we're generating
   *observations, not insights*. Productive pushback → conviction is the signal we want.

---

## 12. Worked example (target quality)

```
─────────────────────────────────────────────
WHAT YOU THINK YOU ARE
  • You said your audience comes for investing advice
  • You said your goal is subscriber growth
  • You said your best video was "How to Pick Stocks in 2025"

WHAT THE DATA SAYS
  • Your career-growth videos average 32% more views than your investing videos (n=41)
  • Personal-story framing retains viewers 18% longer (n=12 vs n=15)
  • "How to Pick Stocks" is #11 by retention, not #1 — you ranked it on view count

YOUR BIGGEST BLIND SPOT
  You think you're a finance educator.
  Your audience behaves as if you're a career-growth creator.
  Your top performers are career-psychology videos wearing a finance thumbnail.

HYPOTHESIS TO TEST  (confidence 78%)
  Salary-progression content will outperform investing tutorials on your channel.
  Evidence: 4 of top 5 videos career-themed · +18% retention · higher sub conversion.
  Considered & adjusted for: recency, thumbnail strength, external promotion — claim holds.
  Treatment: publish one salary-growth video this month; we'll score it vs. your baseline.
─────────────────────────────────────────────
```
