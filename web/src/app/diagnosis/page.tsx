"use client";

import { animate, motion } from "framer-motion";
import { useEffect, useRef, useState } from "react";
import {
  Bar,
  BarChart,
  Cell,
  PolarAngleAxis,
  RadialBar,
  RadialBarChart,
  ReferenceLine,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";

// Engine origin is env-driven so the same build runs against local + Cloud Run.
const ENGINE_URL = process.env.NEXT_PUBLIC_ENGINE_URL ?? "http://localhost:8080";

const C = {
  accent: "#6d5efc",
  accent2: "#00d3a7",
  rose: "#fb7185",
  muted: "#9a9aa2",
  border: "#26262f",
  card: "#0e0e12",
};

/* ──────────────────────────── types ──────────────────────────── */

type Baseline = { avgViews?: number; avgRetentionPct?: number; avgSubsGained?: number };
type Theme = { label?: string; sampleSize?: number; viewsLiftPct?: number; retentionLiftPct?: number };
type VideoSummary = { title?: string; views?: number; retentionPct?: number };
type TitleSignal = { pattern?: string; liftPct?: number };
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
type Outlier = { title?: string; channelTitle?: string; views?: number; outlierRatio?: number; source?: string };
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

const ease = [0.22, 1, 0.36, 1] as const;
const fadeUp = {
  hidden: { opacity: 0, y: 22 },
  visible: (i = 0) => ({ opacity: 1, y: 0, transition: { duration: 0.55, delay: i * 0.07, ease } }),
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

/** Animated count-up that formats with fmt(). */
function useCountUp(target?: number) {
  const [val, setVal] = useState(0);
  useEffect(() => {
    if (target == null || Number.isNaN(target)) return;
    const controls = animate(0, target, { duration: 1.1, ease: "easeOut", onUpdate: (v) => setVal(v) });
    return () => controls.stop();
  }, [target]);
  return val;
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
  if (!data.ready) return <Loading />;

  const rawBody = data.body as unknown;
  const body: Body = typeof rawBody === "string" ? (JSON.parse(rawBody) as Body) : ((rawBody as Body) ?? {});
  const ev = body.evidence ?? {};
  const niche = body.nicheEvidence ?? {};
  const d = body.diagnosis ?? {};

  return (
    <div className="relative min-h-screen overflow-hidden">
      {/* ambient glow */}
      <div className="pointer-events-none absolute -top-40 left-1/2 h-96 w-[60rem] -translate-x-1/2 rounded-full bg-[var(--accent)]/20 blur-[120px]" />

      {/* header */}
      <header className="sticky top-0 z-20 border-b border-[var(--border)] bg-[var(--background)]/70 backdrop-blur-xl">
        <div className="mx-auto flex max-w-6xl items-center justify-between px-6 py-4">
          <div className="flex items-baseline gap-3">
            <span className="text-lg font-semibold tracking-tight">drishva</span>
            <span className="text-sm text-[var(--muted)]">{ev.channelTitle || "Your channel"}</span>
          </div>
          <div className="flex items-center gap-2 text-xs text-[var(--muted)]">
            <span className="rounded-full border border-[var(--border)] px-3 py-1">Diagnosis v{data.version}</span>
            {body.model && (
              <span className="hidden rounded-full border border-[var(--border)] px-3 py-1 sm:inline">{body.model}</span>
            )}
          </div>
        </div>
      </header>

      <main className="relative mx-auto max-w-6xl px-6 pb-28 pt-8">
        {/* KPI row */}
        <motion.div
          variants={fadeUp}
          initial="hidden"
          animate="visible"
          custom={0}
          className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-5"
        >
          <Kpi label="Avg views / video" value={ev.baseline?.avgViews} />
          <Kpi label="Avg retention" value={ev.baseline?.avgRetentionPct} suffix="%" />
          <Kpi label="Avg subs / video" value={ev.baseline?.avgSubsGained} />
          <Kpi label="Videos analysed" value={ev.analyzedVideos} sub={ev.totalVideos ? `of ${ev.totalVideos}` : undefined} plain />
          <Kpi label="Niche median views" value={niche.medianViews} sub={niche.sampleSize ? `${niche.sampleSize} tracked` : undefined} accent />
        </motion.div>

        {/* blind spot hero */}
        <motion.section variants={fadeUp} initial="hidden" animate="visible" custom={1} className="mt-8">
          {d.headline && <h1 className="text-2xl font-semibold leading-tight tracking-tight sm:text-3xl">{d.headline}</h1>}
          <div className="group relative mt-4 overflow-hidden rounded-2xl border border-[var(--accent)]/40 p-6">
            <div className="absolute inset-0 bg-gradient-to-br from-[var(--accent)]/15 to-[var(--accent-2)]/5" />
            <div className="relative">
              <p className="mb-2 text-xs font-semibold uppercase tracking-wider text-[var(--accent-2)]">Your biggest blind spot</p>
              <p className="text-xl font-medium leading-snug">{data.blindSpot || d.blindSpot}</p>
              {d.blindSpotExplanation && <p className="mt-3 text-[var(--muted)]">{d.blindSpotExplanation}</p>}
            </div>
          </div>
        </motion.section>

        {/* charts */}
        <div className="mt-8 grid gap-5 lg:grid-cols-2">
          <Panel title="Theme performance" subtitle="views lift vs your channel average" custom={2}>
            <ThemeChart themes={ev.themes} />
          </Panel>
          <Panel title="Title patterns" subtitle="which title styles win you views" custom={3}>
            <SignalChart signals={ev.titleSignals} />
          </Panel>
        </div>

        {/* niche outliers chart — full width */}
        <Panel
          title="What's winning in your niche"
          subtitle={`median ${fmt(niche.medianViews)} views · top outliers by reach`}
          custom={4}
          className="mt-5"
        >
          <OutlierChart outliers={niche.outliers} />
        </Panel>

        {/* video performers */}
        <div className="mt-5 grid gap-5 lg:grid-cols-2">
          <Panel title="Your best performers" custom={5}>
            <VideoBars videos={ev.topVideos} />
          </Panel>
          <Panel title="Your weakest performers" custom={6}>
            <VideoBars videos={ev.bottomVideos} />
          </Panel>
        </div>

        {/* think vs data */}
        <div className="mt-5 grid gap-5 lg:grid-cols-2">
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
                  {c.comparison && <p className="text-sm text-[var(--accent-2)]">{c.comparison}{c.sampleSize ? ` · n=${c.sampleSize}` : ""}</p>}
                  {c.example && <p className="mt-1 text-sm text-[var(--muted)]">{c.example}</p>}
                </li>
              ))}
            </ul>
          </Panel>
        </div>

        {/* decoded hooks */}
        {d.nicheReality && (
          <Panel title="Decoded niche hooks" subtitle={d.nicheReality.creatorVsNiche} custom={9} className="mt-5">
            <div className="grid gap-3 sm:grid-cols-2">
              {(d.nicheReality.decodedHooks ?? []).map((h, i) => (
                <motion.div
                  key={i}
                  initial={{ opacity: 0, y: 12 }}
                  whileInView={{ opacity: 1, y: 0 }}
                  viewport={{ once: true }}
                  transition={{ delay: i * 0.05, ease }}
                  whileHover={{ y: -3 }}
                  className="rounded-xl border border-[var(--border)] bg-[var(--card)] p-4"
                >
                  <div className="flex items-baseline justify-between gap-3">
                    <p className="font-medium">{h.hook}</p>
                    {h.views != null && <span className="shrink-0 text-xs text-[var(--accent-2)]">{fmt(h.views)} views</span>}
                  </div>
                  {h.exampleTitle && <p className="mt-1 text-sm text-[var(--muted)]">“{h.exampleTitle}”{h.channel ? ` — ${h.channel}` : ""}</p>}
                  {h.whyItWorks && <p className="mt-1 text-sm text-[var(--muted)]">{h.whyItWorks}</p>}
                </motion.div>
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

        {/* content insights */}
        {d.contentInsights && (
          <Panel title="Inside your content vs theirs" subtitle={d.contentInsights.openingHookComparison} custom={10} className="mt-5">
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

        {/* the bets */}
        {(d.hypotheses ?? []).length > 0 && (
          <section className="mt-8">
            <h2 className="mb-4 text-lg font-semibold tracking-tight">The bets</h2>
            <div className="grid gap-4 lg:grid-cols-2">
              {d.hypotheses!.map((h, i) => <HypothesisCard key={i} h={h} index={i} />)}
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

/* ──────────────────────────── KPI ──────────────────────────── */

function Kpi({
  label,
  value,
  sub,
  suffix,
  accent,
  plain,
}: {
  label: string;
  value?: number;
  sub?: string;
  suffix?: string;
  accent?: boolean;
  plain?: boolean;
}) {
  const animated = useCountUp(value);
  const display = value == null ? "—" : plain ? `${Math.round(animated)}` : `${fmt(animated)}${suffix ?? ""}`;
  return (
    <motion.div
      whileHover={{ y: -3 }}
      transition={{ ease }}
      className={`group relative overflow-hidden rounded-2xl border bg-[var(--card)] p-4 ${
        accent ? "border-[var(--accent)]/40" : "border-[var(--border)]"
      }`}
    >
      <div className="absolute inset-x-0 -bottom-px h-px bg-gradient-to-r from-transparent via-[var(--accent-2)]/50 to-transparent opacity-0 transition-opacity group-hover:opacity-100" />
      <p className="text-[11px] uppercase tracking-wider text-[var(--muted)]">{label}</p>
      <p className={`mt-1 text-2xl font-semibold tabular-nums ${accent ? "text-[var(--accent-2)]" : ""}`}>{display}</p>
      {sub && <p className="text-xs text-[var(--muted)]">{sub}</p>}
    </motion.div>
  );
}

/* ──────────────────────────── charts ──────────────────────────── */

function ChartTip({ active, payload, unit }: { active?: boolean; payload?: { value: number; payload: { name?: string } }[]; unit?: string }) {
  if (!active || !payload?.length) return null;
  const p = payload[0];
  return (
    <div className="rounded-lg border border-[var(--border)] bg-[#16161c] px-3 py-2 text-xs shadow-xl">
      {p.payload.name && <p className="mb-0.5 max-w-[16rem] truncate text-[var(--muted)]">{p.payload.name}</p>}
      <p className="font-semibold text-[var(--foreground)]">
        {p.value > 0 && unit === "%" ? "+" : ""}
        {Math.round(p.value)}
        {unit}
      </p>
    </div>
  );
}

function ThemeChart({ themes }: { themes?: Theme[] }) {
  if (!themes || themes.length === 0) return <Empty>No themes correlated yet.</Empty>;
  const data = themes.map((t) => ({ name: t.label, value: t.viewsLiftPct ?? 0 }));
  return (
    <ResponsiveContainer width="100%" height={Math.max(140, data.length * 46)}>
      <BarChart layout="vertical" data={data} margin={{ left: 0, right: 12, top: 4, bottom: 4 }}>
        <XAxis type="number" hide domain={["dataMin", "dataMax"]} />
        <YAxis type="category" dataKey="name" width={104} tick={{ fill: C.muted, fontSize: 12 }} axisLine={false} tickLine={false} />
        <ReferenceLine x={0} stroke={C.border} />
        <Tooltip cursor={{ fill: "rgba(255,255,255,0.03)" }} content={<ChartTip unit="%" />} />
        <Bar dataKey="value" radius={[6, 6, 6, 6]} animationDuration={900} barSize={18}>
          {data.map((e, i) => (
            <Cell key={i} fill={e.value >= 0 ? C.accent2 : C.rose} />
          ))}
        </Bar>
      </BarChart>
    </ResponsiveContainer>
  );
}

function SignalChart({ signals }: { signals?: TitleSignal[] }) {
  if (!signals || signals.length === 0) return <Empty>Not enough title variety to compare.</Empty>;
  // Cap extreme lifts for readable bars; tooltip shows the real number.
  const data = signals.map((s) => ({ name: s.pattern, value: s.liftPct ?? 0, capped: Math.max(-200, Math.min(200, s.liftPct ?? 0)) }));
  return (
    <ResponsiveContainer width="100%" height={Math.max(140, data.length * 46)}>
      <BarChart layout="vertical" data={data} margin={{ left: 0, right: 12, top: 4, bottom: 4 }}>
        <XAxis type="number" hide domain={[-200, 200]} />
        <YAxis type="category" dataKey="name" width={120} tick={{ fill: C.muted, fontSize: 12 }} axisLine={false} tickLine={false} />
        <ReferenceLine x={0} stroke={C.border} />
        <Tooltip cursor={{ fill: "rgba(255,255,255,0.03)" }} content={<ChartTip unit="%" />} />
        <Bar dataKey="capped" radius={[6, 6, 6, 6]} animationDuration={900} barSize={18}>
          {data.map((e, i) => (
            <Cell key={i} fill={e.value >= 0 ? C.accent : C.rose} />
          ))}
        </Bar>
      </BarChart>
    </ResponsiveContainer>
  );
}

function OutlierChart({ outliers }: { outliers?: Outlier[] }) {
  if (!outliers || outliers.length === 0) return <Empty>No niche outliers found.</Empty>;
  const data = outliers.slice(0, 8).map((o) => ({
    name: o.title,
    label: o.channelTitle,
    value: o.views ?? 0,
    ratio: o.outlierRatio,
  }));
  return (
    <ResponsiveContainer width="100%" height={Math.max(160, data.length * 34)}>
      <BarChart layout="vertical" data={data} margin={{ left: 0, right: 16, top: 4, bottom: 4 }}>
        <XAxis type="number" hide />
        <YAxis
          type="category"
          dataKey="label"
          width={120}
          tick={{ fill: C.muted, fontSize: 11 }}
          axisLine={false}
          tickLine={false}
        />
        <Tooltip cursor={{ fill: "rgba(255,255,255,0.03)" }} content={<OutlierTip />} />
        <Bar dataKey="value" radius={[0, 6, 6, 0]} animationDuration={1000} barSize={16}>
          {data.map((_, i) => (
            <Cell key={i} fill={`url(#nicheGrad)`} />
          ))}
        </Bar>
        <defs>
          <linearGradient id="nicheGrad" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0%" stopColor={C.accent} />
            <stop offset="100%" stopColor={C.accent2} />
          </linearGradient>
        </defs>
      </BarChart>
    </ResponsiveContainer>
  );
}

function OutlierTip({ active, payload }: { active?: boolean; payload?: { payload: { name?: string; label?: string; value: number; ratio?: number } }[] }) {
  if (!active || !payload?.length) return null;
  const p = payload[0].payload;
  return (
    <div className="max-w-[18rem] rounded-lg border border-[var(--border)] bg-[#16161c] px-3 py-2 text-xs shadow-xl">
      <p className="mb-0.5 truncate font-medium">{p.name}</p>
      <p className="text-[var(--muted)]">{p.label}</p>
      <p className="mt-0.5 font-semibold text-[var(--accent-2)]">
        {fmt(p.value)} views{p.ratio ? ` · ${p.ratio.toFixed(1)}× median` : ""}
      </p>
    </div>
  );
}

function VideoBars({ videos }: { videos?: VideoSummary[] }) {
  if (!videos || videos.length === 0) return <Empty>No videos with analytics yet.</Empty>;
  const max = Math.max(1, ...videos.map((v) => v.views ?? 0));
  return (
    <ul className="space-y-3">
      {videos.map((v, i) => (
        <li key={i}>
          <div className="mb-1 flex items-center justify-between gap-3">
            <span className="min-w-0 flex-1 truncate text-sm" title={v.title}>{v.title}</span>
            <span className="shrink-0 text-sm font-medium text-[var(--accent-2)]">{fmt(v.views)}</span>
          </div>
          <div className="h-1.5 w-full overflow-hidden rounded-full bg-[var(--border)]/60">
            <motion.div
              initial={{ width: 0 }}
              whileInView={{ width: `${((v.views ?? 0) / max) * 100}%` }}
              viewport={{ once: true }}
              transition={{ duration: 0.9, ease }}
              className="h-full rounded-full bg-gradient-to-r from-[var(--accent)] to-[var(--accent-2)]"
            />
          </div>
        </li>
      ))}
    </ul>
  );
}

function HypothesisCard({ h, index }: { h: Hypothesis; index: number }) {
  const c = h.confidence != null ? Math.round(h.confidence * 100) : null;
  return (
    <motion.div
      initial={{ opacity: 0, y: 16 }}
      whileInView={{ opacity: 1, y: 0 }}
      viewport={{ once: true, margin: "-40px" }}
      transition={{ delay: index * 0.06, ease }}
      className="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-5"
    >
      <div className="flex items-start justify-between gap-4">
        <p className="font-medium leading-snug">{h.statement}</p>
        {c != null && <ConfidenceRing value={c} />}
      </div>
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
    </motion.div>
  );
}

function ConfidenceRing({ value }: { value: number }) {
  const data = [{ name: "c", value, fill: C.accent2 }];
  return (
    <div className="relative h-16 w-16 shrink-0">
      <ResponsiveContainer width="100%" height="100%">
        <RadialBarChart innerRadius="70%" outerRadius="100%" data={data} startAngle={90} endAngle={-270}>
          <PolarAngleAxis type="number" domain={[0, 100]} tick={false} />
          <RadialBar dataKey="value" cornerRadius={8} background={{ fill: C.border }} animationDuration={1100} />
        </RadialBarChart>
      </ResponsiveContainer>
      <div className="absolute inset-0 flex flex-col items-center justify-center">
        <span className="text-sm font-semibold text-[var(--accent-2)]">{value}%</span>
      </div>
    </div>
  );
}

/* ──────────────────────────── shells ──────────────────────────── */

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
      className={`rounded-2xl border border-[var(--border)] bg-[var(--card)] p-5 ${className}`}
    >
      <h2 className="text-base font-semibold tracking-tight">{title}</h2>
      {subtitle ? <p className="mb-4 mt-0.5 text-xs text-[var(--muted)]">{subtitle}</p> : <div className="mb-4" />}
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
  return <p className="py-6 text-center text-sm text-[var(--muted)]">{children}</p>;
}

function Loading() {
  return (
    <main className="mx-auto flex min-h-screen max-w-xl flex-col items-center justify-center px-6 text-center">
      <div className="flex gap-1.5">
        {[0, 1, 2].map((i) => (
          <motion.span
            key={i}
            className="h-2.5 w-2.5 rounded-full bg-[var(--accent-2)]"
            animate={{ opacity: [0.3, 1, 0.3], y: [0, -4, 0] }}
            transition={{ duration: 1, repeat: Infinity, delay: i * 0.15 }}
          />
        ))}
      </div>
      <p className="mt-5 text-[var(--muted)]">Analysing your channel and the niche to build your diagnosis…</p>
    </main>
  );
}

function Centered({ children }: { children: React.ReactNode }) {
  return (
    <main className="mx-auto flex min-h-screen max-w-xl flex-col justify-center px-6 text-center">
      <p className="text-lg text-[var(--muted)]">{children}</p>
    </main>
  );
}
