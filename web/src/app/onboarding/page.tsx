"use client";

import { useEffect, useState } from "react";

// Engine origin is env-driven so the same build runs against local + Cloud Run.
const ENGINE_URL = process.env.NEXT_PUBLIC_ENGINE_URL ?? "http://localhost:8080";

type Session =
  | { authenticated: false }
  | { authenticated: true; email?: string; name?: string };

type Status =
  | { authenticated: boolean; connected: false }
  | {
      authenticated: boolean;
      connected: true;
      channelTitle: string;
      channelId: string;
      videoCount: number;
    };

export default function Onboarding() {
  const [session, setSession] = useState<Session | null>(null);
  const [status, setStatus] = useState<Status | null>(null);
  const [diagnosisReady, setDiagnosisReady] = useState(false);
  const [error, setError] = useState(false);

  useEffect(() => {
    fetch(`${ENGINE_URL}/api/auth/me`, { credentials: "include" })
      .then((res) => res.json())
      .then((data: Session) => setSession(data))
      .catch(() => setError(true));
  }, []);

  // Poll ingestion status while the channel + videos are pulled in the background.
  useEffect(() => {
    let active = true;
    const tick = () => {
      fetch(`${ENGINE_URL}/api/ingestion/status`, { credentials: "include" })
        .then((res) => res.json())
        .then((data: Status) => {
          if (active) setStatus(data);
        })
        .catch(() => {});
    };
    tick();
    const id = setInterval(tick, 3000);
    return () => {
      active = false;
      clearInterval(id);
    };
  }, []);

  // Poll for the diagnosis; once ready, surface a CTA into the report.
  useEffect(() => {
    let active = true;
    const tick = () => {
      fetch(`${ENGINE_URL}/api/diagnosis`, { credentials: "include" })
        .then((res) => res.json())
        .then((data: { ready?: boolean }) => {
          if (active && data.ready) setDiagnosisReady(true);
        })
        .catch(() => {});
    };
    tick();
    const id = setInterval(tick, 4000);
    return () => {
      active = false;
      clearInterval(id);
    };
  }, []);

  const connected = status !== null && "connected" in status && status.connected;

  return (
    <main className="mx-auto flex min-h-screen max-w-xl flex-col justify-center px-6 text-center">
      <h1 className="text-3xl font-semibold tracking-tight">Channel connected</h1>

      {session === null && !error && (
        <p className="mt-4 text-[var(--muted)]">Checking your connection…</p>
      )}

      {error && (
        <p className="mt-4 text-[var(--muted)]">
          We couldn&apos;t reach the engine. Make sure it&apos;s running and try again.
        </p>
      )}

      {session?.authenticated && (
        <>
          <p className="mt-4 text-lg text-[var(--muted)]">
            Signed in as{" "}
            <span className="text-[var(--foreground)]">{session.name ?? session.email}</span>.
          </p>

          {connected ? (
            <div className="mt-6 rounded-xl border border-[var(--border)] bg-[#101015] p-6">
              <p className="text-sm uppercase tracking-wider text-[var(--muted)]">Ingesting</p>
              <p className="mt-1 text-2xl font-semibold">
                {(status as { channelTitle: string }).channelTitle || "Your channel"}
              </p>
              <p className="mt-2 text-[var(--accent-2)]">
                {(status as { videoCount: number }).videoCount} videos imported
              </p>
              {diagnosisReady ? (
                <a
                  href="/diagnosis"
                  className="mt-4 inline-block rounded-full bg-[var(--accent)] px-6 py-3 text-sm font-medium text-white transition-transform hover:scale-[1.03]"
                >
                  View your diagnosis →
                </a>
              ) : (
                <p className="mt-3 text-sm text-[var(--muted)]">
                  We&apos;re pulling your videos and analytics to build your first diagnosis…
                </p>
              )}
            </div>
          ) : (
            <p className="mt-4 text-[var(--muted)]">
              Connecting your channel and importing your videos…
            </p>
          )}
        </>
      )}

      {session !== null && !session.authenticated && (
        <p className="mt-4 text-[var(--muted)]">
          You&apos;re not signed in yet.{" "}
          <a
            href={`${ENGINE_URL}/oauth2/authorization/google`}
            className="text-[var(--accent)] underline"
          >
            Connect your channel
          </a>
          .
        </p>
      )}
    </main>
  );
}
