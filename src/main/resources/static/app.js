/*
 * E-Bookstore storefront: one script shared by all pages.
 * <body data-page="home|details|cart|checkout|confirmation"> selects the page logic at the bottom.
 *
 * Sections: 1 config · 2 session · 3 API client · 4 auth · 5 UI helpers · 6 layout · 7 pages
 */
(function () {
  'use strict';

  // ===================================================================== 1. CONFIG
  // Served by Spring Boot (http://localhost:8080/api/v1/index.html) the API is on the same origin.
  // Opened from anywhere else (file://, another dev server) the absolute URL is used; the backend
  // then must allow that origin in app.cors.allowed-origins.
  const API_BASE = location.pathname.indexOf('/api/v1/') === 0 ? '/api/v1' : 'http://localhost:8080/api/v1';

  const CONFIG = {
    LOCALE: 'en-IN',
    CURRENCY: 'INR',
    PAGE_SIZE: 12,
    MAX_QTY: 20, // the backend allows at most 20 copies of one book in a cart
    SHIPPING_FEE: 40, // preview only; the server calculates the real amount
    FREE_SHIPPING_THRESHOLD: 500,
    // The API has no "list categories" endpoint, so the chips are configured here.
    // The ids match the sample data of the "dev" profile.
    CATEGORIES: [
      { id: 1, name: 'Non-Fiction' },
      { id: 2, name: 'Self-Help' },
      { id: 3, name: 'Lifestyle' },
      { id: 4, name: 'Fiction' },
      { id: 5, name: 'Mystery' },
      { id: 6, name: 'Romance' },
    ],
  };

  const enc = encodeURIComponent;
  const EP = {
    books: '/books',
    bookSearch: '/books/search',
    book: (id) => `/books/${enc(id)}`,
    related: (id) => `/books/${enc(id)}/related`,
    categoryBooks: (id) => `/categories/${enc(id)}/books`,
    cart: '/cart',
    cartItems: '/cart/items',
    cartItem: (itemId) => `/cart/items/${enc(itemId)}`,
    addresses: '/addresses',
    orders: '/orders',
    payments: '/payments',
    paymentConfirmation: (id) => `/payments/${enc(id)}/confirmation`,
    login: '/auth/login',
    register: '/auth/register',
    refresh: '/auth/refresh',
    logout: '/auth/logout',
  };

  const PAYMENT_METHODS = [
    { id: 'CREDIT_CARD', label: 'Credit card', token: 'tok_visa_4242' },
    { id: 'DEBIT_CARD', label: 'Debit card', token: 'tok_debit_1111' },
    { id: 'UPI', label: 'UPI', token: 'tok_upi_demo' },
    { id: 'NET_BANKING', label: 'Net banking', token: 'tok_netbanking_demo' },
    { id: 'WALLET', label: 'Wallet', token: 'tok_wallet_demo' },
  ];

  // ===================================================================== 2. SESSION
  // Tokens live in localStorage to keep the demo simple. Any script on the page can read them;
  // a production app should use httpOnly cookies set by the backend.
  const KEY = {
    access: 'eb_access',
    refresh: 'eb_refresh',
    user: 'eb_user',
    guest: 'eb_guest_session',
    pendingOrder: 'eb_pending_order',
    idemKey: 'eb_idempotency_key',
  };

  function uuid() {
    if (window.crypto && crypto.randomUUID) return crypto.randomUUID();
    return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
      const r = (Math.random() * 16) | 0;
      return (c === 'x' ? r : (r & 0x3) | 0x8).toString(16);
    });
  }

  function readJson(key) {
    try {
      return JSON.parse(localStorage.getItem(key));
    } catch (e) {
      return null;
    }
  }

  const session = {
    get accessToken() { return localStorage.getItem(KEY.access); },
    get refreshToken() { return localStorage.getItem(KEY.refresh); },
    get user() { return readJson(KEY.user); },
    get isLoggedIn() { return !!this.accessToken; },
    /** Stores the response of /auth/login or /auth/refresh. */
    save(auth) {
      localStorage.setItem(KEY.access, auth.accessToken);
      localStorage.setItem(KEY.refresh, auth.refreshToken);
      if (auth.user) localStorage.setItem(KEY.user, JSON.stringify(auth.user));
    },
    clear() {
      [KEY.access, KEY.refresh, KEY.user, KEY.pendingOrder, KEY.idemKey].forEach((k) => localStorage.removeItem(k));
    },
    /** Guest cart id, sent as X-Session-Id (the backend accepts 1 to 64 characters). */
    get guestId() {
      let id = localStorage.getItem(KEY.guest);
      if (!id) {
        id = 'web-' + uuid();
        localStorage.setItem(KEY.guest, id);
      }
      return id;
    },
    /** The order that was created but not paid yet. The cart is already checked out by then. */
    get pendingOrder() { return readJson(KEY.pendingOrder); },
    set pendingOrder(order) {
      if (order) localStorage.setItem(KEY.pendingOrder, JSON.stringify(order));
      else localStorage.removeItem(KEY.pendingOrder);
    },
    /** Idempotency-Key of the checkout in progress; reused after a network failure so no second order is created. */
    get idempotencyKey() {
      let key = localStorage.getItem(KEY.idemKey);
      if (!key) {
        key = uuid();
        localStorage.setItem(KEY.idemKey, key);
      }
      return key;
    },
    resetIdempotencyKey() { localStorage.removeItem(KEY.idemKey); },
  };

  // ===================================================================== 3. API CLIENT
  class ApiError extends Error {
    constructor(status, problem) {
      super((problem && (problem.detail || problem.title)) || `Request failed (${status})`);
      this.status = status; // 0 = the server could not be reached
      this.problem = problem || null; // RFC 7807 problem, or the Payment body of an HTTP 402
      this.fieldErrors = (problem && problem.errors) || [];
    }
  }

  function buildUrl(path, query) {
    const url = new URL(API_BASE + path, location.href);
    Object.keys(query || {}).forEach((k) => {
      const v = query[k];
      if (v !== undefined && v !== null && v !== '') url.searchParams.set(k, v);
    });
    return url.toString();
  }

  async function toError(res) {
    let problem = null;
    try { problem = await res.json(); } catch (e) { /* empty body */ }
    return new ApiError(res.status, problem);
  }

  // Refresh tokens are single use, so concurrent refreshes share one request.
  let refreshing = null;
  function refreshTokens() {
    if (!refreshing) {
      refreshing = (async () => {
        const token = session.refreshToken;
        if (!token) throw new Error('No refresh token');
        const res = await fetch(buildUrl(EP.refresh), {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ refreshToken: token }),
        });
        if (!res.ok) throw new Error('Refresh failed');
        session.save(await res.json());
      })().finally(() => { refreshing = null; });
    }
    return refreshing;
  }

  /** True when the access token is unreadable or expires within 30 seconds. Only reads the claim; the server validates the token. */
  function accessTokenExpired() {
    try {
      const payload = JSON.parse(atob(session.accessToken.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
      return !payload.exp || payload.exp * 1000 < Date.now() + 30000;
    } catch (e) {
      return true;
    }
  }

  /**
   * @param {string} method
   * @param {string} path  path below API_BASE, for example "/books"
   * @param {{body?:any, query?:object, headers?:object, auth?:'auto'|'none'}} [opts]
   *        auth "none" never sends the bearer token (public catalogue, guest cart)
   */
  async function request(method, path, opts) {
    opts = opts || {};
    const auth = opts.auth || 'auto';
    const h = Object.assign({ Accept: 'application/json' }, opts.headers);
    if (opts.body !== undefined) h['Content-Type'] = 'application/json';
    if (path.indexOf('/cart') === 0) h['X-Session-Id'] = session.guestId;

    // Public endpoints such as /cart treat an expired token as "guest" instead of answering 401, so the
    // token is renewed BEFORE the call; otherwise a signed-in customer would suddenly see an empty guest cart.
    if (auth === 'auto' && session.accessToken && path.indexOf('/auth/') !== 0 && accessTokenExpired()) {
      try {
        await refreshTokens();
      } catch (e) {
        session.clear(); // refresh token expired or revoked: the customer has to sign in again
      }
    }
    if (auth === 'auto' && session.accessToken) h.Authorization = 'Bearer ' + session.accessToken;

    let res;
    try {
      res = await fetch(buildUrl(path, opts.query), {
        method,
        headers: h,
        body: opts.body !== undefined ? JSON.stringify(opts.body) : undefined,
      });
    } catch (e) {
      throw new ApiError(0, { detail: 'Cannot reach the server. Is the backend running?' });
    }

    if (res.status === 401 && auth === 'auto' && session.accessToken) {
      if (!opts._retried && session.refreshToken && path.indexOf('/auth/') !== 0) {
        if (res.body) res.body.cancel().catch(() => {}); // release the connection; the body is not needed
        try {
          await refreshTokens();
          return request(method, path, Object.assign({}, opts, { _retried: true }));
        } catch (e) { /* fall through to sign-out */ }
      }
      session.clear(); // the session is no longer valid
    }
    if (!res.ok) throw await toError(res);
    if (res.status === 204) return null;
    return res.json();
  }

  const api = {
    get: (path, opts) => request('GET', path, opts),
    post: (path, opts) => request('POST', path, opts),
    put: (path, opts) => request('PUT', path, opts),
    del: (path, opts) => request('DELETE', path, opts),
  };

  // ===================================================================== 4. AUTH
  /** After login, moves the books of the guest cart into the user's cart (the backend does not merge carts). */
  async function mergeGuestCart() {
    try {
      const guest = await api.get(EP.cart, { auth: 'none' });
      for (const item of guest.items || []) {
        try { await api.post(EP.cartItems, { body: { bookId: item.book.id, quantity: item.quantity } }); } catch (e) { /* e.g. not enough stock */ }
        try { await api.del(EP.cartItem(item.id), { auth: 'none' }); } catch (e) { /* ignore */ }
      }
    } catch (e) { /* merging is best effort */ }
  }

  async function login(email, password) {
    const auth = await api.post(EP.login, { body: { email, password }, auth: 'none' });
    session.save(auth);
    await mergeGuestCart();
    return auth.user;
  }

  async function register(data) {
    await api.post(EP.register, { body: data, auth: 'none' });
    return login(data.email, data.password);
  }

  async function logout() {
    const refreshToken = session.refreshToken;
    session.clear();
    if (refreshToken) {
      try { await api.post(EP.logout, { body: { refreshToken }, auth: 'none' }); } catch (e) { /* local session is gone either way */ }
    }
  }

  // ===================================================================== 5. UI HELPERS
  const $ = (selector, root) => (root || document).querySelector(selector);
  const $$ = (selector, root) => Array.from((root || document).querySelectorAll(selector));

  /** Escapes text before it is placed into an HTML string. All API data goes through this. */
  function esc(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
  }

  const MONEY = new Intl.NumberFormat(CONFIG.LOCALE, { style: 'currency', currency: CONFIG.CURRENCY });
  const fmtMoney = (n) => MONEY.format(Number(n || 0));

  function fmtDate(iso, withTime) {
    if (!iso) return '';
    const d = new Date(iso);
    return d.toLocaleString(CONFIG.LOCALE, withTime === false ? { dateStyle: 'medium' } : { dateStyle: 'medium', timeStyle: 'short' });
  }

  const titleCase = (s) => (s ? s.charAt(0) + s.slice(1).toLowerCase().replace(/_/g, ' ') : '');
  const authorsText = (book) => (book.authors || []).map((a) => a.name).join(', ');

  /** A generated cover, because the sample data has no cover images. */
  function placeholderCover(book) {
    const hue = (Number(book.id || 0) * 47 + 20) % 360;
    const lines = [];
    let line = '';
    String(book.title || '').split(/\s+/).forEach((word) => {
      if ((line + ' ' + word).trim().length > 15 && line) {
        lines.push(line);
        line = word;
      } else {
        line = (line + ' ' + word).trim();
      }
    });
    if (line) lines.push(line);
    const text = lines.slice(0, 5)
      .map((l, i) => `<text x="150" y="${130 + i * 40}" text-anchor="middle" font-family="Georgia,serif" font-size="30" fill="#fff">${esc(l)}</text>`)
      .join('');
    const svg =
      '<svg xmlns="http://www.w3.org/2000/svg" width="300" height="450" viewBox="0 0 300 450">' +
      `<rect width="300" height="450" fill="hsl(${hue},45%,32%)"/>` +
      '<rect x="16" y="16" width="268" height="418" fill="none" stroke="rgba(255,255,255,.55)" stroke-width="2"/>' +
      `${text}<text x="150" y="405" text-anchor="middle" font-family="Arial,sans-serif" font-size="18" fill="rgba(255,255,255,.85)">${esc(authorsText(book))}</text></svg>`;
    return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);
  }

  function coverImg(book, cls) {
    const fallback = placeholderCover(book);
    return `<img class="${cls || ''}" src="${esc(book.coverUrl || fallback)}" data-fallback="${esc(fallback)}" alt="Cover of ${esc(book.title)}" loading="lazy">`;
  }

  function starsHtml(rating, count) {
    const r = Math.round(Number(rating || 0));
    return `<span class="stars" role="img" aria-label="Rated ${Number(rating || 0).toFixed(1)} out of 5">${'★'.repeat(r)}${'☆'.repeat(5 - r)}</span>` +
      `<span class="small text-muted ms-1">${Number(rating || 0).toFixed(1)}${count != null ? ` (${count})` : ''}</span>`;
  }

  function discountPercent(book) {
    const mrp = Number(book.mrp);
    const sale = Number(book.salePrice);
    return mrp > sale ? Math.round(((mrp - sale) / mrp) * 100) : 0;
  }

  function priceHtml(book, big) {
    const pct = discountPercent(book);
    return `<span class="${big ? 'fs-3' : ''} fw-bold">${fmtMoney(book.salePrice)}</span>` +
      (pct ? ` <s class="text-muted small ms-1">${fmtMoney(book.mrp)}</s> <span class="badge text-bg-success ms-1">${pct}% off</span>` : '');
  }

  function bookCard(book) {
    const href = `book-details.html?id=${enc(book.id)}`;
    return `
      <div class="col">
        <article class="card h-100 book-card shadow-sm">
          <a href="${href}" class="cover-wrap" tabindex="-1" aria-hidden="true">${coverImg(book, 'card-img-top')}</a>
          <div class="card-body d-flex flex-column pb-2">
            <h2 class="h6 card-title title-clamp mb-1"><a class="text-decoration-none text-reset" href="${href}">${esc(book.title)}</a></h2>
            <div class="small text-muted text-truncate">${esc(authorsText(book))}</div>
            <div class="my-1">${starsHtml(book.avgRating, book.ratingCount)}</div>
            <div class="mt-auto pt-1">${priceHtml(book)}</div>
          </div>
          <div class="card-footer bg-transparent border-0 pt-0 pb-3">
            ${book.inStock
              ? `<button type="button" class="btn btn-primary btn-sm w-100" data-add-to-cart="${esc(book.id)}">Add to cart</button>`
              : '<button type="button" class="btn btn-outline-secondary btn-sm w-100" disabled>Out of stock</button>'}
          </div>
        </article>
      </div>`;
  }

  const spinnerHtml = (text) =>
    `<div class="text-center text-muted py-5" role="status"><div class="spinner-border spinner-border-sm me-2" aria-hidden="true"></div>${esc(text || 'Loading…')}</div>`;

  const alertHtml = (message, type) => `<div class="alert alert-${type || 'danger'}" role="alert">${esc(message)}</div>`;

  function errorMessage(err) {
    if (err instanceof ApiError) {
      const fields = (err.fieldErrors || []).map((e) => `${e.field}: ${e.message}`);
      return fields.length ? `${err.message} (${fields.join('; ')})` : err.message;
    }
    return err && err.message ? err.message : 'Something went wrong';
  }

  /** Error panel with an optional "Try again" button (give it the id of the button). */
  function errorPanel(err, retryId) {
    return `<div class="alert alert-danger d-flex justify-content-between align-items-center" role="alert">
      <span>${esc(errorMessage(err))}</span>
      ${retryId ? `<button type="button" class="btn btn-sm btn-outline-danger ms-3" id="${retryId}">Try again</button>` : ''}
    </div>`;
  }

  /** @param {{label:string, href:string}} [action] optional link shown inside the toast */
  function toast(message, type, action) {
    type = type || 'success';
    const holder = $('#toast-holder');
    if (!holder) return;
    const el = document.createElement('div');
    el.className = `toast align-items-center text-bg-${type} border-0`;
    el.setAttribute('role', type === 'danger' ? 'alert' : 'status');
    el.innerHTML = `<div class="d-flex"><div class="toast-body">${esc(message)}${action ? ` <a class="fw-semibold text-white" href="${esc(action.href)}">${esc(action.label)}</a>` : ''}</div>
      <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast" aria-label="Close"></button></div>`;
    holder.appendChild(el);
    el.addEventListener('hidden.bs.toast', () => el.remove());
    new bootstrap.Toast(el, { delay: 3500 }).show();
  }

  // ---- cart helpers
  function setCartCount(count) {
    const badge = $('#cart-badge');
    if (!badge) return;
    const changed = badge.textContent !== String(count);
    badge.textContent = count;
    badge.classList.toggle('d-none', !count);
    if (changed && count) {
      badge.classList.remove('badge-pulse');
      void badge.offsetWidth; // restart the CSS animation
      badge.classList.add('badge-pulse');
    }
  }

  async function refreshCartBadge() {
    try {
      const cart = await api.get(EP.cart);
      setCartCount(cart.itemCount || 0);
    } catch (e) {
      setCartCount(0);
    }
  }

  /** Adds copies of a book to the cart and updates the badge. Returns the cart, or null on failure. */
  async function addToCart(bookId, quantity) {
    try {
      const cart = await api.post(EP.cartItems, { body: { bookId: Number(bookId), quantity: quantity || 1 } });
      setCartCount(cart.itemCount || 0);
      toast('Added to your cart.', 'success', { label: 'View cart', href: 'cart.html' });
      return cart;
    } catch (err) {
      toast(errorMessage(err), 'danger');
      return null;
    }
  }

  // ===================================================================== 6. LAYOUT
  function headerHtml(active) {
    const user = session.user;
    const link = (href, label, key) =>
      `<li class="nav-item"><a class="nav-link${active === key ? ' active' : ''}" href="${href}"${active === key ? ' aria-current="page"' : ''}>${label}</a></li>`;
    return `
    <nav class="navbar navbar-expand-lg navbar-dark bg-dark sticky-top">
      <div class="container">
        <a class="navbar-brand" href="index.html">E-Bookstore</a>
        <button class="navbar-toggler" type="button" data-bs-toggle="collapse" data-bs-target="#main-nav" aria-controls="main-nav" aria-expanded="false" aria-label="Toggle navigation">
          <span class="navbar-toggler-icon"></span>
        </button>
        <div class="collapse navbar-collapse" id="main-nav">
          <form class="d-flex flex-grow-1 my-2 my-lg-0 mx-lg-4" role="search" id="nav-search">
            <input class="form-control me-2" type="search" name="q" minlength="2" maxlength="100" placeholder="Search books" aria-label="Search books">
            <button class="btn btn-outline-light" type="submit">Search</button>
          </form>
          <ul class="navbar-nav ms-auto align-items-lg-center">
            ${link('index.html', 'Home', 'home')}
            <li class="nav-item">
              <a class="nav-link${active === 'cart' ? ' active' : ''}" href="cart.html">Cart
                <span class="badge rounded-pill text-bg-warning d-none" id="cart-badge">0</span></a>
            </li>
            <li class="nav-item ms-lg-2">
              ${session.isLoggedIn
                ? `<div class="dropdown">
                     <button class="btn btn-outline-light btn-sm dropdown-toggle" type="button" data-bs-toggle="dropdown" aria-expanded="false">${esc(user ? user.firstName : 'Account')}</button>
                     <ul class="dropdown-menu dropdown-menu-end">
                       <li><span class="dropdown-item-text small text-muted">${esc(user ? user.email : '')}</span></li>
                       <li><hr class="dropdown-divider"></li>
                       <li><button class="dropdown-item" type="button" id="logout-btn">Sign out</button></li>
                     </ul>
                   </div>`
                : '<button class="btn btn-warning btn-sm" type="button" id="login-btn">Sign in</button>'}
            </li>
          </ul>
        </div>
      </div>
    </nav>`;
  }

  const FOOTER_HTML = '<div class="container py-3 small text-muted text-center">E-Bookstore demo storefront · Bootstrap 5 · Spring Boot API</div>';

  const AUTH_MODAL_HTML = `
  <div class="modal fade" id="auth-modal" tabindex="-1" aria-labelledby="auth-title" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
      <div class="modal-content">
        <div class="modal-header">
          <h2 class="modal-title fs-5" id="auth-title">Welcome to E-Bookstore</h2>
          <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
        </div>
        <div class="modal-body">
          <ul class="nav nav-tabs mb-3" role="tablist">
            <li class="nav-item" role="presentation"><button class="nav-link active" id="tab-login" data-bs-toggle="tab" data-bs-target="#pane-login" type="button" role="tab">Sign in</button></li>
            <li class="nav-item" role="presentation"><button class="nav-link" id="tab-register" data-bs-toggle="tab" data-bs-target="#pane-register" type="button" role="tab">Create account</button></li>
          </ul>
          <div id="auth-alert"></div>
          <div class="tab-content">
            <div class="tab-pane fade show active" id="pane-login" role="tabpanel">
              <form id="login-form" novalidate>
                <div class="mb-3"><label class="form-label" for="login-email">Email</label>
                  <input class="form-control" id="login-email" name="email" type="email" autocomplete="email" required></div>
                <div class="mb-3"><label class="form-label" for="login-password">Password</label>
                  <input class="form-control" id="login-password" name="password" type="password" autocomplete="current-password" required></div>
                <button class="btn btn-primary w-100" type="submit">Sign in</button>
                <p class="small text-muted mt-3 mb-0">Demo account (backend dev profile): asha.rao@example.com / Password@123</p>
              </form>
            </div>
            <div class="tab-pane fade" id="pane-register" role="tabpanel">
              <form id="register-form" novalidate>
                <div class="row g-2">
                  <div class="col-6"><label class="form-label" for="reg-first">First name</label>
                    <input class="form-control" id="reg-first" name="firstName" maxlength="100" autocomplete="given-name" required></div>
                  <div class="col-6"><label class="form-label" for="reg-last">Last name</label>
                    <input class="form-control" id="reg-last" name="lastName" maxlength="100" autocomplete="family-name"></div>
                </div>
                <div class="my-2"><label class="form-label" for="reg-email">Email</label>
                  <input class="form-control" id="reg-email" name="email" type="email" autocomplete="email" required></div>
                <div class="mb-2"><label class="form-label" for="reg-phone">Phone (optional)</label>
                  <input class="form-control" id="reg-phone" name="phone" type="tel" pattern="^\\+?[0-9]{7,15}$" placeholder="+919800000000" autocomplete="tel"></div>
                <div class="mb-3"><label class="form-label" for="reg-password">Password (8 to 72 characters)</label>
                  <input class="form-control" id="reg-password" name="password" type="password" minlength="8" maxlength="72" autocomplete="new-password" required></div>
                <button class="btn btn-primary w-100" type="submit">Create account</button>
              </form>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>`;

  let authModal = null;
  let authResolve = null;

  function finishAuth(ok) {
    const resolve = authResolve;
    authResolve = null;
    if (ok) authModal.hide();
    if (resolve) resolve(ok);
  }

  function bindAuthForm(form, action) {
    form.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const alertBox = $('#auth-alert');
      alertBox.innerHTML = '';
      form.classList.add('was-validated');
      if (!form.checkValidity()) return;
      const button = $('button[type=submit]', form);
      button.disabled = true;
      try {
        const data = Object.fromEntries(new FormData(form).entries());
        Object.keys(data).forEach((k) => { if (data[k] === '') delete data[k]; });
        await action(data);
        form.reset();
        form.classList.remove('was-validated');
        finishAuth(true);
      } catch (err) {
        alertBox.innerHTML = alertHtml(errorMessage(err));
      } finally {
        button.disabled = false;
      }
    });
  }

  /** Opens the sign-in dialog. Resolves to true after a successful sign-in, false when it is closed. */
  function openAuth(tab) {
    return new Promise((resolve) => {
      if (authResolve) authResolve(false);
      authResolve = resolve;
      $('#auth-alert').innerHTML = '';
      bootstrap.Tab.getOrCreateInstance($('#tab-' + (tab || 'login'))).show();
      authModal.show();
    });
  }

  /** Renders navbar, footer and dialogs and wires the shared behaviour. Runs once per page. */
  async function initLayout(active) {
    $('#site-header').innerHTML = headerHtml(active);
    $('#site-footer').innerHTML = FOOTER_HTML;
    document.body.insertAdjacentHTML('beforeend', `${AUTH_MODAL_HTML}<div class="toast-container position-fixed bottom-0 end-0 p-3" id="toast-holder"></div>`);

    authModal = new bootstrap.Modal($('#auth-modal'));
    $('#auth-modal').addEventListener('hidden.bs.modal', () => { if (authResolve) finishAuth(false); });
    bindAuthForm($('#login-form'), (d) => login(d.email, d.password));
    bindAuthForm($('#register-form'), (d) => register(d));

    const search = $('#nav-search');
    search.q.value = new URLSearchParams(location.search).get('q') || '';
    search.addEventListener('submit', (ev) => {
      ev.preventDefault();
      const q = search.q.value.trim();
      if (q.length >= 2) location.href = `index.html?q=${enc(q)}`;
    });

    const loginBtn = $('#login-btn');
    if (loginBtn) loginBtn.addEventListener('click', async () => { if (await openAuth()) location.reload(); });
    const logoutBtn = $('#logout-btn');
    if (logoutBtn) logoutBtn.addEventListener('click', async () => { await logout(); location.href = 'index.html'; });

    // "Add to cart" buttons rendered anywhere on the page
    document.addEventListener('click', async (ev) => {
      const btn = ev.target.closest('[data-add-to-cart]');
      if (!btn) return;
      btn.disabled = true;
      await addToCart(btn.dataset.addToCart, 1);
      btn.disabled = false;
    });

    // a cover that fails to load is replaced by the generated one
    document.addEventListener('error', (ev) => {
      const img = ev.target;
      if (img instanceof HTMLImageElement && img.dataset.fallback) {
        const fallback = img.dataset.fallback;
        delete img.dataset.fallback;
        img.src = fallback;
      }
    }, true);

    await refreshCartBadge();
  }

  // ===================================================================== 7. PAGES

  // ---------------------------------------------------------------- index.html
  function homePage() {
    const params = new URLSearchParams(location.search);
    const state = {
      q: params.get('q') || '',
      categoryId: params.get('category') || '',
      sort: params.get('sort') || 'relevance',
      page: Math.max(0, Number(params.get('page')) || 0),
    };

    function syncUrl() {
      const p = new URLSearchParams();
      if (state.q) p.set('q', state.q);
      if (state.categoryId) p.set('category', state.categoryId);
      if (state.sort !== 'relevance') p.set('sort', state.sort);
      if (state.page) p.set('page', state.page);
      history.replaceState(null, '', p.toString() ? '?' + p : location.pathname);
    }

    function renderChips() {
      const chip = (id, name) =>
        `<button type="button" class="btn btn-sm ${String(id) === String(state.categoryId) && !state.q ? 'btn-dark' : 'btn-outline-dark'}" data-category="${esc(id)}">${esc(name)}</button>`;
      $('#category-chips').innerHTML = chip('', 'All') + CONFIG.CATEGORIES.map((c) => chip(c.id, c.name)).join('');
    }

    function renderPagination(totalPages) {
      const nav = $('#pagination');
      if (totalPages <= 1) {
        nav.innerHTML = '';
        return;
      }
      const item = (label, page, o) => {
        o = o || {};
        return `<li class="page-item${o.disabled ? ' disabled' : ''}${o.active ? ' active' : ''}">
          <button type="button" class="page-link" data-page="${page}"${o.disabled ? ' tabindex="-1"' : ''}${o.active ? ' aria-current="page"' : ''}>${label}</button></li>`;
      };
      const first = Math.max(0, Math.min(state.page - 2, totalPages - 5));
      const last = Math.min(totalPages - 1, first + 4);
      let html = item('Previous', state.page - 1, { disabled: state.page === 0 });
      for (let p = first; p <= last; p++) html += item(p + 1, p, { active: p === state.page });
      html += item('Next', state.page + 1, { disabled: state.page >= totalPages - 1 });
      nav.innerHTML = `<ul class="pagination justify-content-center flex-wrap">${html}</ul>`;
    }

    async function load() {
      const list = $('#book-list');
      list.innerHTML = spinnerHtml('Loading books…');
      const searching = state.q.length >= 2;
      const category = CONFIG.CATEGORIES.find((c) => String(c.id) === String(state.categoryId));
      $('#list-title').textContent = searching ? `Results for “${state.q}”` : state.categoryId ? (category ? category.name : 'Books') : 'All books';
      $('#hero').classList.toggle('d-none', searching || !!state.categoryId || state.page > 0);
      $('#sort').disabled = searching; // search results are ordered by relevance by the API
      $('#sort').value = state.sort;
      renderChips();
      syncUrl();

      try {
        const query = { page: state.page, size: CONFIG.PAGE_SIZE };
        let data;
        if (searching) data = await api.get(EP.bookSearch, { auth: 'none', query: Object.assign({}, query, { q: state.q }) });
        else if (state.categoryId) data = await api.get(EP.categoryBooks(state.categoryId), { auth: 'none', query: Object.assign({}, query, { sort: state.sort }) });
        else data = await api.get(EP.books, { auth: 'none', query: Object.assign({}, query, { sort: state.sort }) });

        if (!data.content.length) {
          list.innerHTML = `<div class="text-center text-muted py-5">No books found.${searching ? ' Try a different search.' : ''}</div>`;
          renderPagination(0);
          return;
        }
        list.innerHTML = `<div class="row row-cols-2 row-cols-md-3 row-cols-lg-4 row-cols-xl-6 g-3">${data.content.map(bookCard).join('')}</div>
          <p class="text-muted small mt-3 mb-0">Showing ${data.content.length} of ${data.totalElements} books</p>`;
        renderPagination(data.totalPages);
      } catch (err) {
        list.innerHTML = errorPanel(err, 'retry-load');
        $('#retry-load').addEventListener('click', load);
        renderPagination(0);
      }
    }

    $('#category-chips').addEventListener('click', (ev) => {
      const btn = ev.target.closest('[data-category]');
      if (!btn) return;
      state.categoryId = btn.dataset.category;
      state.q = '';
      state.page = 0;
      load();
    });
    $('#sort').addEventListener('change', (ev) => {
      state.sort = ev.target.value;
      state.page = 0;
      load();
    });
    $('#pagination').addEventListener('click', (ev) => {
      const btn = ev.target.closest('[data-page]');
      if (!btn) return;
      state.page = Number(btn.dataset.page);
      load();
      window.scrollTo({ top: 0, behavior: 'smooth' });
    });
    load();
  }

  // ---------------------------------------------------------------- book-details.html
  function detailsPage() {
    const id = new URLSearchParams(location.search).get('id');

    function detailHtml(b) {
      const maxQty = Math.min(CONFIG.MAX_QTY, Math.max(b.stockQty, 1));
      const facts = [
        ['Publisher', b.publisher],
        ['Language', b.language],
        ['Format', titleCase(b.format)],
        ['Pages', b.pages],
        ['Published', b.publishedOn ? fmtDate(b.publishedOn, false) : ''],
        ['ISBN', b.isbn],
      ].filter((f) => f[1]);

      return `
        <div class="row g-4 g-lg-5">
          <div class="col-12 col-md-5 col-lg-4"><div class="detail-cover-box mx-auto">${coverImg(b, 'detail-cover')}</div></div>
          <div class="col-12 col-md-7 col-lg-8">
            ${b.category ? `<a class="badge text-bg-secondary text-decoration-none mb-2" href="index.html?category=${enc(b.category.id)}">${esc(b.category.name)}</a>` : ''}
            <h1 class="h2">${esc(b.title)}</h1>
            <p class="text-muted mb-2">by ${esc(authorsText(b)) || 'Unknown author'}</p>
            <div class="mb-3">${starsHtml(b.avgRating, b.ratingCount)}</div>
            <div class="mb-3">${priceHtml(b, true)}</div>
            <p class="mb-3">${b.inStock
              ? (b.stockQty <= 5 ? `<span class="text-warning-emphasis fw-semibold">Only ${esc(b.stockQty)} left in stock</span>` : '<span class="text-success fw-semibold">In stock</span>')
              : '<span class="text-danger fw-semibold">Out of stock</span>'}</p>

            <div class="d-flex flex-wrap align-items-end gap-3 mb-4">
              <div>
                <label class="form-label small mb-1" for="qty">Quantity</label>
                <input class="form-control" style="width:5.5rem" id="qty" type="number" min="1" max="${maxQty}" value="1"${b.inStock ? '' : ' disabled'}>
              </div>
              <button type="button" class="btn btn-primary btn-lg" id="add-btn"${b.inStock ? '' : ' disabled'}>Add to cart</button>
              <button type="button" class="btn btn-outline-dark btn-lg" id="buy-btn"${b.inStock ? '' : ' disabled'}>Buy now</button>
            </div>

            <h2 class="h5">About this book</h2>
            <p style="white-space:pre-line">${esc(b.description || 'No description available.')}</p>
            <dl class="row small mb-0">
              ${facts.map((f) => `<dt class="col-4 col-sm-3 text-muted fw-normal">${esc(f[0])}</dt><dd class="col-8 col-sm-9">${esc(f[1])}</dd>`).join('')}
            </dl>
          </div>
        </div>`;
    }

    function readQty(max) {
      const input = $('#qty');
      const n = Math.floor(Number(input.value));
      if (!Number.isFinite(n) || n < 1 || n > max) {
        input.classList.add('is-invalid');
        toast(`Choose between 1 and ${max} copies`, 'warning');
        return null;
      }
      input.classList.remove('is-invalid');
      return n;
    }

    async function loadRelated() {
      try {
        const related = await api.get(EP.related(id), { auth: 'none', query: { limit: 6 } });
        if (!related.length) return;
        $('#related').innerHTML = `<div class="row row-cols-2 row-cols-md-3 row-cols-lg-6 g-3">${related.map(bookCard).join('')}</div>`;
        $('#related-section').hidden = false;
      } catch (e) { /* related books are optional */ }
    }

    async function load() {
      const box = $('#book');
      if (!id || !/^[0-9]+$/.test(id)) {
        box.innerHTML = '<div class="alert alert-warning">No book selected. <a href="index.html">Back to the catalogue</a></div>';
        return;
      }
      box.innerHTML = spinnerHtml('Loading book…');
      try {
        const book = await api.get(EP.book(id), { auth: 'none' });
        document.title = `${book.title} – E-Bookstore`;
        $('#breadcrumb').innerHTML = `<li class="breadcrumb-item"><a href="index.html">Home</a></li>
          ${book.category ? `<li class="breadcrumb-item"><a href="index.html?category=${enc(book.category.id)}">${esc(book.category.name)}</a></li>` : ''}
          <li class="breadcrumb-item active" aria-current="page">${esc(book.title)}</li>`;
        box.innerHTML = detailHtml(book);

        const max = Math.min(CONFIG.MAX_QTY, book.stockQty);
        $('#add-btn').addEventListener('click', async (ev) => {
          const qty = readQty(max);
          if (!qty) return;
          ev.target.disabled = true;
          await addToCart(book.id, qty);
          ev.target.disabled = false;
        });
        $('#buy-btn').addEventListener('click', async (ev) => {
          const qty = readQty(max);
          if (!qty) return;
          ev.target.disabled = true;
          const cart = await addToCart(book.id, qty);
          if (cart) location.href = 'cart.html';
          else ev.target.disabled = false;
        });
        loadRelated();
      } catch (err) {
        box.innerHTML = err.status === 404
          ? '<div class="alert alert-warning">This book does not exist. <a href="index.html">Back to the catalogue</a></div>'
          : errorPanel(err, 'retry-load');
        const retry = $('#retry-load');
        if (retry) retry.addEventListener('click', load);
      }
    }
    load();
  }

  // ---------------------------------------------------------------- cart.html
  function cartPage() {
    let cart = null;

    /** Shipping preview only; the backend calculates the real amount when the order is created. */
    const shippingEstimate = (subtotal) => (Number(subtotal) >= CONFIG.FREE_SHIPPING_THRESHOLD || Number(subtotal) === 0 ? 0 : CONFIG.SHIPPING_FEE);

    function itemRow(item) {
      const b = item.book;
      const max = Math.min(CONFIG.MAX_QTY, b.inStock ? CONFIG.MAX_QTY : item.quantity);
      return `
        <div class="card mb-3" data-item="${esc(item.id)}">
          <div class="card-body">
            <div class="row g-3 align-items-center">
              <div class="col-3 col-sm-2 col-md-1"><a href="book-details.html?id=${enc(b.id)}">${coverImg(b, 'cart-thumb w-100')}</a></div>
              <div class="col-9 col-sm-10 col-md-5">
                <h2 class="h6 mb-1"><a class="text-decoration-none text-reset" href="book-details.html?id=${enc(b.id)}">${esc(b.title)}</a></h2>
                <div class="small text-muted">${esc(authorsText(b))}</div>
                <div class="small mt-1">${fmtMoney(item.unitPrice)} each</div>
                ${b.inStock ? '' : '<div class="small text-danger">Currently out of stock</div>'}
              </div>
              <div class="col-6 col-md-3">
                <div class="input-group input-group-sm qty-stepper" role="group" aria-label="Quantity of ${esc(b.title)}">
                  <button class="btn btn-outline-secondary" type="button" data-qty-change="-1" aria-label="Decrease quantity"${item.quantity <= 1 ? ' disabled' : ''}>−</button>
                  <input class="form-control" type="number" inputmode="numeric" min="1" max="${max}" value="${esc(item.quantity)}" data-qty-input aria-label="Quantity">
                  <button class="btn btn-outline-secondary" type="button" data-qty-change="1" aria-label="Increase quantity"${item.quantity >= max ? ' disabled' : ''}>+</button>
                </div>
              </div>
              <div class="col-6 col-md-3 text-end">
                <div class="fw-bold">${fmtMoney(item.lineTotal)}</div>
                <button type="button" class="btn btn-link btn-sm text-danger p-0" data-remove>Remove</button>
              </div>
            </div>
          </div>
        </div>`;
    }

    function render() {
      const box = $('#cart');
      if (!cart.items || !cart.items.length) {
        box.innerHTML = `<div class="text-center py-5"><p class="fs-5 text-muted">Your cart is empty.</p>
          <a class="btn btn-primary" href="index.html">Browse books</a></div>`;
        return;
      }
      const subtotal = Number(cart.subtotal);
      const shipping = shippingEstimate(subtotal);
      const missing = CONFIG.FREE_SHIPPING_THRESHOLD - subtotal;
      box.innerHTML = `
        <div class="row g-4">
          <div class="col-lg-8">${cart.items.map(itemRow).join('')}</div>
          <div class="col-lg-4">
            <div class="card sticky-summary"><div class="card-body">
              <h2 class="h5 mb-3">Order summary</h2>
              <dl class="row mb-2">
                <dt class="col-7 fw-normal">Items (${esc(cart.itemCount)})</dt><dd class="col-5 text-end mb-1">${fmtMoney(subtotal)}</dd>
                <dt class="col-7 fw-normal">Shipping (estimate)</dt><dd class="col-5 text-end mb-1">${shipping ? fmtMoney(shipping) : 'Free'}</dd>
              </dl>
              ${missing > 0 ? `<p class="small text-muted">Add ${fmtMoney(missing)} more for free shipping.</p>` : ''}
              <hr>
              <div class="d-flex justify-content-between fw-bold fs-5 mb-3"><span>Total (estimate)</span><span>${fmtMoney(subtotal + shipping)}</span></div>
              <button type="button" class="btn btn-primary w-100 btn-lg" id="checkout-btn">Proceed to checkout</button>
              <a class="btn btn-link w-100 mt-1" href="index.html">Continue shopping</a>
            </div></div>
          </div>
        </div>`;
    }

    async function load() {
      $('#cart').innerHTML = spinnerHtml('Loading your cart…');
      try {
        cart = await api.get(EP.cart);
        setCartCount(cart.itemCount || 0);
        render();
      } catch (err) {
        $('#cart').innerHTML = errorPanel(err, 'retry-load');
        $('#retry-load').addEventListener('click', load);
      }
    }

    async function mutate(action, successMessage) {
      const box = $('#cart');
      box.setAttribute('aria-busy', 'true');
      box.style.opacity = '0.6';
      try {
        cart = await action();
        setCartCount(cart.itemCount || 0);
        if (successMessage) toast(successMessage);
      } catch (err) {
        toast(errorMessage(err), 'danger');
        try {
          cart = await api.get(EP.cart); // show what the server really has
          setCartCount(cart.itemCount || 0);
        } catch (e) { /* keep the old view */ }
      } finally {
        box.removeAttribute('aria-busy');
        box.style.opacity = '';
        render();
      }
    }

    function updateQuantity(itemId, quantity) {
      if (!Number.isInteger(quantity) || quantity < 1 || quantity > CONFIG.MAX_QTY) {
        toast(`Choose between 1 and ${CONFIG.MAX_QTY} copies`, 'warning');
        return render();
      }
      return mutate(() => api.put(EP.cartItem(itemId), { body: { quantity } }));
    }

    $('#cart').addEventListener('click', async (ev) => {
      const row = ev.target.closest('[data-item]');
      if (row && ev.target.closest('[data-remove]')) {
        return mutate(() => api.del(EP.cartItem(row.dataset.item)), 'Removed from your cart');
      }
      const step = ev.target.closest('[data-qty-change]');
      if (row && step) {
        return updateQuantity(row.dataset.item, Number($('[data-qty-input]', row).value) + Number(step.dataset.qtyChange));
      }
      if (ev.target.closest('#checkout-btn')) {
        if (!session.isLoggedIn && !(await openAuth())) return;
        location.href = 'checkout.html';
      }
    });
    $('#cart').addEventListener('change', (ev) => {
      const input = ev.target.closest('[data-qty-input]');
      if (input) updateQuantity(input.closest('[data-item]').dataset.item, Number(input.value));
    });
    load();
  }

  // ---------------------------------------------------------------- checkout.html
  function checkoutPage() {
    const view = $('#checkout');
    let cart = null;
    let addresses = [];
    let pending = null; // an order that exists but is not paid yet

    const shipping = (subtotal) => (Number(subtotal) >= CONFIG.FREE_SHIPPING_THRESHOLD ? 0 : CONFIG.SHIPPING_FEE);

    function addressCard(a, checked) {
      const lines = [a.line1, a.line2, a.landmark, `${a.city}, ${a.state} ${a.postalCode}`, a.countryCode].filter(Boolean);
      return `
        <label class="list-group-item d-flex gap-3 align-items-start">
          <input class="form-check-input mt-1" type="radio" name="address" value="${esc(a.id)}"${checked ? ' checked' : ''} required>
          <span>
            <span class="fw-semibold">${esc(a.fullName)}</span>
            ${a.label ? `<span class="badge text-bg-light border ms-1">${esc(a.label)}</span>` : ''}
            ${a.isDefault ? '<span class="badge text-bg-primary ms-1">Default</span>' : ''}
            <span class="d-block small text-muted">${lines.map(esc).join('<br>')}</span>
            <span class="d-block small text-muted">Phone: ${esc(a.phone)}</span>
          </span>
        </label>`;
    }

    // Not a <form>: it sits inside the payment form, and browsers drop nested forms.
    const ADDRESS_FORM = `
      <div id="address-form" class="border rounded p-3 mt-3 bg-light">
        <h3 class="h6">New delivery address</h3>
        <div class="row g-2">
          <div class="col-sm-6"><label class="form-label small" for="a-name">Full name</label><input class="form-control" id="a-name" name="fullName" maxlength="150" required></div>
          <div class="col-sm-6"><label class="form-label small" for="a-phone">Phone</label><input class="form-control" id="a-phone" name="phone" pattern="^\\+?[0-9]{7,15}$" placeholder="+919800000000" required>
            <div class="invalid-feedback">7 to 15 digits, optionally starting with +</div></div>
          <div class="col-12"><label class="form-label small" for="a-line1">Address line 1</label><input class="form-control" id="a-line1" name="line1" maxlength="255" required></div>
          <div class="col-sm-6"><label class="form-label small" for="a-line2">Address line 2</label><input class="form-control" id="a-line2" name="line2" maxlength="255"></div>
          <div class="col-sm-6"><label class="form-label small" for="a-landmark">Landmark</label><input class="form-control" id="a-landmark" name="landmark" maxlength="255"></div>
          <div class="col-sm-4"><label class="form-label small" for="a-city">City</label><input class="form-control" id="a-city" name="city" maxlength="100" required></div>
          <div class="col-sm-4"><label class="form-label small" for="a-state">State</label><input class="form-control" id="a-state" name="state" maxlength="100" required></div>
          <div class="col-sm-4"><label class="form-label small" for="a-postal">Postal code</label><input class="form-control" id="a-postal" name="postalCode" maxlength="12" required></div>
          <div class="col-sm-6"><label class="form-label small" for="a-label">Label (Home, Office…)</label><input class="form-control" id="a-label" name="label" maxlength="30"></div>
          <div class="col-sm-6 d-flex align-items-end"><div class="form-check"><input class="form-check-input" type="checkbox" id="a-default" name="isDefault"><label class="form-check-label" for="a-default">Make this my default address</label></div></div>
        </div>
        <div id="address-alert" class="mt-2"></div>
        <div class="mt-3 d-flex gap-2"><button class="btn btn-primary btn-sm" type="button" id="address-save">Save address</button>
          <button class="btn btn-outline-secondary btn-sm" type="button" id="address-cancel">Cancel</button></div>
      </div>`;

    function paymentPane() {
      return `
        <fieldset class="mb-3">
          <legend class="h6">Payment method</legend>
          <div class="d-flex flex-wrap gap-2" role="radiogroup">
            ${PAYMENT_METHODS.map((m, i) => `
              <input class="btn-check" type="radio" name="method" id="m-${m.id}" value="${m.id}"${i === 0 ? ' checked' : ''}>
              <label class="btn btn-outline-dark btn-sm" for="m-${m.id}">${m.label}</label>`).join('')}
          </div>
        </fieldset>
        <div class="mb-2">
          <label class="form-label small" for="token">Demo payment token</label>
          <input class="form-control" id="token" name="token" maxlength="200" value="${PAYMENT_METHODS[0].token}" required>
          <div class="form-text">This store never handles card numbers. A real gateway would turn the card or UPI details into a
            single-use token in the browser; this demo uses a mock gateway that accepts any token.</div>
        </div>
        <div class="form-check">
          <input class="form-check-input" type="checkbox" id="simulate-fail">
          <label class="form-check-label small" for="simulate-fail">Simulate a declined payment (test the retry flow)</label>
        </div>`;
    }

    function summaryHtml(s) {
      return `
        <div class="card sticky-summary"><div class="card-body">
          <h2 class="h5 mb-3">${s.orderNumber ? `Order ${esc(s.orderNumber)}` : 'Order summary'}</h2>
          <ul class="list-unstyled small mb-3">
            ${s.items.map((i) => `<li class="d-flex justify-content-between gap-2 mb-1"><span>${esc(i.title)} × ${esc(i.quantity)}</span><span>${fmtMoney(i.lineTotal)}</span></li>`).join('')}
          </ul>
          <dl class="row mb-2">
            <dt class="col-7 fw-normal">Subtotal</dt><dd class="col-5 text-end mb-1">${fmtMoney(s.subtotal)}</dd>
            <dt class="col-7 fw-normal">Shipping${s.estimate ? ' (estimate)' : ''}</dt><dd class="col-5 text-end mb-1">${Number(s.shippingAmount) ? fmtMoney(s.shippingAmount) : 'Free'}</dd>
          </dl>
          <hr>
          <div class="d-flex justify-content-between fw-bold fs-5 mb-3"><span>Total${s.estimate ? ' (estimate)' : ''}</span><span>${fmtMoney(s.total)}</span></div>
          <button type="submit" class="btn btn-success w-100 btn-lg" id="pay-btn">${s.orderNumber ? 'Pay now' : 'Place order &amp; pay'}</button>
          <p class="small text-muted mt-2 mb-0">The final amount is calculated by the server when the order is placed.</p>
        </div></div>`;
    }

    function renderForm() {
      const hasPending = !!pending;
      const summary = hasPending
        ? summaryHtml({
            items: pending.items.map((i) => ({ title: i.title, quantity: i.quantity, lineTotal: i.lineTotal })),
            subtotal: pending.subtotal, shippingAmount: pending.shippingAmount, total: pending.totalAmount, orderNumber: pending.orderNumber,
          })
        : summaryHtml({
            items: cart.items.map((i) => ({ title: i.book.title, quantity: i.quantity, lineTotal: i.lineTotal })),
            subtotal: cart.subtotal, shippingAmount: shipping(cart.subtotal), total: Number(cart.subtotal) + shipping(cart.subtotal), estimate: true,
          });

      const defaultId = (addresses.find((a) => a.isDefault) || addresses[0] || {}).id;
      const pa = hasPending ? pending.shippingAddress : null;
      view.innerHTML = `
        <form id="pay-form" novalidate>
          <div class="row g-4">
            <div class="col-lg-8">
              ${hasPending ? `<div class="alert alert-warning">You have an unpaid order <strong>${esc(pending.orderNumber)}</strong>
                (${fmtMoney(pending.totalAmount)}). Complete the payment below. Unpaid orders are cancelled automatically after a short time.</div>` : ''}
              <div id="pay-alert"></div>
              ${hasPending ? `
                <section class="card mb-4"><div class="card-body">
                  <h2 class="h5">Delivery address</h2>
                  ${pa ? `<p class="mb-0">${esc(pa.full_name)}<br><span class="text-muted small">${[pa.line1, pa.line2, pa.city, pa.state, pa.postal_code].filter(Boolean).map(esc).join(', ')}</span></p>` : ''}
                </div></section>` : `
                <section class="card mb-4"><div class="card-body">
                  <div class="d-flex justify-content-between align-items-center mb-2">
                    <h2 class="h5 mb-0">1. Delivery address</h2>
                    <button type="button" class="btn btn-outline-primary btn-sm" id="add-address-btn">Add new address</button>
                  </div>
                  ${addresses.length
                    ? `<div class="list-group" id="address-list">${addresses.map((a) => addressCard(a, a.id === defaultId)).join('')}</div>`
                    : '<p class="text-muted mb-0">You have no saved address yet. Add one to continue.</p>'}
                  <div id="address-form-holder"></div>
                </div></section>`}
              <section class="card"><div class="card-body">
                <h2 class="h5">${hasPending ? 'Payment' : '2. Payment'}</h2>
                ${paymentPane()}
              </div></section>
            </div>
            <div class="col-lg-4">${summary}</div>
          </div>
        </form>`;
      if (!hasPending && !addresses.length) openAddressForm();
    }

    function openAddressForm() {
      const holder = $('#address-form-holder');
      if (!holder || $('#address-form')) return;
      holder.innerHTML = ADDRESS_FORM;
      const user = session.user;
      if (user) $('#a-name').value = [user.firstName, user.lastName].filter(Boolean).join(' ');
      $('#address-cancel').addEventListener('click', () => { holder.innerHTML = ''; });
      $('#address-save').addEventListener('click', saveAddress);
    }

    async function saveAddress() {
      const panel = $('#address-form');
      panel.classList.add('was-validated');
      const fields = $$('input[name]', panel);
      const bad = fields.find((f) => !f.checkValidity());
      if (bad) {
        bad.focus();
        return;
      }
      const body = {};
      fields.forEach((f) => { if (f.type !== 'checkbox' && f.value.trim() !== '') body[f.name] = f.value.trim(); });
      body.isDefault = $('#a-default').checked;
      body.countryCode = 'IN';
      const button = $('#address-save');
      button.disabled = true;
      try {
        const created = await api.post(EP.addresses, { body });
        addresses = await api.get(EP.addresses);
        renderForm();
        const radio = $(`input[name=address][value="${created.id}"]`);
        if (radio) radio.checked = true;
        toast('Address saved');
      } catch (err) {
        $('#address-alert').innerHTML = alertHtml(errorMessage(err));
        button.disabled = false;
      }
    }

    function showPayError(message) {
      $('#pay-alert').innerHTML = alertHtml(message);
      $('#pay-alert').scrollIntoView({ behavior: 'smooth', block: 'center' });
    }

    /** POST /orders (once) and then POST /payments. A declined payment keeps the order so it can be paid again. */
    async function placeOrderAndPay(form) {
      const data = new FormData(form);
      const method = data.get('method');
      let token = String(data.get('token') || '').trim();
      if (!token) return showPayError('Enter a payment token.');
      if ($('#simulate-fail').checked) token = 'tok_fail_' + token.replace(/^tok_/, '');

      let addressId = null;
      if (!pending) {
        addressId = Number(data.get('address'));
        if (!addressId) return showPayError('Choose a delivery address.');
      }

      const button = $('#pay-btn');
      const label = button.innerHTML;
      button.disabled = true;
      button.innerHTML = '<span class="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>Processing…';
      $('#pay-alert').innerHTML = '';

      try {
        if (!pending) {
          // Same Idempotency-Key until the order exists, so a retry after a dropped connection cannot create two orders.
          pending = await api.post(EP.orders, { body: { addressId }, headers: { 'Idempotency-Key': session.idempotencyKey } });
          session.pendingOrder = pending;
          session.resetIdempotencyKey();
          setCartCount(0);
        }
        const payment = await api.post(EP.payments, { body: { orderId: pending.id, method, paymentToken: token } });
        session.pendingOrder = null;
        location.href = `order-confirmation.html?payment=${enc(payment.id)}`;
      } catch (err) {
        button.disabled = false;
        button.innerHTML = label;
        if (err instanceof ApiError && err.status === 402) {
          // the body of a declined payment is a Payment, not a problem document
          const reason = (err.problem && err.problem.failureReason) || 'The payment was declined';
          renderForm();
          showPayError(`${reason}. Your order is still waiting; choose another method or try again.`);
          return;
        }
        if (pending && err instanceof ApiError && (err.status === 409 || err.status === 404)) {
          // the order is no longer payable (for example it expired)
          session.pendingOrder = null;
          pending = null;
          toast('That order can no longer be paid. Please start again.', 'warning');
          return init();
        }
        if (pending) renderForm();
        showPayError(errorMessage(err));
      }
    }

    async function init() {
      view.innerHTML = spinnerHtml('Preparing checkout…');
      if (!session.isLoggedIn) {
        view.innerHTML = `<div class="text-center py-5"><p class="fs-5">Please sign in to check out.</p>
          <button type="button" class="btn btn-primary" id="signin">Sign in or create an account</button></div>`;
        $('#signin').addEventListener('click', async () => { if (await openAuth()) location.reload(); });
        return;
      }
      try {
        pending = session.pendingOrder;
        const results = await Promise.all([api.get(EP.cart), api.get(EP.addresses)]);
        cart = results[0];
        addresses = results[1];
        setCartCount(cart.itemCount || 0);
        if (!cart.items.length && !pending) {
          view.innerHTML = `<div class="text-center py-5"><p class="fs-5 text-muted">Your cart is empty.</p>
            <a class="btn btn-primary" href="index.html">Browse books</a></div>`;
          return;
        }
        renderForm();
      } catch (err) {
        view.innerHTML = errorPanel(err, 'retry-load');
        $('#retry-load').addEventListener('click', init);
      }
    }

    view.addEventListener('click', (ev) => {
      if (ev.target.closest('#add-address-btn')) openAddressForm();
    });
    view.addEventListener('change', (ev) => {
      if (ev.target.name === 'method') {
        const m = PAYMENT_METHODS.find((x) => x.id === ev.target.value);
        if (m) $('#token').value = m.token;
      }
    });
    view.addEventListener('submit', (ev) => {
      if (ev.target.id !== 'pay-form') return;
      ev.preventDefault();
      if (ev.target.checkValidity()) placeOrderAndPay(ev.target);
      else ev.target.reportValidity();
    });
    init();
  }

  // ---------------------------------------------------------------- order-confirmation.html
  function confirmationPage() {
    const view = $('#confirmation');
    const paymentId = new URLSearchParams(location.search).get('payment');

    function render(result) {
      const payment = result.payment;
      const order = result.order;
      const a = order.shippingAddress;
      const address = a
        ? [a.full_name, a.line1, a.line2, [a.city, a.state].filter(Boolean).join(', '), a.postal_code].filter(Boolean).map(esc).join('<br>')
        : '';
      view.innerHTML = `
        <div class="text-center mb-4">
          <div class="success-check" aria-hidden="true">✓</div>
          <h1 class="h3">Thank you for your purchase!</h1>
          <p class="text-muted mb-0">${esc(result.message)}</p>
        </div>
        <div class="row g-4">
          <div class="col-lg-8">
            <div class="card mb-4">
              <div class="card-header bg-white fw-semibold">Books in this order</div>
              <ul class="list-group list-group-flush">
                ${order.items.map((i) => `
                  <li class="list-group-item d-flex justify-content-between gap-3">
                    <span><a class="text-decoration-none" href="book-details.html?id=${enc(i.bookId)}">${esc(i.title)}</a>
                      <span class="text-muted small d-block">${fmtMoney(i.unitPrice)} × ${esc(i.quantity)}</span></span>
                    <span class="fw-semibold">${fmtMoney(i.lineTotal)}</span>
                  </li>`).join('')}
              </ul>
            </div>
            <div class="row g-4">
              <div class="col-md-6"><div class="card h-100"><div class="card-body">
                <h2 class="h6">Delivery address</h2><p class="mb-0 small">${address || '—'}</p></div></div></div>
              <div class="col-md-6"><div class="card h-100"><div class="card-body">
                <h2 class="h6">Payment</h2>
                <p class="mb-0 small">${esc(titleCase(payment.method))}${payment.cardLast4 ? ` ending ${esc(payment.cardLast4)}` : ''}<br>
                  Status: <span class="badge text-bg-success">${esc(titleCase(payment.status))}</span><br>
                  Paid on ${esc(fmtDate(payment.paidAt))}<br>
                  <span class="text-muted">Transaction ${esc(payment.gatewayTxnId)}</span></p></div></div></div>
            </div>
          </div>
          <div class="col-lg-4">
            <div class="card"><div class="card-body">
              <h2 class="h5">Order ${esc(order.orderNumber)}</h2>
              <p class="small text-muted">Placed ${esc(fmtDate(order.placedAt))}<br>
                Status: <span class="badge text-bg-primary">${esc(titleCase(order.status))}</span></p>
              <dl class="row mb-2">
                <dt class="col-7 fw-normal">Subtotal</dt><dd class="col-5 text-end mb-1">${fmtMoney(order.subtotal)}</dd>
                ${Number(order.discountAmount) ? `<dt class="col-7 fw-normal">Discount</dt><dd class="col-5 text-end mb-1">−${fmtMoney(order.discountAmount)}</dd>` : ''}
                ${Number(order.taxAmount) ? `<dt class="col-7 fw-normal">Tax</dt><dd class="col-5 text-end mb-1">${fmtMoney(order.taxAmount)}</dd>` : ''}
                <dt class="col-7 fw-normal">Shipping</dt><dd class="col-5 text-end mb-1">${Number(order.shippingAmount) ? fmtMoney(order.shippingAmount) : 'Free'}</dd>
              </dl>
              <hr>
              <div class="d-flex justify-content-between fw-bold fs-5"><span>Total paid</span><span>${fmtMoney(payment.amount)}</span></div>
            </div></div>
            <div class="d-grid gap-2 mt-3 no-print">
              <a class="btn btn-primary" href="index.html">Continue shopping</a>
              <button type="button" class="btn btn-outline-secondary" id="print-btn">Print receipt</button>
            </div>
          </div>
        </div>`;
      $('#print-btn').addEventListener('click', () => window.print());
    }

    async function load() {
      if (!paymentId || !/^[0-9]+$/.test(paymentId)) {
        view.innerHTML = '<div class="alert alert-warning">No order to show. <a href="index.html">Back to the catalogue</a></div>';
        return;
      }
      if (!session.isLoggedIn) {
        view.innerHTML = `<div class="text-center py-5"><p class="fs-5">Sign in to see your order.</p>
          <button type="button" class="btn btn-primary" id="signin">Sign in</button></div>`;
        $('#signin').addEventListener('click', async () => { if (await openAuth()) location.reload(); });
        return;
      }
      view.innerHTML = spinnerHtml('Loading your order…');
      try {
        render(await api.get(EP.paymentConfirmation(paymentId)));
      } catch (err) {
        view.innerHTML = err.status === 404 || err.status === 409
          ? `<div class="alert alert-warning">${esc(err.status === 404 ? 'We could not find this order.' : err.message)} <a href="index.html">Back to the catalogue</a></div>`
          : errorPanel(err, 'retry-load');
        const retry = $('#retry-load');
        if (retry) retry.addEventListener('click', load);
      }
    }
    load();
  }

  // ===================================================================== START
  const PAGES = {
    home: { nav: 'home', run: homePage },
    details: { nav: 'home', run: detailsPage },
    cart: { nav: 'cart', run: cartPage },
    checkout: { nav: 'cart', run: checkoutPage },
    confirmation: { nav: '', run: confirmationPage },
  };

  (async function start() {
    const page = PAGES[document.body.dataset.page];
    if (!page) return;
    await initLayout(page.nav);
    page.run();
  })();
})();
