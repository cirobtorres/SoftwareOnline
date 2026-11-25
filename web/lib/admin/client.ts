// Browser side of the admin area: calls ONLY the BFF (/api/admin/**), never store-service.
// Tokens live in httpOnly cookies; nothing is kept in localStorage/sessionStorage.

import { ADMIN_LOGIN_PATH, BFF, ErrorCode, type SessionInfo, type SessionTiming } from "./contract";

export class AdminApiError extends Error {
  readonly status: number;
  readonly code: string | null;
  /** Field -> message (validation errors of a form). */
  readonly fields: Record<string, string>;

  constructor(status: number, code: string | null, message: string, fields: Record<string, string> = {}) {
    super(message);
    this.name = "AdminApiError";
    this.status = status;
    this.code = code;
    this.fields = fields;
  }
}

type Init = { method?: string; body?: unknown };

async function send(path: string, init: Init = {}): Promise<Response> {
  const hasBody = init.body !== undefined;
  try {
    return await fetch(path, {
      method: init.method ?? "GET",
      headers: hasBody ? { "Content-Type": "application/json" } : undefined,
      body: hasBody ? JSON.stringify(init.body) : undefined,
      credentials: "same-origin",
      cache: "no-store",
    });
  } catch {
    throw new AdminApiError(0, null, "Sem conexão. Tente novamente em instantes.");
  }
}

async function errorOf(response: Response): Promise<AdminApiError> {
  const body = (await response.json().catch(() => null)) as {
    detail?: string;
    code?: string;
    errors?: Record<string, string>;
  } | null;
  return new AdminApiError(
    response.status,
    body?.code ?? null,
    body?.detail ?? "Algo deu errado. Tente novamente.",
    body?.errors && typeof body.errors === "object" ? body.errors : {},
  );
}

async function parse<T>(response: Response): Promise<T> {
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** Public BFF routes (login, forgot password...): no refresh, no redirect. */
export async function postPublic<T = void>(path: string, body?: unknown): Promise<T> {
  const response = await send(path, { method: "POST", body });
  if (!response.ok) throw await errorOf(response);
  return parse<T>(response);
}

export function goToLogin(): never {
  window.location.assign(ADMIN_LOGIN_PATH);
  // navigation is async; stop the caller's flow
  throw new AdminApiError(401, ErrorCode.SESSION_ENDED, "Sessão encerrada.");
}

/**
 * Authenticated BFF call. On 401 TOKEN_EXPIRED: one single-flight refresh, then one retry.
 * Redirects to /admin only when the session really cannot be renewed.
 */
export async function adminFetch<T = void>(path: string, init: Init = {}): Promise<T> {
  let response = await send(path, init);

  if (response.status === 401) {
    const error = await errorOf(response);
    if (error.code !== ErrorCode.TOKEN_EXPIRED) goToLogin();

    const refreshed = await refreshSession();
    if (refreshed.status === "ended") goToLogin();
    if (refreshed.status === "unavailable") throw error;

    response = await send(path, init);
    if (response.status === 401) goToLogin();
  }

  if (!response.ok) throw await errorOf(response);
  return parse<T>(response);
}

/** GET /session. null = no session (401). Throws on network / 5xx. */
export async function fetchSession(): Promise<SessionInfo | null> {
  const response = await send(BFF.session);
  if (response.status === 401 || response.status === 404) return null;
  if (!response.ok) throw await errorOf(response);
  return parse<SessionInfo>(response);
}

// ---------------------------------------------------------------------------
// Refresh coordinated between tabs
//
// 1. In this tab: one promise at a time (single-flight).
// 2. Between tabs: Web Locks API. The tab holding the lock first asks /session: if another
//    tab already renewed (cookies are shared), the token is fresh and nothing is sent.
// 3. Fallback without Web Locks: BroadcastChannel. A tab announces "refreshing"; others
//    that hear it wait for "refreshed" instead of sending their own refresh. Remaining
//    collisions are absorbed by the Next single-flight and the Spring tolerance window.
// ---------------------------------------------------------------------------

export type RefreshResult =
  | { status: "ok"; timing: SessionTiming }
  | { status: "ended" }
  | { status: "unavailable" };

type Message =
  | { type: "refreshing"; at: number }
  | { type: "refreshed"; timing: SessionTiming }
  | { type: "ended" };

type Listener = (message: Message) => void;

const LOCK_NAME = "so-admin-refresh";
const CHANNEL_NAME = "so-admin-session";
const PEER_WAIT_MS = 5_000;

let inFlight: Promise<RefreshResult> | null = null;
let channel: BroadcastChannel | null = null;
let peerRefreshingSince = 0;
const listeners = new Set<Listener>();

function getChannel(): BroadcastChannel | null {
  if (channel || typeof BroadcastChannel === "undefined") return channel;
  channel = new BroadcastChannel(CHANNEL_NAME);
  channel.onmessage = (event: MessageEvent<Message>) => {
    if (event.data.type === "refreshing") peerRefreshingSince = event.data.at;
    if (event.data.type !== "refreshing") peerRefreshingSince = 0;
    listeners.forEach((listener) => listener(event.data));
  };
  return channel;
}

function announce(message: Message): void {
  getChannel()?.postMessage(message);
  if (message.type !== "refreshing") listeners.forEach((listener) => listener(message));
}

/** Session events from this tab and from the other tabs (refreshed / ended). */
export function onSessionMessage(listener: Listener): () => void {
  getChannel();
  listeners.add(listener);
  return () => listeners.delete(listener);
}

/** Signs-out also end the session in the other tabs. */
export function announceSessionEnded(): void {
  announce({ type: "ended" });
}

export function refreshSession(): Promise<RefreshResult> {
  inFlight ??= runRefresh().finally(() => {
    inFlight = null;
  });
  return inFlight;
}

function isFresh(timing: SessionTiming): boolean {
  // Proactive refresh fires at 80% of the lifetime; more than half left = someone renewed it.
  return timing.expiresAt - Date.now() > (timing.expiresAt - timing.issuedAt) / 2;
}

async function runRefresh(): Promise<RefreshResult> {
  if (typeof navigator !== "undefined" && navigator.locks) {
    return navigator.locks.request(LOCK_NAME, async () => {
      const current = await fetchSession().catch(() => null);
      if (current && isFresh(current)) return { status: "ok", timing: current } as const;
      return postRefresh();
    });
  }
  return refreshWithBroadcast();
}

async function refreshWithBroadcast(): Promise<RefreshResult> {
  getChannel();
  await sleep(Math.random() * 400); // spread tabs whose timers fire together

  if (Date.now() - peerRefreshingSince < PEER_WAIT_MS) {
    const fromPeer = await waitForPeer();
    if (fromPeer) return fromPeer;
  }

  announce({ type: "refreshing", at: Date.now() });
  return postRefresh();
}

function waitForPeer(): Promise<RefreshResult | null> {
  return new Promise((resolve) => {
    const timer = setTimeout(() => {
      stop();
      resolve(null);
    }, PEER_WAIT_MS);
    const stop = onSessionMessage((message) => {
      if (message.type === "refreshing") return;
      clearTimeout(timer);
      stop();
      resolve(message.type === "refreshed" ? { status: "ok", timing: message.timing } : { status: "ended" });
    });
  });
}

async function postRefresh(): Promise<RefreshResult> {
  let response: Response;
  try {
    response = await send(BFF.refresh, { method: "POST" });
  } catch {
    return { status: "unavailable" };
  }

  if (response.ok) {
    const timing = await parse<SessionTiming>(response);
    announce({ type: "refreshed", timing });
    return { status: "ok", timing };
  }
  if (response.status === 401) {
    announce({ type: "ended" });
    return { status: "ended" };
  }
  return { status: "unavailable" };
}

function sleep(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms));
}
