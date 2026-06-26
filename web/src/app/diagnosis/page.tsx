"use client";

import { motion } from "framer-motion";
import { useEffect, useState } from "react";

// Engine origin is env-driven so the same build runs against local + Cloud Run.
const ENGINE_URL = process.env.NEXT_PUBLIC_ENGINE_URL ?? "http://localhost:8080";

type Hypothesis = {
  statement?: string;
  confidence?: number;
  evidence?: string[];
  exampleRewrites?: { before?: string; after?: string; rationale?: string }[];
  alternativesConsidered?: string[];
  suggestedTest?: string;
  expectedImpact?: string;
  predictedMetric?: string;
  predictedValue?: number;
};

type DecodedHook = {
  hook?: string;
  exampleTitle?: string;
  channel?: string;
  views?: number;
  whyItWorks?: string;
};

type Claim = {
  claim?: string;
  metric?: string;
  comparison?: string;
  sampleSize?: number;
  example?: string;
  whyItMatters?: string;
  counterfactuals?: string[];
};

type DiagnosisBody = {
  headline?: string;
  part1_stated?: string[];
  part2_data?: Claim[];
  nicheReality?: {
    decodedHooks?: DecodedHook[];
    creatorVsNiche?: string;
    gapsToExploit?: string[];
  };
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

type Response =
  | { authenticated: false }
  | { authenticated: true; connected: false }
  | { authenticated: true; connected: true; ready: false }
  | {
      authenticated: true;
      connected: true;
      ready: true;
      version: number;
      blindSpot: string;
      generatedAt: string;
      body: { diagnosis?: DiagnosisBody; model?: string };
    };

const fadeUp = {
  hidden: { opacity: 0, y: 20 },
  visible: (i = 0) => ({
    opacity: 1,
    y: 0,
    transition: { duration: 0.5, delay: i * 0.08, ease: [0.22, 1, 0.36, 1] as const },
  }),
};

function formatNumber(n?: number) {
  if (n == null) return "";
  if (n >= 1_000_000) return `${(n / 1_000_000).toFixed(1)}M`;
  if (n >= 1_000) return `${(n / 1_000).toFixed(1)}K`;
  return `${n}`;
}

export default function DiagnosisPage() {
  const [data, setData] = useState<Response | null>(null);
  const [error, setError] = useState(false);

  useEffect(() => {
    let active = true;
    const tick = () => {
      fetch(`${ENGINE_URL}/api/diagnosis`, { credentials: "include" })
        .then((res) => res.json())
        .then((d: Response) => {
          if (active) setData(d);
        })
        .catch(() => active && setError(true));
    };
    tick();
    // Poll until the diagnosis is ready, then stop.
    const id = setInterval(() => {
      if (data && "ready" in data && data.ready) {
        clearInterval(id);
      } else {
        tick();
      }
    }, 4000);
    return () => {
      active = false;
      clearInterval(id);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [data && "ready" in data && data.ready]);

  if (error) {
    return <Centered>We couldn&apos;t reach the engine. Make sure it&apos;s running.</Centered>;
  }
  if (data === null) {
    return <Centered>Loading your diagnosis…</Centered>;
  }
  if (!data.authenticated) {
    return (
      <Centered>
        You&apos;re not signed in.{" "}
        <a href={`${ENGINE_URL}/oauth2/authorization/google`} className="text-[var(--accent)] underline">
          Connect your channel
        </a>
        .
      </Centered>
    );
  }
  if (!data.connected) {
    return <Centered>Connecting your channel…</Centered>;
  }
  if (!data.ready) {
    return (
      <Centered>
        <span className="inline-block h-2 w-2 animate-pulse rounded-full bg-[var(--accent-2)]" /> We&apos;re
        analysing your channel and the niche to build your diagnosis…
      </Centered>
    );
  }

  const d = data.body.diagnosis ?? {};

  return (
    <main className="mx-auto max-w-3xl px-6 pb-28 pt-12">
      <motion.p
        variants={fadeUp}
        initial="hidden"
        animate="visible"
        custom={0}
        className="text-sm font-medium uppercase tracking-[0.2em] text-[var(--accent-2)]"
      >
        Creator Diagnosis · v{data.version}
      </motion.p>

      {d.headline && (
        <motion.h1
          variants={fadeUp}
          initial="hidden"
          animate="visible"
          custom={1}
          className="mt-3 text-3xl font-semibold leading-tight tracking-tight sm:text-4xl"
        >
          {d.headline}
        </motion.h1>
      )}

      {/* Blind spot — the payload */}
      <motion.section
        variants={fadeUp}
        initial="hidden"
        animate="visible"
        custom={2}
        className="mt-8 rounded-2xl border border-[var(--accent)]/40 bg-[var(--accent)]/10 p-6"
      >
        <p className="mb-2 text-xs font-semibold uppercase tracking-wider text-[var(--accent-2)]">
          Your biggest blind spot
        </p>
        <p className="text-xl font-medium leading-snug">{data.blindSpot || d.blindSpot}</p>
        {d.blindSpotExplanation && (
          <p className="mt-3 text-[var(--muted)]">{d.blindSpotExplanation}</p>
        )}
      </motion.section>

      {/* The gap: think vs data */}
      <div className="mt-8 grid gap-4 sm:grid-cols-2">
        <Card label="What you think you are" accent="muted">
          <ul className="space-y-2">
            {(d.part1_stated ?? []).map((line, i) => (
              <li key={i} className="text-[var(--muted)]">
                • {line}
              </li>
            ))}
          </ul>
        </Card>
        <Card label="What the data says">
          <ul className="space-y-3">
            {(d.part2_data ?? []).map((c, i) => (
              <li key={i}>
                <p className="font-medium">{c.claim}</p>
                {c.comparison && (
                  <p className="text-sm text-[var(--accent-2)]">
                    {c.comparison}
                    {c.sampleSize ? ` · n=${c.sampleSize}` : ""}
                  </p>
                )}
                {c.example && <p className="mt-1 text-sm text-[var(--muted)]">{c.example}</p>}
              </li>
            ))}
          </ul>
        </Card>
      </div>

      {/* Niche reality */}
      {d.nicheReality && (
        <Section title="What the niche rewards right now" custom={3}>
          {d.nicheReality.creatorVsNiche && (
            <p className="mb-4 text-[var(--muted)]">{d.nicheReality.creatorVsNiche}</p>
          )}
          <div className="space-y-3">
            {(d.nicheReality.decodedHooks ?? []).map((h, i) => (
              <div key={i} className="rounded-xl border border-[var(--border)] bg-[#101015] p-4">
                <div className="flex items-baseline justify-between gap-3">
                  <p className="font-medium text-[var(--foreground)]">{h.hook}</p>
                  {h.views != null && (
                    <span className="shrink-0 text-xs text-[var(--accent-2)]">
                      {formatNumber(h.views)} views
                    </span>
                  )}
                </div>
                {h.exampleTitle && (
                  <p className="mt-1 text-sm text-[var(--muted)]">
                    “{h.exampleTitle}”{h.channel ? ` — ${h.channel}` : ""}
                  </p>
                )}
                {h.whyItWorks && <p className="mt-1 text-sm text-[var(--muted)]">{h.whyItWorks}</p>}
              </div>
            ))}
          </div>
          {(d.nicheReality.gapsToExploit ?? []).length > 0 && (
            <div className="mt-4">
              <p className="mb-2 text-xs font-semibold uppercase tracking-wider text-[var(--muted)]">
                Gaps to exploit
              </p>
              <ul className="space-y-1.5">
                {d.nicheReality.gapsToExploit!.map((g, i) => (
                  <li key={i}>• {g}</li>
                ))}
              </ul>
            </div>
          )}
        </Section>
      )}

      {/* Content insights */}
      {d.contentInsights && (
        <Section title="Inside your content vs theirs" custom={4}>
          {d.contentInsights.openingHookComparison && (
            <p className="mb-4 text-[var(--muted)]">{d.contentInsights.openingHookComparison}</p>
          )}
          <div className="grid gap-4 sm:grid-cols-2">
            <MiniList label="Your content" items={d.contentInsights.creatorContentPatterns} />
            <MiniList label="Winning videos" items={d.contentInsights.nicheContentPatterns} />
          </div>
          {(d.contentInsights.whatToBorrow ?? []).length > 0 && (
            <div className="mt-4">
              <p className="mb-2 text-xs font-semibold uppercase tracking-wider text-[var(--accent-2)]">
                What to borrow
              </p>
              <ul className="space-y-1.5">
                {d.contentInsights.whatToBorrow!.map((w, i) => (
                  <li key={i}>• {w}</li>
                ))}
              </ul>
            </div>
          )}
        </Section>
      )}

      {/* Hypotheses — the bets */}
      {(d.hypotheses ?? []).length > 0 && (
        <Section title="The bets" custom={5}>
          <div className="space-y-4">
            {d.hypotheses!.map((h, i) => (
              <HypothesisCard key={i} h={h} />
            ))}
          </div>
        </Section>
      )}

      <footer className="mt-20 border-t border-[var(--border)] pt-8 text-center text-sm text-[var(--muted)]">
        Drishva · the insight = the gap
        {data.body.model ? ` · ${data.body.model}` : ""}
      </footer>
    </main>
  );
}

function HypothesisCard({ h }: { h: Hypothesis }) {
  const confidencePct = h.confidence != null ? Math.round(h.confidence * 100) : null;
  return (
    <div className="rounded-2xl border border-[var(--border)] bg-[#101015] p-5">
      <div className="flex items-start justify-between gap-4">
        <p className="font-medium leading-snug">{h.statement}</p>
        {confidencePct != null && (
          <div className="shrink-0 text-right">
            <span className="text-lg font-semibold text-[var(--accent-2)]">{confidencePct}%</span>
            <p className="text-[10px] uppercase tracking-wider text-[var(--muted)]">confidence</p>
          </div>
        )}
      </div>

      {confidencePct != null && (
        <div className="mt-2 h-1.5 w-full overflow-hidden rounded-full bg-[var(--border)]">
          <div
            className="h-full rounded-full bg-gradient-to-r from-[var(--accent)] to-[var(--accent-2)]"
            style={{ width: `${confidencePct}%` }}
          />
        </div>
      )}

      {(h.evidence ?? []).length > 0 && (
        <ul className="mt-3 space-y-1 text-sm text-[var(--muted)]">
          {h.evidence!.map((e, i) => (
            <li key={i}>• {e}</li>
          ))}
        </ul>
      )}

      {(h.exampleRewrites ?? []).map((r, i) => (
        <div key={i} className="mt-3 rounded-xl border border-[var(--border)] p-3 text-sm">
          <p className="text-[var(--muted)]">
            <span className="text-[var(--muted)]/70">Before:</span> {r.before}
          </p>
          <p className="mt-1">
            <span className="text-[var(--accent-2)]">After:</span> {r.after}
          </p>
          {r.rationale && <p className="mt-1 text-xs text-[var(--muted)]">{r.rationale}</p>}
        </div>
      ))}

      {h.suggestedTest && (
        <p className="mt-3 text-sm">
          <span className="font-medium text-[var(--accent)]">Test:</span>{" "}
          <span className="text-[var(--muted)]">{h.suggestedTest}</span>
        </p>
      )}
      {h.expectedImpact && (
        <p className="mt-1 text-sm text-[var(--muted)]">Expected: {h.expectedImpact}</p>
      )}
    </div>
  );
}

function Section({
  title,
  custom,
  children,
}: {
  title: string;
  custom: number;
  children: React.ReactNode;
}) {
  return (
    <motion.section
      variants={fadeUp}
      initial="hidden"
      whileInView="visible"
      viewport={{ once: true, margin: "-60px" }}
      custom={custom}
      className="mt-10"
    >
      <h2 className="mb-4 text-lg font-semibold tracking-tight">{title}</h2>
      {children}
    </motion.section>
  );
}

function Card({
  label,
  accent,
  children,
}: {
  label: string;
  accent?: "muted";
  children: React.ReactNode;
}) {
  return (
    <div className="rounded-2xl border border-[var(--border)] bg-[#101015] p-5">
      <p
        className={`mb-3 text-xs font-semibold uppercase tracking-wider ${
          accent === "muted" ? "text-[var(--muted)]" : "text-[var(--accent-2)]"
        }`}
      >
        {label}
      </p>
      {children}
    </div>
  );
}

function MiniList({ label, items }: { label: string; items?: string[] }) {
  return (
    <div className="rounded-xl border border-[var(--border)] bg-[#101015] p-4">
      <p className="mb-2 text-xs font-semibold uppercase tracking-wider text-[var(--muted)]">{label}</p>
      <ul className="space-y-1.5 text-sm">
        {(items ?? []).map((it, i) => (
          <li key={i}>• {it}</li>
        ))}
      </ul>
    </div>
  );
}

function Centered({ children }: { children: React.ReactNode }) {
  return (
    <main className="mx-auto flex min-h-screen max-w-xl flex-col justify-center px-6 text-center">
      <p className="text-lg text-[var(--muted)]">{children}</p>
    </main>
  );
}
