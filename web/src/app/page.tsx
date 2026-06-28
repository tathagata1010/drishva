"use client";

import { motion } from "framer-motion";

const ease = [0.22, 1, 0.36, 1] as const;
const fadeUp = {
  hidden: { opacity: 0, y: 24 },
  visible: (i = 0) => ({ opacity: 1, y: 0, transition: { duration: 0.6, delay: i * 0.1, ease } }),
};

// Engine origin is env-driven so the same build runs against local + Cloud Run.
const ENGINE_URL = process.env.NEXT_PUBLIC_ENGINE_URL ?? "http://localhost:8080";
const CONNECT_URL = `${ENGINE_URL}/oauth2/authorization/google`;

export default function Home() {
  return (
    <div className="relative">
      {/* Nav */}
      <nav className="sticky top-0 z-30 border-b border-[var(--border)]/60 bg-[var(--background)]/60 backdrop-blur-xl">
        <div className="mx-auto flex max-w-6xl items-center justify-between px-6 py-4">
          <span className="text-lg font-semibold tracking-tight">drishva</span>
          <div className="flex items-center gap-2">
            <a
              href="#how"
              className="hidden rounded-full px-4 py-2 text-sm text-[var(--muted)] transition-colors hover:text-[var(--foreground)] sm:block"
            >
              How it works
            </a>
            <a
              href={CONNECT_URL}
              className="rounded-full bg-[var(--accent)] px-4 py-2 text-sm font-medium text-white transition-transform hover:scale-[1.04]"
            >
              Connect your channel
            </a>
          </div>
        </div>
      </nav>

      <main className="mx-auto max-w-6xl px-6">
        {/* Hero */}
        <section className="pt-20 text-center sm:pt-32">
          <motion.div variants={fadeUp} initial="hidden" animate="visible" custom={0}>
            <span className="inline-flex items-center gap-2 rounded-full border border-[var(--border)] bg-[var(--background)]/40 px-4 py-1.5 text-xs font-medium text-[var(--muted)] backdrop-blur">
              <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-[var(--accent-2)]" />
              Creator AI OS · the insight = the gap
            </span>
          </motion.div>

          <motion.h1
            variants={fadeUp}
            initial="hidden"
            animate="visible"
            custom={1}
            className="mx-auto mt-6 max-w-4xl text-5xl font-semibold leading-[1.05] tracking-tight sm:text-7xl"
          >
            What you <span className="text-[var(--muted)]">think</span> you are
            <br />
            vs. what your audience <span className="text-shimmer">rewards</span>.
          </motion.h1>

          <motion.p
            variants={fadeUp}
            initial="hidden"
            animate="visible"
            custom={2}
            className="mx-auto mt-7 max-w-xl text-lg text-[var(--muted)]"
          >
            Drishva connects to your YouTube channel, reads your analytics, transcripts and your whole
            niche — then diagnoses the single biggest blind spot holding your growth back. Backed by
            your own data, not generic advice.
          </motion.p>

          <motion.div
            variants={fadeUp}
            initial="hidden"
            animate="visible"
            custom={3}
            className="mt-10 flex flex-col items-center justify-center gap-3 sm:flex-row"
          >
            <a
              href={CONNECT_URL}
              className="group relative overflow-hidden rounded-full bg-[var(--accent)] px-7 py-3.5 text-sm font-medium text-white transition-transform hover:scale-[1.03]"
            >
              <span className="relative z-10">Connect your channel — free</span>
              <span className="absolute inset-0 -translate-x-full bg-gradient-to-r from-transparent via-white/25 to-transparent transition-transform duration-700 group-hover:translate-x-full" />
            </a>
            <a
              href="#sample"
              className="rounded-full border border-[var(--border)] px-7 py-3.5 text-sm text-[var(--muted)] transition-colors hover:text-[var(--foreground)]"
            >
              See a sample diagnosis
            </a>
          </motion.div>

          <motion.p
            variants={fadeUp}
            initial="hidden"
            animate="visible"
            custom={4}
            className="mt-5 text-xs text-[var(--muted)]"
          >
            Sign in with Google · read-only · for serious creators with 10K–100K subscribers
          </motion.p>

          {/* Floating product preview */}
          <motion.div
            initial={{ opacity: 0, y: 40 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.9, delay: 0.5, ease }}
            className="mx-auto mt-16 max-w-3xl"
          >
            <div className="relative">
              <div className="absolute -inset-x-8 -top-8 bottom-0 rounded-[2rem] bg-gradient-to-b from-[var(--accent)]/20 to-transparent blur-2xl" />
              <SampleCard floating />
            </div>
          </motion.div>
        </section>

        {/* Stat strip */}
        <Reveal className="mt-28 grid grid-cols-1 gap-4 sm:grid-cols-3">
          <Stat value="3 layers" label="Your data · your niche · your transcripts" />
          <Stat value="1 blind spot" label="One defensible insight, not 50 charts" accent />
          <Stat value="Multi-model" label="Best-of-all-worlds LLM routing" />
        </Reveal>

        {/* How it works */}
        <section id="how" className="mt-32">
          <Reveal>
            <h2 className="text-center text-3xl font-semibold tracking-tight sm:text-4xl">
              From channel to clarity in minutes
            </h2>
            <p className="mx-auto mt-3 max-w-xl text-center text-[var(--muted)]">
              No dashboards to configure. Connect once and Drishva does the analyst work.
            </p>
          </Reveal>
          <div className="mt-12 grid gap-5 md:grid-cols-3">
            <Step n="01" title="Connect" body="Sign in with Google. We pull your videos, retention, traffic and subscriber data — read-only." />
            <Step n="02" title="Diagnose" body="We classify your themes, mine your niche's outliers, read your transcripts, and quantify the gap." />
            <Step n="03" title="Act" body="One blind spot, framed as falsifiable bets with before→after rewrites you can test this week." />
          </div>
        </section>

        {/* Features */}
        <section className="mt-32">
          <Reveal>
            <h2 className="text-center text-3xl font-semibold tracking-tight sm:text-4xl">
              An analyst that never sleeps
            </h2>
          </Reveal>
          <div className="mt-12 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            <Feature title="Theme → performance" body="Every content theme correlated against views, retention and subs — with confounders adjusted." />
            <Feature title="Niche outlier mining" body="We decode the hooks, titles and mechanisms winning in your niche right now — by example." />
            <Feature title="Transcript intelligence" body="We read your actual spoken content to compare your opening hooks against what wins." />
            <Feature title="The bets, not tips" body="Recommendations as falsifiable hypotheses: claim, confidence, evidence and a test." />
            <Feature title="Your data is the moat" body="Every claim cites your own analytics. It compounds the longer you use it." />
            <Feature title="Multi-model backend" body="Routes to the best model per task with automatic failover. Fast and resilient." />
          </div>
        </section>

        {/* Sample diagnosis */}
        <section id="sample" className="mt-32">
          <Reveal>
            <h2 className="text-center text-3xl font-semibold tracking-tight sm:text-4xl">
              The moment it clicks
            </h2>
            <p className="mx-auto mt-3 max-w-xl text-center text-[var(--muted)]">
              First you&apos;ll say <span className="text-[var(--foreground)]">&ldquo;no, that&apos;s wrong&rdquo;</span>.
              Then, after the evidence —{" "}
              <span className="text-[var(--accent-2)]">&ldquo;…damn, maybe it&apos;s true.&rdquo;</span>
            </p>
          </Reveal>
          <Reveal className="mt-12">
            <div className="mx-auto max-w-3xl">
              <SampleCard />
            </div>
          </Reveal>
        </section>

        {/* CTA band */}
        <section className="mt-32">
          <Reveal>
            <div className="relative overflow-hidden rounded-3xl border border-[var(--accent)]/30 p-10 text-center sm:p-16">
              <div className="absolute inset-0 bg-gradient-to-br from-[var(--accent)]/20 via-transparent to-[var(--accent-2)]/15" />
              <div className="relative">
                <h2 className="mx-auto max-w-2xl text-3xl font-semibold tracking-tight sm:text-4xl">
                  See what your audience is really telling you.
                </h2>
                <a
                  href={CONNECT_URL}
                  className="mt-8 inline-block rounded-full bg-[var(--accent)] px-8 py-4 text-sm font-medium text-white transition-transform hover:scale-[1.03]"
                >
                  Connect your channel — free
                </a>
              </div>
            </div>
          </Reveal>
        </section>

        <footer className="mt-24 border-t border-[var(--border)] py-10 text-center text-sm text-[var(--muted)]">
          Drishva · the insight = the gap
        </footer>
      </main>
    </div>
  );
}

/* ──────────────────────────── components ──────────────────────────── */

function Reveal({ children, className = "" }: { children: React.ReactNode; className?: string }) {
  return (
    <motion.div
      variants={fadeUp}
      initial="hidden"
      whileInView="visible"
      viewport={{ once: true, margin: "-80px" }}
      className={className}
    >
      {children}
    </motion.div>
  );
}

function Stat({ value, label, accent }: { value: string; label: string; accent?: boolean }) {
  return (
    <div
      className={`rounded-2xl border bg-[var(--background)]/40 p-6 text-center backdrop-blur ${
        accent ? "border-[var(--accent)]/40" : "border-[var(--border)]"
      }`}
    >
      <p className={`text-2xl font-semibold ${accent ? "text-[var(--accent-2)]" : ""}`}>{value}</p>
      <p className="mt-1 text-sm text-[var(--muted)]">{label}</p>
    </div>
  );
}

function Step({ n, title, body }: { n: string; title: string; body: string }) {
  return (
    <motion.div
      whileHover={{ y: -4 }}
      transition={{ ease }}
      className="rounded-2xl border border-[var(--border)] bg-[var(--background)]/40 p-6 backdrop-blur"
    >
      <span className="text-sm font-semibold text-[var(--accent)]">{n}</span>
      <h3 className="mt-2 text-lg font-semibold">{title}</h3>
      <p className="mt-2 text-sm text-[var(--muted)]">{body}</p>
    </motion.div>
  );
}

function Feature({ title, body }: { title: string; body: string }) {
  return (
    <motion.div
      whileHover={{ y: -4 }}
      transition={{ ease }}
      className="group relative overflow-hidden rounded-2xl border border-[var(--border)] bg-[var(--background)]/40 p-6 backdrop-blur"
    >
      <div className="absolute inset-x-0 -bottom-px h-px bg-gradient-to-r from-transparent via-[var(--accent-2)]/50 to-transparent opacity-0 transition-opacity group-hover:opacity-100" />
      <div className="mb-3 h-9 w-9 rounded-xl bg-gradient-to-br from-[var(--accent)] to-[var(--accent-2)] opacity-90" />
      <h3 className="text-base font-semibold">{title}</h3>
      <p className="mt-2 text-sm text-[var(--muted)]">{body}</p>
    </motion.div>
  );
}

function SampleCard({ floating }: { floating?: boolean }) {
  return (
    <motion.div
      animate={floating ? { y: [0, -10, 0] } : undefined}
      transition={floating ? { duration: 6, repeat: Infinity, ease: "easeInOut" } : undefined}
      className="relative overflow-hidden rounded-2xl border border-[var(--border)] bg-[#101015]/90 backdrop-blur"
    >
      <div className="flex items-center justify-between border-b border-[var(--border)] px-6 py-4">
        <span className="text-sm font-medium text-[var(--muted)]">Creator Diagnosis · sample</span>
        <span className="text-xs text-[var(--accent-2)]">v1</span>
      </div>
      <div className="space-y-6 p-6 sm:p-8">
        <Block
          label="What you think you are"
          tone="muted"
          lines={[
            "Your audience comes for investing advice",
            "Your goal is subscriber growth",
            'Your best video was "How to Pick Stocks"',
          ]}
        />
        <Block
          label="What the data says"
          tone="default"
          lines={[
            "Career-growth content outperforms investing by 32% (n=41)",
            "Personal-story videos retain viewers 18% longer",
            "Upload frequency has little measurable impact",
          ]}
        />
        <div className="relative overflow-hidden rounded-xl border border-[var(--accent)]/40 p-5">
          <div className="absolute inset-0 bg-gradient-to-br from-[var(--accent)]/15 to-[var(--accent-2)]/5" />
          <div className="relative">
            <p className="mb-1 text-xs font-semibold uppercase tracking-wider text-[var(--accent-2)]">
              Your biggest blind spot
            </p>
            <p className="text-lg font-medium leading-snug">
              You think you&apos;re a finance educator. Your audience behaves as if you&apos;re a
              career-growth creator.
            </p>
          </div>
        </div>
      </div>
    </motion.div>
  );
}

function Block({ label, lines, tone }: { label: string; lines: string[]; tone: "muted" | "default" }) {
  return (
    <div>
      <p className="mb-2 text-xs font-semibold uppercase tracking-wider text-[var(--muted)]">{label}</p>
      <ul className="space-y-1.5">
        {lines.map((line) => (
          <li key={line} className={tone === "muted" ? "text-[var(--muted)]" : "text-[var(--foreground)]"}>
            • {line}
          </li>
        ))}
      </ul>
    </div>
  );
}
