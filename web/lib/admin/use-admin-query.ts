"use client";

import { useCallback, useEffect, useState } from "react";
import { adminFetch, AdminApiError } from "./client";

export type AdminQuery<T> = {
  data: T | null;
  error: AdminApiError | null;
  loading: boolean;
  reload: () => void;
};

/** GET on the BFF with loading / error state. A new `path` discards answers of the previous one. */
export function useAdminQuery<T>(path: string | null): AdminQuery<T> {
  const [state, setState] = useState<{ path: string | null; data: T | null; error: AdminApiError | null }>({
    path: null,
    data: null,
    error: null,
  });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    if (!path) return;
    let active = true;
    adminFetch<T>(path)
      .then((data) => active && setState({ path, data, error: null }))
      .catch((error) => {
        if (!active) return;
        const known = error instanceof AdminApiError ? error : new AdminApiError(0, null, "Algo deu errado. Tente novamente.");
        setState({ path, data: null, error: known });
      });
    return () => {
      active = false;
    };
  }, [path, attempt]);

  const reload = useCallback(() => {
    setState((current) => ({ ...current, path: null }));
    setAttempt((n) => n + 1);
  }, []);

  const settled = state.path === path;
  return {
    data: settled ? state.data : null,
    error: settled ? state.error : null,
    loading: Boolean(path) && !settled,
    reload,
  };
}
