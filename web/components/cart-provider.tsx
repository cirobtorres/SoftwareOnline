"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";
import {
  ApiError,
  CART_ALREADY_CLOSED,
  CART_NOT_FOUND,
  addCartItem,
  createCart,
  getCart,
  messageOf,
  removeCartItem,
  setCartItemQuantity,
} from "@/lib/api";
import { cartIdStore, useStoredValue } from "@/lib/storage";
import type { Cart } from "@/lib/types";

type CartContextValue = {
  /** null while there is no cart yet or it is still loading */
  cart: Cart | null;
  loading: boolean;
  /** true while a change (add, update, remove) is in flight */
  busy: boolean;
  error: string | null;
  itemCount: number;
  addItem: (productId: string, quantity?: number) => Promise<void>;
  setQuantity: (productId: string, quantity: number) => Promise<void>;
  removeItem: (productId: string) => Promise<void>;
  /** Forget the current cart (e.g. the previous one is waiting for payment) */
  startNewCart: () => void;
  clearError: () => void;
};

const CartContext = createContext<CartContextValue | null>(null);

// Two quick clicks on "add" must not create two carts: everyone waits for the same request
let creating: Promise<Cart> | null = null;
function createCartOnce(): Promise<Cart> {
  creating ??= createCart().finally(() => {
    creating = null;
  });
  return creating;
}

export function CartProvider({ children }: { children: ReactNode }) {
  const cartId = useStoredValue(cartIdStore);
  const [loaded, setLoaded] = useState<Cart | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  // Id of the cart we already hold in state, so the effect below doesn't re-fetch (and overwrite) it
  const loadedIdRef = useRef<string | null>(null);

  const commit = useCallback((cart: Cart) => {
    loadedIdRef.current = cart.id;
    setLoaded(cart);
  }, []);

  // Load the saved cart when the page opens
  useEffect(() => {
    if (!cartId || loadedIdRef.current === cartId) return;
    let active = true;

    getCart(cartId)
      .then((cart) => {
        if (active) commit(cart);
      })
      .catch((e: unknown) => {
        if (!active) return;
        if (e instanceof ApiError && e.status === 404) {
          cartIdStore.clear(); // the saved id doesn't exist anymore
        } else {
          setError(messageOf(e));
        }
      });

    return () => {
      active = false;
    };
  }, [cartId, commit]);

  const run = useCallback(
    async (operation: (id: string) => Promise<Cart>) => {
      const ensureCartId = async (): Promise<string> => {
        const existing = cartIdStore.get();
        if (existing) return existing;
        const created = await createCartOnce();
        commit(created); // before saving the id, so the effect above skips its fetch
        cartIdStore.set(created.id);
        return created.id;
      };

      setBusy(true);
      setError(null);
      try {
        const id = await ensureCartId();
        try {
          commit(await operation(id));
        } catch (e) {
          // The saved cart is gone or was already turned into an order: start a fresh one and retry once
          const stale = e instanceof ApiError && (e.title === CART_NOT_FOUND || e.title === CART_ALREADY_CLOSED);
          if (!stale) throw e;
          cartIdStore.clear();
          commit(await operation(await ensureCartId()));
        }
      } catch (e) {
        setError(messageOf(e));
      } finally {
        setBusy(false);
      }
    },
    [commit],
  );

  const addItem = useCallback(
    (productId: string, quantity = 1) => run((id) => addCartItem(id, productId, quantity)),
    [run],
  );
  const setQuantity = useCallback(
    (productId: string, quantity: number) => run((id) => setCartItemQuantity(id, productId, quantity)),
    [run],
  );
  const removeItem = useCallback((productId: string) => run((id) => removeCartItem(id, productId)), [run]);
  const startNewCart = useCallback(() => {
    setError(null);
    cartIdStore.clear();
  }, []);
  const clearError = useCallback(() => setError(null), []);

  // A cart from a previous id must never be shown for the current one
  const cart = cartId !== null && loaded?.id === cartId ? loaded : null;
  const loading = cartId !== null && cart === null && error === null;
  const itemCount = cart?.status === "ACTIVE" ? cart.itemCount : 0;

  const value = useMemo<CartContextValue>(
    () => ({ cart, loading, busy, error, itemCount, addItem, setQuantity, removeItem, startNewCart, clearError }),
    [cart, loading, busy, error, itemCount, addItem, setQuantity, removeItem, startNewCart, clearError],
  );

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
}

export function useCart(): CartContextValue {
  const context = useContext(CartContext);
  if (context === null) throw new Error("useCart must be used inside <CartProvider>");
  return context;
}
