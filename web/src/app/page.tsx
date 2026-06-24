"use client";

import { motion } from "framer-motion";

const fadeUp = {
  hidden: { opacity: 0, y: 24 },
  visible: (i: number = 0) => ({
    opacity: 1,
    y: 0,
    transition: { duration: 0.6, delay: i * 0.12, ease: [0.22, 1, 0.36, 1] as const },
  }),
};

// Engine origin is env-driven so the same build runs against local + Cloud Run.
const ENGINE_URL = process.env.NEXT_PUBLIC_ENGINE_URL ?? "http://localhost:8080";
const CONNECT_URL = `${ENGINE_URL}/oauth2/authorization/google`;

export default function Home() {
  return (
    <main className="relative mx-auto max-w-5xl px-6 pb-24">
      {/* Nav */}
      <nav className="flex items-center justify-between py-6">
        <span className="text-lg font-semibold tracking-tight">drishva</span>
        <a
          href={CONNECT_URL}
          className="rounded-full border border-[var(--border)] px-4 py-2 text-sm text-[var(--muted)] transition-colors hover:text-[var(--foreground)]"
        >
          Connect your channel
        </a>
      </nav>

      {/* Hero */}
      <section className="pt-20 text-center sm:pt-28">
        <motion.p
          variants={fadeUp}
          initial="hidden"
          animate="visible"
          custom={0}
          className="mb-4 text-sm font-medium uppercase tracking-[0.2em] text-[var(--accent-2)]"
        >
          Creator AI OS
        </motion.p>

        <motion.h1
          variants={fadeUp}
          initial="hidden"
          animate="visible"
          custom={1}
          className="mx-auto max-w-3xl text-4xl font-semibold leading-tight tracking-tight sm:text-6xl"
        >
          What you <span className="text-[var(--muted)]">think</span> you are
          <br />
          vs. what your audience{" "}
          <span className="bg-gradient-to-r from-[var(--accent)] to-[var(--accent-2)] bg-clip-text text-transparent">
            rewards
          </span>
          .
        </motion.h1>

        <motion.p
          variants={fadeUp}
          initial="hidden"
          animate="visible"
          custom={2}
          className="mx-auto mt-6 max-w-xl text-lg text-[var(--muted)]"
        >
          Drishva connects to your YouTube channel and diagnoses your single biggest blind spot —
          backed by your own data, not generic advice.
        </motion.p>

        <motion.div
          variants={fadeUp}
          initial="hidden"
          animate="visible"
          custom={3}
          className="mt-10 flex items-center justify-center gap-4"
          id="cta"
        >
          <a
            href={CONNECT_URL}
            className="rounded-full bg-[var(--accent)] px-6 py-3 text-sm font-medium text-white transition-transform hover:scale-[1.03]"
          >
            Connect your channel
          </a>
          <a
            href="#sample"
            className="rounded-full border border-[var(--border)] px-6 py-3 text-sm text-[var(--muted)] transition-colors hover:text-[var(--foreground)]"
          >
            See a sample diagnosis
          </a>
        </motion.div>
      </section>

      {/* Sample diagnosis */}
      <section id="sample" className="mt-28">
        <motion.div
          variants={fadeUp}
          initial="hidden"
          whileInView="visible"
          viewport={{ once: true, margin: "-80px" }}
          className="overflow-hidden rounded-2xl border border-[var(--border)] bg-[#101015]"
        >
          <div className="border-b border-[var(--border)] px-6 py-4 text-sm font-medium text-[var(--muted)]">
            Creator Diagnosis · sample
          </div>
          <div className="space-y-6 p-6 sm:p-8">
            <DiagnosisBlock
              label="What you think you are"
              tone="muted"
              lines={[
                "Your audience comes for investing advice",
                "Your goal is subscriber growth",
                'Your best video was "How to Pick Stocks"',
              ]}
            />
            <DiagnosisBlock
              label="What the data says"
              tone="default"
              lines={[
                "Career-growth content outperforms investing by 32% (n=41)",
                "Personal-story videos retain viewers 18% longer",
                "Upload frequency has little measurable impact",
              ]}
            />
            <div className="rounded-xl border border-[var(--accent)]/40 bg-[var(--accent)]/10 p-5">
              <p className="mb-1 text-xs font-semibold uppercase tracking-wider text-[var(--accent-2)]">
                Your biggest blind spot
              </p>
              <p className="text-lg font-medium leading-snug">
                You think you&apos;re a finance educator. Your audience behaves as if you&apos;re a
                career-growth creator.
              </p>
            </div>
          </div>
        </motion.div>
      </section>

      <footer className="mt-24 border-t border-[var(--border)] pt-8 text-center text-sm text-[var(--muted)]">
        Drishva · the insight = the gap
      </footer>
    </main>
  );
}

function DiagnosisBlock({
  label,
  lines,
  tone,
}: {
  label: string;
  lines: string[];
  tone: "muted" | "default";
}) {
  return (
    <div>
      <p className="mb-2 text-xs font-semibold uppercase tracking-wider text-[var(--muted)]">
        {label}
      </p>
      <ul className="space-y-1.5">
        {lines.map((line) => (
          <li
            key={line}
            className={tone === "muted" ? "text-[var(--muted)]" : "text-[var(--foreground)]"}
          >
            • {line}
          </li>
        ))}
      </ul>
    </div>
  );
}
