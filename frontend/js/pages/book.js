import { CONFIG, ENDPOINTS as EP } from '../config.js';
import { api } from '../api.js';
import {
  $, esc, initLayout, bookCard, coverImg, starsHtml, priceHtml, authorsText, titleCase, fmtDate,
  spinnerHtml, errorPanel, addToCart, toast,
} from '../ui.js';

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
  ].filter(([, v]) => v);

  return `
    <div class="row g-4 g-lg-5">
      <div class="col-12 col-md-5 col-lg-4">
        <div class="detail-cover-box mx-auto">${coverImg(b, 'detail-cover')}</div>
      </div>
      <div class="col-12 col-md-7 col-lg-8">
        ${b.category ? `<a class="badge text-bg-secondary text-decoration-none mb-2" href="index.html?category=${encodeURIComponent(b.category.id)}">${esc(b.category.name)}</a>` : ''}
        <h1 class="h2">${esc(b.title)}</h1>
        <p class="text-muted mb-2">by ${esc(authorsText(b)) || 'Unknown author'}</p>
        <div class="mb-3">${starsHtml(b.avgRating, b.ratingCount)}</div>
        <div class="mb-3">${priceHtml(b, true)}</div>
        <p class="mb-3">${
          b.inStock
            ? b.stockQty <= 5
              ? `<span class="text-warning-emphasis fw-semibold">Only ${esc(b.stockQty)} left in stock</span>`
              : '<span class="text-success fw-semibold">In stock</span>'
            : '<span class="text-danger fw-semibold">Out of stock</span>'
        }</p>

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
          ${facts.map(([k, v]) => `<dt class="col-4 col-sm-3 text-muted fw-normal">${esc(k)}</dt><dd class="col-8 col-sm-9">${esc(v)}</dd>`).join('')}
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
  } catch {
    /* related books are optional */
  }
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
      ${book.category ? `<li class="breadcrumb-item"><a href="index.html?category=${encodeURIComponent(book.category.id)}">${esc(book.category.name)}</a></li>` : ''}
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

await initLayout('home');
load();
