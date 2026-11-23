import { useSyncExternalStore } from "react";

type Listener = () => void;

/**
 * A string kept in localStorage that React components can subscribe to
 * (updates in this tab and in other tabs). Falls back to memory if localStorage is blocked.
 */
export type StoredValue = {
  subscribe: (listener: Listener) => () => void;
  get: () => string | null;
  set: (value: string) => void;
  clear: () => void;
};

export function createStoredValue(key: string): StoredValue {
  const listeners = new Set<Listener>();
  let memory: string | null = null; // only used when localStorage throws (private mode, blocked cookies)

  const notify = () => listeners.forEach((listener) => listener());
  const onStorage = (event: StorageEvent) => {
    if (event.key === key || event.key === null) notify();
  };

  return {
    subscribe(listener) {
      listeners.add(listener);
      if (listeners.size === 1) window.addEventListener("storage", onStorage);
      return () => {
        listeners.delete(listener);
        if (listeners.size === 0) window.removeEventListener("storage", onStorage);
      };
    },
    get() {
      try {
        return window.localStorage.getItem(key);
      } catch {
        return memory;
      }
    },
    set(value) {
      memory = value;
      try {
        window.localStorage.setItem(key, value);
      } catch {
        // keep the in-memory copy
      }
      notify();
    },
    clear() {
      memory = null;
      try {
        window.localStorage.removeItem(key);
      } catch {
        // nothing else to do
      }
      notify();
    },
  };
}

// The cart the visitor is using. Anyone with this id can read the cart, so it never goes in a URL.
export const cartIdStore = createStoredValue("so.cartId");
// Public token of the last order (used by the pages Mercado Pago sends the customer back to)
export const orderTokenStore = createStoredValue("so.orderToken");
// E-mail typed at checkout, so "pay again" doesn't ask for it twice
export const payerEmailStore = createStoredValue("so.payerEmail");

/** Reads a stored value in a component. On the server (and on the first render) it is null. */
export function useStoredValue(store: StoredValue): string | null {
  return useSyncExternalStore(store.subscribe, store.get, () => null);
}

/** The order is finished: the cart and e-mail are no longer needed. */
export function clearCheckoutSession(): void {
  cartIdStore.clear();
  payerEmailStore.clear();
}
