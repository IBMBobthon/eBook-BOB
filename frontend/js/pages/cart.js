import { CONFIG, ENDPOINTS as EP } from '../config.js';
import { api } from '../api.js';
import { session } from '../session.js';
import {
  $, esc, initLayout, coverImg, fmtMoney, authorsText, spinnerHtml, errorPanel, errorMessage,
  setCartCount, toast, openAuth,
} from '../ui.js';

let cart = null;

/** Shipping preview only; the backend calculates the real amount when the order is created. */
export function shippingEstimate(subtotal) {
  return Number(subtotal) >= CONFIG.FREE_SHIPPING_THRESHOLD || Number(subtotal) === 0 ? 0 : CONFIG.SHIPPING_FEE;
}

function itemRow(item) {
  const b = item.book;
  const max = Math.min(CONFIG.MAX_QTY, b.inStock ? CONFIG.MAX_QTY : item.quantity);
  return `
    <div class="card mb-3" data-item="${esc(item.id)}">
      <div class="card-body">
        <div class="row g-3 align-items-center">
          <div class="col-3 col-sm-2 col-md-1">
            <a href="book.html?id=${encodeURIComponent(b.id)}">${coverImg(b, 'cart-thumb w-100')}</a>
          </div>
          <div class="col-9 col-sm-10 col-md-5">
            <h2 class="h6 mb-1"><a class="text-decoration-none text-reset" href="book.html?id=${encodeURIComponent(b.id)}">${esc(b.title)}</a></h2>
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
    box.innerHTML = `<div class="text-center py-5">
      <p class="fs-5 text-muted">Your cart is empty.</p>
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
        <div class="card sticky-summary">
          <div class="card-body">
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
          </div>
        </div>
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
    } catch {
      /* keep the old view */
    }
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

await initLayout('cart');

$('#cart').addEventListener('click', async (ev) => {
  const row = ev.target.closest('[data-item]');
  if (row && ev.target.closest('[data-remove]')) {
    return mutate(() => api.del(EP.cartItem(row.dataset.item)), 'Removed from your cart');
  }
  const step = ev.target.closest('[data-qty-change]');
  if (row && step) {
    const current = Number($('[data-qty-input]', row).value);
    return updateQuantity(row.dataset.item, current + Number(step.dataset.qtyChange));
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
