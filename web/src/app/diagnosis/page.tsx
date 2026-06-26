"use client";

import { motion } from "framer-motion";
import { useEffect, useState } from "react";

// Engine origin is env-driven so the same build runs against local + Cloud Run.
const ENGINE_URL = process.env.NEXT_PUBLIC_ENGINE_URL ?? "http://localhost:8080";

/* ──────────────────────────── types ──────────────────────────── */

type Baseline = { avgViews?: number; avgRetentionPct?: number; avgSubsGained?: number };
type Theme = {
  label?: string;
  sampleSize?: number;
  avgViews?: number;
  viewsLiftPct?: number;
  retentionLiftPct?: number;
  subsLiftPct?: number;
};
type VideoSummary = { title?: string; views?: number; retentionPct?: number };
type TitleSignal = {
  pattern?: string;
  withCount?: number;
  withoutCount?: number;
  liftPct?: number;
};
type Evidence = {
  channelTitle?: string;
  totalVideos?: number;
  analyzedVideos?: number;
  thinData?: boolean;
  baseline?: Baseline;
  themes?: Theme[];
  topVideos?: VideoSummary[];
  bottomVideos?: VideoSummary[];
  titleSignals?: TitleSignal[];
};
type Outlier = {
  title?: string;
  channelTitle?: string;
  views?: number;
  outlierRatio?: number;
  source?: string;
};
type NicheEvidence = { sampleSize?: number; medianViews?: number; maxViews?: number; outliers?: Outlier[] };

type Hypothesis = {
  statement?: string;
  confidence?: number;
  evidence?: string[];
  exampleRewrites?: { before?: string; after?: string; rationale?: string }[];
  suggestedTest?: string;
  expectedImpact?: string;
};
type DecodedHook = { hook?: string; exampleTitle?: string; channel?: string; views?: number; whyItWorks?: string };
type Claim = { claim?: string; comparison?: string; sampleSize?: number; example?: string };
type Narrative = {
  headline?: string;
  part1_stated?: string[];
  part2_data?: Claim[];
  nicheReality?: { decodedHooks?: DecodedHook[]; creatorVsNiche?: string; gapsToExploit?: string[] };
  contentInsights?: {
    creatorContentPatterns?: string[];
    nicheContentPatterns?: string[];
    openingHookComparison?: string;
    whatToBorrow?: string[];
  };
  blindSpot?: string;
  blindSpotExplanation?: string;
  hypotheses?: Hypothesis[];
};

type Body = { evidence?: Evidence; nicheEvidence?: NicheEvidence; diagnosis?: Narrative; model?: string };
type Response =
  | { authenticated: false }
  | { authenticated: true; connected: false }
  | { authenticated: true; connected: true; ready: false }
  | { authenticated: true; connected: true; ready: true; version: number; blindSpot: string; generatedAt: string; body: Body };

/* ──────────────────────────── helpers ──────────────────────────── */

const fadeUp = {
  hidden: { opacity: 0, y: 18 },
  visible: (i = 0) => ({
    opacity: 1,
    y: 0,
    transition: { duration: 0.5, delay: i * 0.06, ease: [0.22, 1, 0.36, 1] as const },
  }),
};

function fmt(n?: number) {
  if (n == null || Number.isNaN(n)) return "—";
  if (Math.abs(n) >= 1_000_000) return `${(n / 1_000_000).toFixed(1)}M`;
  if (Math.abs(n) >= 1_000) return `${(n / 1_000).toFixed(1)}K`;
  return `${Math.round(n)}`;
}
function pct(n?: number) {
  if (n == null || Number.isNaN(n)) return "—";
  const r = Math.round(n);
  return `${r > 0 ? "+" : ""}${r}%`;
}

/* ──────────────────────────── page ──────────────────────────── */

export default function DiagnosisDashboard() {
  const [data, setData] = useState<Response | null>(null);
  const [error, setError] = useState(false);

  useEffect(() => {
    let active = true;
    let id: ReturnType<typeof setInterval>;
    const tick = async () => {
      try {
        const res = await fetch(`${ENGINE_URL}/api/diagnosis`, { credentials: "include" });
        const d: Response = await res.json();
        if (!active) return;
        setData(d);
        if ("ready" in d && d.ready) clearInterval(id);
      } catch {
        if (active) setError(true);
      }
    };
    tick();
    id = setInterval(tick, 4000);
    return () => {
      active = false;
      clearInterval(id);
    };
  }, []);

  if (error) return <Centered>We couldn&apos;t reach the engine. Make sure it&apos;s running.</Centered>;
  if (data === null) return <Centered>Loading your dashboard…</Centered>;
  if (!data.authenticated)
    return (
      <Centered>
        You&apos;re not signed in.{" "}
        <a href={`${ENGINE_URL}/oauth2/authorization/google`} className="text-[var(--accent)] underline">
          Connect your channel
        </a>
        .
      </Centered>
    );
  if (!data.connected) return <Centered>Connecting your channel…</Centered>;
  if (!data.ready)
    return (
      <Centered>
        <span className="mr-2 inline-block h-2 w-2 animate-pulse rounded-full bg-[var(--accent-2)]" />
        Analysing your channel and the niche to build your diagnosis…
      </Centered>
    );

  const ev = data.body.evidence ?? {};
  const niche = data.body.nicheEvidence ?? {};
  const d = data.body.diagnosis ?? {};
  const maxThemeLift = Math.max(1, ...(ev.themes ?? []).map((t) => Math.abs(t.viewsLiftPct ?? 0)));
  const maxSignalLift = Math.max(1, ...(ev.titleSignals ?? []).map((t) => Math.abs(t.liftPct ?? 0)));

  return (
    <div className="min-h-screen">
      {/* Top bar */}
      <header className="sticky top-0 z-10 border-b border-[var(--border)] bg-[var(--background)]/80 backdrop-blur">
        <div className="mx-auto flex max-w-6xl items-center justify-between px-6 py-4">
          <div className="flex items-baseline gap-3">
            <span className="text-lg font-semibold tracking-tight">drishva</span>
            <span className="text-sm text-[var(--muted)]">{ev.channelTitle || "Your channel"}</span>
          </div>
          <div className="flex items-center gap-3 text-xs text-[var(--muted)]">
            <span className="rounded-full border border-[var(--border)] px-3 py-1">Diagnosis v{data.version}</span>
            {data.body.model && (
              <span className="hidden rounded-full border border-[var(--border)] px-3 py-1 sm:inline">
                {data.body.model}
              </span>
            )}
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-6xl px-6 pb-28 pt-8">
        {/* KPI row */}
        <motion.div
          variants={fadeUp}
          initial="hidden"
          animate="visible"
          custom={0}
          className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-5"
        >
          <Kpi label="Avg views / video" value={fmt(ev.baseline?.avgViews)} />
          <Kpi label="Avg retention" value={ev.baseline?.avgRetentionPct != null ? `${Math.round(ev.baseline.avgRetentionPct)}%` : "—"} />
          <Kpi label="Avg subs / video" value={fmt(ev.baseline?.avgSubsGained)} />
          <Kpi label="Videos analysed" value={`${ev.analyzedVideos ?? 0}`} sub={ev.totalVideos ? `of ${ev.totalVideos}` : undefined} />
          <Kpi label="Niche median views" value={fmt(niche.medianViews)} sub={niche.sampleSize ? `${niche.sampleSize} tracked` : undefined} accent />
        </motion.div>

        {ev.thinData && (
          <p className="mt-3 text-xs text-[var(--muted)]">
            Based on {ev.analyzedVideos} videos — more uploads will sharpen these correlations.
          </p>
        )}

        {/* Hero: headline + blind spot */}
        <motion.section variants={fadeUp} initial="hidden" animate="visible" custom={1} className="mt-8">
          {d.headline && <h1 className="text-2xl font-semibold leading-tight tracking-tight sm:text-3xl">{d.headline}</h1>}
          <div className="mt-4 rounded-2xl border border-[var(--accent)]/40 bg-[var(--accent)]/10 p-6">
            <p className="mb-2 text-xs font-semibold uppercase tracking-wider text-[var(--accent-2)]">Your biggest blind spot</p>
            <p className="text-xl font-medium leading-snug">{data.blindSpot || d.blindSpot}</p>
            {d.blindSpotExplanation && <p className="mt-3 text-[var(--muted)]">{d.blindSpotExplanation}</p>}
          </div>
        </motion.section>

        {/* Data grid */}
        <div className="mt-8 grid gap-6 lg:grid-cols-2">
          {/* Theme performance */}
          <Panel title="Theme performance" subtitle="views lift vs your channel average" custom={2}>
            <div className="space-y-3">
              {(ev.themes ?? []).map((t, i) => (
                <div key={i} className="grid grid-cols-[7rem_1fr_3.5rem] items-center gap-3">
                  <span className="truncate text-sm" title={t.label}>{t.label}</span>
                  <DivergingBar value={t.viewsLiftPct ?? 0} max={maxThemeLift} />
                  <span className={`text-right text-sm font-medium ${(t.viewsLiftPct ?? 0) >= 0 ? "text-[var(--accent-2)]" : "text-rose-400"}`}>
                    {pct(t.viewsLiftPct)}
                  </span>
                </div>
              ))}
              {(ev.themes ?? []).length === 0 && <Empty>No themes correlated yet.</Empty>}
            </div>
          </Panel>

          {/* Title signals */}
          <Panel title="Title patterns" subtitle="which title styles win you views" custom={3}>
            <div className="space-y-3">
              {(ev.titleSignals ?? []).map((s, i) => (
                <div key={i} className="grid grid-cols-[8rem_1fr_3.5rem] items-center gap-3">
                  <span className="truncate text-sm" title={s.pattern}>{s.pattern}</span>
                  <DivergingBar value={s.liftPct ?? 0} max={maxSignalLift} />
                  <span className={`text-right text-sm font-medium ${(s.liftPct ?? 0) >= 0 ? "text-[var(--accent-2)]" : "text-rose-400"}`}>
                    {pct(s.liftPct)}
                  </span>
                </div>
              ))}
              {(ev.titleSignals ?? []).length === 0 && <Empty>Not enough title variety to compare.</Empty>}
            </div>
          </Panel>

          {/* Top videos */}
          <Panel title="Your best performers" custom={4}>
            <VideoList videos={ev.topVideos} />
          </Panel>

          {/* Bottom videos */}
          <Panel title="Your weakest performers" custom={5}>
            <VideoList videos={ev.bottomVideos} />
          </Panel>
        </div>

        {/* Niche outliers — full width */}
        <Panel title="What's winning in your niche" subtitle={`median ${fmt(niche.medianViews)} views · top ${niche.outliers?.length ?? 0} outliers`} custom={6} className="mt-6">
          <div className="grid gap-3 sm:grid-cols-2">
            {(niche.outliers ?? []).map((o, i) => (
              <div key={i} className="flex items-start gap-3 rounded-xl border border-[var(--border)] bg-[#101015] p-4">
                <span className="mt-0.5 text-sm font-semibold text-[var(--muted)]">#{i + 1}</span>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-medium" title={o.title}>{o.title}</p>
                  <p className="truncate text-xs text-[var(--muted)]">{o.channelTitle}</p>
                  <div className="mt-1 flex items-center gap-2">
                    <span className="text-xs text-[var(--accent-2)]">{fmt(o.views)} views</span>
                    {o.outlierRatio != null && o.outlierRatio >= 1 && (
                      <span className="rounded-full bg-[var(--accent)]/15 px-2 py-0.5 text-[10px] font-semibold text-[var(--accent)]">
                        {o.outlierRatio.toFixed(1)}× median
                      </span>
                    )}
                    {o.source && <span className="text-[10px] uppercase tracking-wider text-[var(--muted)]">{o.source}</span>}
                  </div>
                </div>
              </div>
            ))}
            {(niche.outliers ?? []).length === 0 && <Empty>No niche outliers found.</Empty>}
          </div>
        </Panel>

        {/* Think vs Data */}
        <div className="mt-6 grid gap-6 lg:grid-cols-2">
          <Panel title="What you think you are" custom={7}>
            <ul className="space-y-2">
              {(d.part1_stated ?? []).map((l, i) => (
                <li key={i} className="text-[var(--muted)]">• {l}</li>
              ))}
            </ul>
          </Panel>
          <Panel title="What the data says" custom={8}>
            <ul className="space-y-3">
              {(d.part2_data ?? []).map((c, i) => (
                <li key={i}>
                  <p className="font-medium">{c.claim}</p>
                  {c.comparison && (
                    <p className="text-sm text-[var(--accent-2)]">{c.comparison}{c.sampleSize ? ` · n=${c.sampleSize}` : ""}</p>
                  )}
                  {c.example && <p className="mt-1 text-sm text-[var(--muted)]">{c.example}</p>}
                </li>
              ))}
            </ul>
          </Panel>
        </div>

        {/* Decoded hooks */}
        {d.nicheReality && (
          <Panel title="Decoded niche hooks" subtitle={d.nicheReality.creatorVsNiche} custom={9} className="mt-6">
            <div className="grid gap-3 sm:grid-cols-2">
              {(d.nicheReality.decodedHooks ?? []).map((h, i) => (
                <div key={i} className="rounded-xl border border-[var(--border)] bg-[#101015] p-4">
                  <div className="flex items-baseline justify-between gap-3">
                    <p className="font-medium">{h.hook}</p>
                    {h.views != null && <span className="shrink-0 text-xs text-[var(--accent-2)]">{fmt(h.views)} views</span>}
                  </div>
                  {h.exampleTitle && (
                    <p className="mt-1 text-sm text-[var(--muted)]">“{h.exampleTitle}”{h.channel ? ` — ${h.channel}` : ""}</p>
                  )}
                  {h.whyItWorks && <p className="mt-1 text-sm text-[var(--muted)]">{h.whyItWorks}</p>}
                </div>
              ))}
            </div>
            {(d.nicheReality.gapsToExploit ?? []).length > 0 && (
              <div className="mt-4">
                <p className="mb-2 text-xs font-semibold uppercase tracking-wider text-[var(--muted)]">Gaps to exploit</p>
                <ul className="space-y-1.5">{d.nicheReality.gapsToExploit!.map((g, i) => <li key={i}>• {g}</li>)}</ul>
              </div>
            )}
          </Panel>
        )}

        {/* Content insights */}
        {d.contentInsights && (
          <Panel title="Inside your content vs theirs" subtitle={d.contentInsights.openingHookComparison} custom={10} className="mt-6">
            <div className="grid gap-4 sm:grid-cols-2">
              <MiniList label="Your content" items={d.contentInsights.creatorContentPatterns} />
              <MiniList label="Winning videos" items={d.contentInsights.nicheContentPatterns} accent />
            </div>
            {(d.contentInsights.whatToBorrow ?? []).length > 0 && (
              <div className="mt-4">
                <p className="mb-2 text-xs font-semibold uppercase tracking-wider text-[var(--accent-2)]">What to borrow</p>
                <ul className="space-y-1.5">{d.contentInsights.whatToBorrow!.map((w, i) => <li key={i}>• {w}</li>)}</ul>
              </div>
            )}
          </Panel>
        )}

        {/* The bets */}
        {(d.hypotheses ?? []).length > 0 && (
          <section className="mt-8">
            <h2 className="mb-4 text-lg font-semibold tracking-tight">The bets</h2>
            <div className="grid gap-4 lg:grid-cols-2">
              {d.hypotheses!.map((h, i) => <HypothesisCard key={i} h={h} />)}
            </div>
          </section>
        )}

        <footer className="mt-20 border-t border-[var(--border)] pt-8 text-center text-sm text-[var(--muted)]">
          Drishva · the insight = the gap
        </footer>
      </main>
    </div>
  );
}

/* ──────────────────────────── components ──────────────────────────── */

function Kpi({ label, value, sub, accent }: { label: string; value: string; sub?: string; accent?: boolean }) {
  return (
    <div className={`rounded-2xl border bg-[#101015] p-4 ${accent ? "border-[var(--accent)]/40" : "border-[var(--border)]"}`}>
      <p className="text-[11px] uppercase tracking-wider text-[var(--muted)]">{label}</p>
      <p className={`mt-1 text-2xl font-semibold ${accent ? "text-[var(--accent-2)]" : ""}`}>{value}</p>
      {sub && <p className="text-xs text-[var(--muted)]">{sub}</p>}
    </div>
  );
}

function DivergingBar({ value, max }: { value: number; max: number }) {
  const w = max > 0 ? Math.min(Math.abs(value) / max, 1) * 50 : 0;
  const positive = value >= 0;
  return (
    <div className="relative h-2 w-full rounded-full bg-[var(--border)]/60">
      <div className="absolute left-1/2 top-0 h-full w-px -translate-x-1/2 bg-[var(--border)]" />
      <div
        className={`absolute top-0 h-full rounded-full ${positive ? "bg-[var(--accent-2)]" : "bg-rose-500/80"}`}
        style={positive ? { left: "50%", width: `${w}%` } : { right: "50%", width: `${w}%` }}
      />
    </div>
  );
}

function VideoList({ videos }: { videos?: VideoSummary[] }) {
  if (!videos || videos.length === 0) return <Empty>No videos with analytics yet.</Empty>;
  return (
    <ul className="space-y-2.5">
      {videos.map((v, i) => (
        <li key={i} className="flex items-center justify-between gap-3">
          <span className="min-w-0 flex-1 truncate text-sm" title={v.title}>{v.title}</span>
          <span className="shrink-0 text-sm text-[var(--accent-2)]">{fmt(v.views)}</span>
          {v.retentionPct != null && (
            <span className="shrink-0 text-xs text-[var(--muted)]">{Math.round(v.retentionPct)}% ret</span>
          )}
        </li>
      ))}
    </ul>
  );
}

function HypothesisCard({ h }: { h: Hypothesis }) {
  const c = h.confidence != null ? Math.round(h.confidence * 100) : null;
  return (
    <div className="rounded-2xl border border-[var(--border)] bg-[#101015] p-5">
      <div className="flex items-start justify-between gap-4">
        <p className="font-medium leading-snug">{h.statement}</p>
        {c != null && (
          <div className="shrink-0 text-right">
            <span className="text-lg font-semibold text-[var(--accent-2)]">{c}%</span>
            <p className="text-[10px] uppercase tracking-wider text-[var(--muted)]">confidence</p>
          </div>
        )}
      </div>
      {c != null && (
        <div className="mt-2 h-1.5 w-full overflow-hidden rounded-full bg-[var(--border)]">
          <div className="h-full rounded-full bg-gradient-to-r from-[var(--accent)] to-[var(--accent-2)]" style={{ width: `${c}%` }} />
        </div>
      )}
      {(h.evidence ?? []).length > 0 && (
        <ul className="mt-3 space-y-1 text-sm text-[var(--muted)]">{h.evidence!.map((e, i) => <li key={i}>• {e}</li>)}</ul>
      )}
      {(h.exampleRewrites ?? []).map((r, i) => (
        <div key={i} className="mt-3 rounded-xl border border-[var(--border)] p-3 text-sm">
          <p className="text-[var(--muted)]">Before: {r.before}</p>
          <p className="mt-1"><span className="text-[var(--accent-2)]">After:</span> {r.after}</p>
          {r.rationale && <p className="mt-1 text-xs text-[var(--muted)]">{r.rationale}</p>}
        </div>
      ))}
      {h.suggestedTest && (
        <p className="mt-3 text-sm"><span className="font-medium text-[var(--accent)]">Test:</span> <span className="text-[var(--muted)]">{h.suggestedTest}</span></p>
      )}
      {h.expectedImpact && <p className="mt-1 text-sm text-[var(--muted)]">Expected: {h.expectedImpact}</p>}
    </div>
  );
}

function Panel({
  title,
  subtitle,
  custom,
  className = "",
  children,
}: {
  title: string;
  subtitle?: string;
  custom: number;
  className?: string;
  children: React.ReactNode;
}) {
  return (
    <motion.section
      variants={fadeUp}
      initial="hidden"
      whileInView="visible"
      viewport={{ once: true, margin: "-50px" }}
      custom={custom}
      className={`rounded-2xl border border-[var(--border)] bg-[#0e0e12] p-5 ${className}`}
    >
      <h2 className="text-base font-semibold tracking-tight">{title}</h2>
      {subtitle && <p className="mb-4 mt-0.5 text-xs text-[var(--muted)]">{subtitle}</p>}
      {!subtitle && <div className="mb-4" />}
      {children}
    </motion.section>
  );
}

function MiniList({ label, items, accent }: { label: string; items?: string[]; accent?: boolean }) {
  return (
    <div className="rounded-xl border border-[var(--border)] bg-[#101015] p-4">
      <p className={`mb-2 text-xs font-semibold uppercase tracking-wider ${accent ? "text-[var(--accent-2)]" : "text-[var(--muted)]"}`}>{label}</p>
      <ul className="space-y-1.5 text-sm">{(items ?? []).map((it, i) => <li key={i}>• {it}</li>)}</ul>
    </div>
  );
}

function Empty({ children }: { children: React.ReactNode }) {
  return <p className="text-sm text-[var(--muted)]">{children}</p>;
}

function Centered({ children }: { children: React.ReactNode }) {
  return (
    <main className="mx-auto flex min-h-screen max-w-xl flex-col justify-center px-6 text-center">
      <p className="text-lg text-[var(--muted)]">{children}</p>
    </main>
  );
}
