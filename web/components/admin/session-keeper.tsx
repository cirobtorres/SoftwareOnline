"use client";

import { createContext, useContext, useEffect, useState } from "react";
import { fetchSession, goToLogin, onSessionMessage, refreshSession } from "@/lib/admin/client";
import type { AdminUser, SessionTiming } from "@/lib/admin/contract";

const AdminUserContext = createContext<AdminUser | null>(null);

/** The logged admin (null while the first /session answer has not arrived). */
export const useAdminUser = () => useContext(AdminUserContext);

const REFRESH_AT = 0.8; // of the token lifetime
const RETRY_MS = 30_000; // store-service unavailable: try again soon, keep the user on the page

/**
 * Keeps the admin session alive while a painel tab is open:
 * - asks /api/admin/auth/session for the token timing;
 * - schedules a proactive refresh at ~80% of the token lifetime;
 * - all tabs coordinate through lib/admin/client.ts (Web Locks, BroadcastChannel fallback):
 *   only one tab actually refreshes and the others just reschedule;
 * - timers in background tabs are throttled, so it re-checks when the tab becomes visible.
 * Redirects to /admin only when the session has really ended.
 */
export function SessionKeeper({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<AdminUser | null>(null);

  useEffect(() => {
    let timer: ReturnType<typeof setTimeout> | undefined;
    let dueAt = Infinity;
    let stopped = false;

    const schedule = (timing: SessionTiming) => {
      clearTimeout(timer);
      dueAt = timing.issuedAt + (timing.expiresAt - timing.issuedAt) * REFRESH_AT;
      timer = setTimeout(run, Math.max(0, dueAt - Date.now()));
    };

    const retryLater = () => {
      clearTimeout(timer);
      dueAt = Date.now() + RETRY_MS;
      timer = setTimeout(run, RETRY_MS);
    };

    async function run() {
      if (stopped) return;
      const result = await refreshSession();
      if (stopped) return;
      if (result.status === "ok") schedule(result.timing);
      else if (result.status === "ended") goToLoginQuietly();
      else retryLater();
    }

    const onVisible = () => {
      if (document.visibilityState === "visible" && Date.now() >= dueAt) void run();
    };

    const unsubscribe = onSessionMessage((message) => {
      if (message.type === "refreshed") schedule(message.timing);
      if (message.type === "ended") goToLoginQuietly();
    });

    fetchSession()
      .then((session) => {
        if (stopped) return;
        if (!session) return goToLoginQuietly();
        setUser(session.user);
        schedule(session);
      })
      .catch(retryLater);

    document.addEventListener("visibilitychange", onVisible);
    return () => {
      stopped = true;
      clearTimeout(timer);
      unsubscribe();
      document.removeEventListener("visibilitychange", onVisible);
    };
  }, []);

  return <AdminUserContext.Provider value={user}>{children}</AdminUserContext.Provider>;
}

function goToLoginQuietly() {
  try {
    goToLogin();
  } catch {
    // goToLogin throws to stop callers; here there is nothing to stop
  }
}
