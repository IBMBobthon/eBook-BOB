// Browser storage for the login session, the guest cart id and the unpaid order.
// Tokens are kept in localStorage to keep this demo simple; a production app should prefer
// httpOnly cookies set by the backend (localStorage is readable by any script on the page).

const KEY = {
  access: 'eb_access',
  refresh: 'eb_refresh',
  user: 'eb_user',
  guest: 'eb_guest_session',
  pendingOrder: 'eb_pending_order',
  idemKey: 'eb_idempotency_key',
};

export function uuid() {
  if (globalThis.crypto && crypto.randomUUID) return crypto.randomUUID();
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    return (c === 'x' ? r : (r & 0x3) | 0x8).toString(16);
  });
}

function readJson(key) {
  try {
    return JSON.parse(localStorage.getItem(key));
  } catch {
    return null;
  }
}

export const session = {
  get accessToken() {
    return localStorage.getItem(KEY.access);
  },
  get refreshToken() {
    return localStorage.getItem(KEY.refresh);
  },
  get user() {
    return readJson(KEY.user);
  },
  get isLoggedIn() {
    return !!this.accessToken;
  },

  /** Stores the response of /auth/login or /auth/refresh. */
  save(auth) {
    localStorage.setItem(KEY.access, auth.accessToken);
    localStorage.setItem(KEY.refresh, auth.refreshToken);
    if (auth.user) localStorage.setItem(KEY.user, JSON.stringify(auth.user));
  },
  clear() {
    [KEY.access, KEY.refresh, KEY.user, KEY.pendingOrder, KEY.idemKey].forEach((k) => localStorage.removeItem(k));
  },

  /** Guest cart id sent as X-Session-Id (the backend allows 1 to 64 characters). */
  get guestId() {
    let id = localStorage.getItem(KEY.guest);
    if (!id) {
      id = 'web-' + uuid();
      localStorage.setItem(KEY.guest, id);
    }
    return id;
  },

  /**
   * The order that was created but not paid yet (the whole OrderResponse). The cart is already
   * checked out at that point, so the page needs it to let the customer retry the payment.
   */
  get pendingOrder() {
    return readJson(KEY.pendingOrder);
  },
  set pendingOrder(order) {
    if (order) localStorage.setItem(KEY.pendingOrder, JSON.stringify(order));
    else localStorage.removeItem(KEY.pendingOrder);
  },

  /** Idempotency-Key of the checkout in progress; reused after a network failure. */
  get idempotencyKey() {
    let key = localStorage.getItem(KEY.idemKey);
    if (!key) {
      key = uuid();
      localStorage.setItem(KEY.idemKey, key);
    }
    return key;
  },
  resetIdempotencyKey() {
    localStorage.removeItem(KEY.idemKey);
  },
};
