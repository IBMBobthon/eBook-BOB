// Shared UI helpers: layout (navbar, footer, sign-in dialog), toasts, formatting, book cards.
import { CONFIG, ENDPOINTS as EP } from './config.js';
import { session } from './session.js';
import { api, ApiError } from './api.js';
import { login, register, logout } from './auth.js';

export const $ = (selector, root = document) => root.querySelector(selector);
export const $$ = (selector, root = document) => [...root.querySelectorAll(selector)];

/** Escapes text before it is placed into an HTML string (all API data goes through this). */
export function esc(value) {
  return String(value ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
}

const MONEY = new Intl.NumberFormat(CONFIG.LOCALE, { style: 'currency', currency: CONFIG.CURRENCY });
export const fmtMoney = (n) => MONEY.format(Number(n || 0));

export function fmtDate(iso, withTime = true) {
  if (!iso) return '';
  const d = new Date(iso);
  return d.toLocaleString(CONFIG.LOCALE, withTime ? { dateStyle: 'medium', timeStyle: 'short' } : { dateStyle: 'medium' });
}

export const titleCase = (s) => (s ? s.charAt(0) + s.slice(1).toLowerCase().replace(/_/g, ' ') : '');
export const authorsText = (book) => (book.authors || []).map((a) => a.name).join(', ');

// ----------------------------------------------------------------------------- book visuals
/** A generated cover (the sample data has no cover images). */
export function placeholderCover(book) {
  const hue = (Number(book.id || 0) * 47 + 20) % 360;
  const lines = [];
  let line = '';
  for (const word of String(book.title || '').split(/\s+/)) {
    if ((line + ' ' + word).trim().length > 15 && line) {
      lines.push(line);
      line = word;
    } else {
      line = (line + ' ' + word).trim();
    }
  }
  if (line) lines.push(line);
  const text = lines
    .slice(0, 5)
    .map((l, i) => `<text x="150" y="${130 + i * 40}" text-anchor="middle" font-family="Georgia,serif" font-size="30" fill="#fff">${esc(l)}</text>`)
    .join('');
  const author = esc(authorsText(book));
  const svg =
    `<svg xmlns="http://www.w3.org/2000/svg" width="300" height="450" viewBox="0 0 300 450">` +
    `<rect width="300" height="450" fill="hsl(${hue},45%,32%)"/>` +
    `<rect x="16" y="16" width="268" height="418" fill="none" stroke="rgba(255,255,255,.55)" stroke-width="2"/>` +
    `${text}<text x="150" y="405" text-anchor="middle" font-family="Arial,sans-serif" font-size="18" fill="rgba(255,255,255,.85)">${author}</text></svg>`;
  return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);
}

export function coverImg(book, cls = '') {
  const fallback = placeholderCover(book);
  return `<img class="${cls}" src="${esc(book.coverUrl || fallback)}" data-fallback="${esc(fallback)}" alt="Cover of ${esc(book.title)}" loading="lazy">`;
}

export function starsHtml(rating, count) {
  const r = Math.round(Number(rating || 0));
  const label = `Rated ${Number(rating || 0).toFixed(1)} out of 5`;
  return (
    `<span class="stars" role="img" aria-label="${label}">${'★'.repeat(r)}${'☆'.repeat(5 - r)}</span>` +
    `<span class="small text-muted ms-1">${Number(rating || 0).toFixed(1)}${count != null ? ` (${count})` : ''}</span>`
  );
}

export function discountPercent(book) {
  const mrp = Number(book.mrp), sale = Number(book.salePrice);
  return mrp > sale ? Math.round(((mrp - sale) / mrp) * 100) : 0;
}

export function priceHtml(book, big = false) {
  const pct = discountPercent(book);
  return (
    `<span class="${big ? 'fs-3' : ''} fw-bold">${fmtMoney(book.salePrice)}</span>` +
    (pct ? ` <s class="text-muted small ms-1">${fmtMoney(book.mrp)}</s> <span class="badge text-bg-success ms-1">${pct}% off</span>` : '')
  );
}

export function bookCard(book) {
  const href = `book.html?id=${encodeURIComponent(book.id)}`;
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
          ${
            book.inStock
              ? `<button type="button" class="btn btn-primary btn-sm w-100" data-add-to-cart="${esc(book.id)}">Add to cart</button>`
              : `<button type="button" class="btn btn-outline-secondary btn-sm w-100" disabled>Out of stock</button>`
          }
        </div>
      </article>
    </div>`;
}

// ----------------------------------------------------------------------------- feedback
export const spinnerHtml = (text = 'Loading…') =>
  `<div class="text-center text-muted py-5" role="status"><div class="spinner-border spinner-border-sm me-2" aria-hidden="true"></div>${esc(text)}</div>`;

export const alertHtml = (message, type = 'danger') =>
  `<div class="alert alert-${type}" role="alert">${esc(message)}</div>`;

export function errorMessage(err) {
  if (err instanceof ApiError) {
    const fields = (err.fieldErrors || []).map((e) => `${e.field}: ${e.message}`);
    return fields.length ? `${err.message} (${fields.join('; ')})` : err.message;
  }
  return err && err.message ? err.message : 'Something went wrong';
}

/** Error panel with an optional retry button. */
export function errorPanel(err, retryId) {
  return `<div class="alert alert-danger d-flex justify-content-between align-items-center" role="alert">
    <span>${esc(errorMessage(err))}</span>
    ${retryId ? `<button type="button" class="btn btn-sm btn-outline-danger ms-3" id="${retryId}">Try again</button>` : ''}
  </div>`;
}

/** @param {{label:string, href:string}} [action] optional link shown inside the toast */
export function toast(message, type = 'success', action = null) {
  const holder = $('#toast-holder');
  if (!holder) return;
  const el = document.createElement('div');
  el.className = `toast align-items-center text-bg-${type} border-0`;
  el.setAttribute('role', type === 'danger' ? 'alert' : 'status');
  el.innerHTML = `<div class="d-flex"><div class="toast-body">${esc(message)}${action ? ` <a class="fw-semibold text-white" href="${esc(action.href)}">${esc(action.label)}</a>` : ''}</div>
    <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast" aria-label="Close"></button></div>`;
  holder.appendChild(el);
  const t = new bootstrap.Toast(el, { delay: 3500 });
  el.addEventListener('hidden.bs.toast', () => el.remove());
  t.show();
}

// ----------------------------------------------------------------------------- cart helpers
export function setCartCount(count) {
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

export async function refreshCartBadge() {
  try {
    const cart = await api.get(EP.cart);
    setCartCount(cart.itemCount || 0);
  } catch {
    setCartCount(0);
  }
}

/** Adds copies of a book to the cart and updates the badge. Returns the cart or null on failure. */
export async function addToCart(bookId, quantity = 1) {
  try {
    const cart = await api.post(EP.cartAdd, { body: { bookId: Number(bookId), quantity } });
    setCartCount(cart.itemCount || 0);
    toast('Added to your cart.', 'success', { label: 'View cart', href: 'cart.html' });
    return cart;
  } catch (err) {
    toast(errorMessage(err), 'danger');
    return null;
  }
}

// ----------------------------------------------------------------------------- layout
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
            ${
              session.isLoggedIn
                ? `<div class="dropdown">
                     <button class="btn btn-outline-light btn-sm dropdown-toggle" data-bs-toggle="dropdown" aria-expanded="false">${esc(user ? user.firstName : 'Account')}</button>
                     <ul class="dropdown-menu dropdown-menu-end">
                       <li><span class="dropdown-item-text small text-muted">${esc(user ? user.email : '')}</span></li>
                       <li><hr class="dropdown-divider"></li>
                       <li><button class="dropdown-item" type="button" id="logout-btn">Sign out</button></li>
                     </ul>
                   </div>`
                : `<button class="btn btn-warning btn-sm" type="button" id="login-btn">Sign in</button>`
            }
          </li>
        </ul>
      </div>
    </div>
  </nav>`;
}

const FOOTER_HTML = `<div class="container py-3 small text-muted text-center">
  E-Bookstore demo storefront · Bootstrap 5 · talks to the Spring Boot API at <code id="api-base"></code></div>`;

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

function bindForm(form, action) {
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
      Object.keys(data).forEach((k) => data[k] === '' && delete data[k]);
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

/** Opens the sign-in dialog. Resolves to true after a successful sign-in, false if it was closed. */
export function openAuth(tab = 'login') {
  return new Promise((resolve) => {
    if (authResolve) authResolve(false);
    authResolve = resolve;
    $('#auth-alert').innerHTML = '';
    bootstrap.Tab.getOrCreateInstance($(`#tab-${tab}`)).show();
    authModal.show();
  });
}

/** Renders navbar, footer and dialogs. Call once at the start of every page. */
export async function initLayout(active = '') {
  $('#site-header').innerHTML = headerHtml(active);
  $('#site-footer').innerHTML = FOOTER_HTML;
  $('#api-base').textContent = CONFIG.API_BASE;
  document.body.insertAdjacentHTML('beforeend', `${AUTH_MODAL_HTML}<div class="toast-container position-fixed bottom-0 end-0 p-3" id="toast-holder"></div>`);

  authModal = new bootstrap.Modal($('#auth-modal'));
  $('#auth-modal').addEventListener('hidden.bs.modal', () => {
    if (authResolve) finishAuth(false);
  });
  bindForm($('#login-form'), (d) => login(d.email, d.password));
  bindForm($('#register-form'), (d) => register(d));

  const search = $('#nav-search');
  search.q.value = new URLSearchParams(location.search).get('q') || '';
  search.addEventListener('submit', (ev) => {
    ev.preventDefault();
    const q = search.q.value.trim();
    if (q.length >= 2) location.href = `index.html?q=${encodeURIComponent(q)}`;
  });

  const loginBtn = $('#login-btn');
  if (loginBtn) loginBtn.addEventListener('click', async () => (await openAuth()) && location.reload());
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
