"use client";

import { useEffect, useState } from "react";

// Engine origin is env-driven so the same build runs against local + Cloud Run.
const ENGINE_URL = process.env.NEXT_PUBLIC_ENGINE_URL ?? "http://localhost:8080";

type Session =
  | { authenticated: false }
  | { authenticated: true; email?: string; name?: string };

export default function Onboarding() {
  const [session, setSession] = useState<Session | null>(null);
  const [error, setError] = useState(false);

  useEffect(() => {
    fetch(`${ENGINE_URL}/api/auth/me`, { credentials: "include" })
      .then((res) => res.json())
      .then((data: Session) => setSession(data))
      .catch(() => setError(true));
  }, []);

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
            <span className="text-[var(--foreground)]">
              {session.name ?? session.email}
            </span>
            .
          </p>
          <p className="mt-2 text-[var(--muted)]">
            We&apos;re pulling your videos and analytics to build your first diagnosis.
          </p>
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
