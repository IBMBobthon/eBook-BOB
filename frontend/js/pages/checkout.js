import { CONFIG, ENDPOINTS as EP } from '../config.js';
import { api, ApiError } from '../api.js';
import { session } from '../session.js';
import {
  $, $$, esc, initLayout, fmtMoney, authorsText, spinnerHtml, errorPanel, errorMessage, alertHtml,
  setCartCount, toast, openAuth, titleCase,
} from '../ui.js';

const METHODS = [
  { id: 'CREDIT_CARD', label: 'Credit card', token: 'tok_visa_4242' },
  { id: 'DEBIT_CARD', label: 'Debit card', token: 'tok_debit_1111' },
  { id: 'UPI', label: 'UPI', token: 'tok_upi_demo' },
  { id: 'NET_BANKING', label: 'Net banking', token: 'tok_netbanking_demo' },
  { id: 'WALLET', label: 'Wallet', token: 'tok_wallet_demo' },
];

const view = $('#checkout');
let cart = null;
let addresses = [];
let pending = null; // an order that exists but is not paid yet

const shipping = (subtotal) => (Number(subtotal) >= CONFIG.FREE_SHIPPING_THRESHOLD ? 0 : CONFIG.SHIPPING_FEE);

// ----------------------------------------------------------------------------- pieces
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

const ADDRESS_FORM = `
  <div id="address-form" class="border rounded p-3 mt-3 bg-light">
    <h3 class="h6">New delivery address</h3>
    <div class="row g-2">
      <div class="col-sm-6"><label class="form-label small" for="a-name">Full name</label><input form="none" class="form-control" id="a-name" name="fullName" maxlength="150" required></div>
      <div class="col-sm-6"><label class="form-label small" for="a-phone">Phone</label><input form="none" class="form-control" id="a-phone" name="phone" pattern="^\\+?[0-9]{7,15}$" placeholder="+919800000000" required>
        <div class="invalid-feedback">7 to 15 digits, optionally starting with +</div></div>
      <div class="col-12"><label class="form-label small" for="a-line1">Address line 1</label><input form="none" class="form-control" id="a-line1" name="line1" maxlength="255" required></div>
      <div class="col-sm-6"><label class="form-label small" for="a-line2">Address line 2</label><input form="none" class="form-control" id="a-line2" name="line2" maxlength="255"></div>
      <div class="col-sm-6"><label class="form-label small" for="a-landmark">Landmark</label><input form="none" class="form-control" id="a-landmark" name="landmark" maxlength="255"></div>
      <div class="col-sm-4"><label class="form-label small" for="a-city">City</label><input form="none" class="form-control" id="a-city" name="city" maxlength="100" required></div>
      <div class="col-sm-4"><label class="form-label small" for="a-state">State</label><input form="none" class="form-control" id="a-state" name="state" maxlength="100" required></div>
      <div class="col-sm-4"><label class="form-label small" for="a-postal">Postal code</label><input form="none" class="form-control" id="a-postal" name="postalCode" maxlength="12" required></div>
      <div class="col-sm-6"><label class="form-label small" for="a-label">Label (Home, Office…)</label><input form="none" class="form-control" id="a-label" name="label" maxlength="30"></div>
      <div class="col-sm-6 d-flex align-items-end"><div class="form-check"><input form="none" class="form-check-input" type="checkbox" id="a-default" name="isDefault"><label class="form-check-label" for="a-default">Make this my default address</label></div></div>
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
        ${METHODS.map((m, i) => `
          <input class="btn-check" type="radio" name="method" id="m-${m.id}" value="${m.id}"${i === 0 ? ' checked' : ''}>
          <label class="btn btn-outline-dark btn-sm" for="m-${m.id}">${m.label}</label>`).join('')}
      </div>
    </fieldset>
    <div class="mb-2">
      <label class="form-label small" for="token">Demo payment token</label>
      <input class="form-control" id="token" name="token" maxlength="200" value="${METHODS[0].token}" required>
      <div class="form-text">This store never handles card numbers. A real gateway would turn the card or UPI details into a
        single-use token in the browser; this demo uses a mock gateway that accepts any token.</div>
    </div>
    <div class="form-check">
      <input class="form-check-input" type="checkbox" id="simulate-fail">
      <label class="form-check-label small" for="simulate-fail">Simulate a declined payment (test the retry flow)</label>
    </div>`;
}

function summaryHtml({ items, subtotal, shippingAmount, total, estimate, orderNumber }) {
  return `
    <div class="card sticky-summary">
      <div class="card-body">
        <h2 class="h5 mb-3">${orderNumber ? `Order ${esc(orderNumber)}` : 'Order summary'}</h2>
        <ul class="list-unstyled small mb-3">
          ${items.map((i) => `<li class="d-flex justify-content-between gap-2 mb-1"><span>${esc(i.title)} × ${esc(i.quantity)}</span><span>${fmtMoney(i.lineTotal)}</span></li>`).join('')}
        </ul>
        <dl class="row mb-2">
          <dt class="col-7 fw-normal">Subtotal</dt><dd class="col-5 text-end mb-1">${fmtMoney(subtotal)}</dd>
          <dt class="col-7 fw-normal">Shipping${estimate ? ' (estimate)' : ''}</dt><dd class="col-5 text-end mb-1">${shippingAmount ? fmtMoney(shippingAmount) : 'Free'}</dd>
        </dl>
        <hr>
        <div class="d-flex justify-content-between fw-bold fs-5 mb-3"><span>Total${estimate ? ' (estimate)' : ''}</span><span>${fmtMoney(total)}</span></div>
        <button type="submit" class="btn btn-success w-100 btn-lg" id="pay-btn">${orderNumber ? 'Pay now' : 'Place order &amp; pay'}</button>
        <p class="small text-muted mt-2 mb-0">The final amount is calculated by the server when the order is placed.</p>
      </div>
    </div>`;
}

// ----------------------------------------------------------------------------- views
function renderForm() {
  const hasPending = !!pending;
  const items = hasPending
    ? pending.items.map((i) => ({ title: i.title, quantity: i.quantity, lineTotal: i.lineTotal }))
    : cart.items.map((i) => ({ title: i.book.title, quantity: i.quantity, lineTotal: i.lineTotal }));
  const summary = hasPending
    ? summaryHtml({ items, subtotal: pending.subtotal, shippingAmount: pending.shippingAmount, total: pending.totalAmount, orderNumber: pending.orderNumber })
    : summaryHtml({ items, subtotal: cart.subtotal, shippingAmount: shipping(cart.subtotal), total: Number(cart.subtotal) + shipping(cart.subtotal), estimate: true });

  const defaultId = (addresses.find((a) => a.isDefault) || addresses[0] || {}).id;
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
              ${pending.shippingAddress ? `<p class="mb-0">${esc(pending.shippingAddress.full_name)}<br>
                <span class="text-muted small">${[pending.shippingAddress.line1, pending.shippingAddress.line2, pending.shippingAddress.city, pending.shippingAddress.state, pending.shippingAddress.postal_code].filter(Boolean).map(esc).join(', ')}</span></p>` : ''}
            </div></section>` : `
            <section class="card mb-4"><div class="card-body">
              <div class="d-flex justify-content-between align-items-center mb-2">
                <h2 class="h5 mb-0">1. Delivery address</h2>
                <button type="button" class="btn btn-outline-primary btn-sm" id="add-address-btn">Add new address</button>
              </div>
              ${addresses.length
                ? `<div class="list-group" id="address-list">${addresses.map((a) => addressCard(a, a.id === defaultId)).join('')}</div>`
                : '<p class="text-muted mb-0" id="no-address">You have no saved address yet. Add one to continue.</p>'}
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
  const session_user = session.user;
  if (session_user) $('#a-name').value = [session_user.firstName, session_user.lastName].filter(Boolean).join(' ');
  $('#address-cancel').addEventListener('click', () => (holder.innerHTML = ''));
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

// ----------------------------------------------------------------------------- pay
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
    location.href = `confirmation.html?payment=${encodeURIComponent(payment.id)}`;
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

// ----------------------------------------------------------------------------- start
async function init() {
  view.innerHTML = spinnerHtml('Preparing checkout…');
  if (!session.isLoggedIn) {
    view.innerHTML = `<div class="text-center py-5">
      <p class="fs-5">Please sign in to check out.</p>
      <button type="button" class="btn btn-primary" id="signin">Sign in or create an account</button></div>`;
    $('#signin').addEventListener('click', async () => (await openAuth()) && location.reload());
    return;
  }
  try {
    pending = session.pendingOrder;
    [cart, addresses] = await Promise.all([api.get(EP.cart), api.get(EP.addresses)]);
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

await initLayout('cart');

view.addEventListener('click', (ev) => {
  if (ev.target.closest('#add-address-btn')) openAddressForm();
});
view.addEventListener('change', (ev) => {
  if (ev.target.name === 'method') {
    const m = METHODS.find((x) => x.id === ev.target.value);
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
