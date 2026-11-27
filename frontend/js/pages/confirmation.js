import { ENDPOINTS as EP } from '../config.js';
import { api } from '../api.js';
import { session } from '../session.js';
import {
  $, esc, initLayout, fmtMoney, fmtDate, titleCase, spinnerHtml, errorPanel, openAuth,
} from '../ui.js';

const view = $('#confirmation');
const paymentId = new URLSearchParams(location.search).get('payment');

function render({ message, payment, order }) {
  const a = order.shippingAddress;
  const address = a
    ? [a.full_name, a.line1, a.line2, [a.city, a.state].filter(Boolean).join(', '), a.postal_code].filter(Boolean).map(esc).join('<br>')
    : '';
  view.innerHTML = `
    <div class="text-center mb-4">
      <div class="success-check" aria-hidden="true">✓</div>
      <h1 class="h3">Thank you for your purchase!</h1>
      <p class="text-muted mb-0">${esc(message)}</p>
    </div>

    <div class="row g-4">
      <div class="col-lg-8">
        <div class="card mb-4">
          <div class="card-header bg-white fw-semibold">Books in this order</div>
          <ul class="list-group list-group-flush">
            ${order.items.map((i) => `
              <li class="list-group-item d-flex justify-content-between gap-3">
                <span><a class="text-decoration-none" href="book.html?id=${encodeURIComponent(i.bookId)}">${esc(i.title)}</a>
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
        <div class="card">
          <div class="card-body">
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
          </div>
        </div>
        <div class="d-grid gap-2 mt-3 no-print">
          <a class="btn btn-primary" href="index.html">Continue shopping</a>
          <button type="button" class="btn btn-outline-secondary" onclick="window.print()">Print receipt</button>
        </div>
      </div>
    </div>`;
}

async function load() {
  if (!paymentId || !/^[0-9]+$/.test(paymentId)) {
    view.innerHTML = '<div class="alert alert-warning">No order to show. <a href="index.html">Back to the catalogue</a></div>';
    return;
  }
  if (!session.isLoggedIn) {
    view.innerHTML = `<div class="text-center py-5"><p class="fs-5">Sign in to see your order.</p>
      <button type="button" class="btn btn-primary" id="signin">Sign in</button></div>`;
    $('#signin').addEventListener('click', async () => (await openAuth()) && location.reload());
    return;
  }
  view.innerHTML = spinnerHtml('Loading your order…');
  try {
    render(await api.get(EP.paymentConfirmation(paymentId)));
  } catch (err) {
    view.innerHTML =
      err.status === 404 || err.status === 409
        ? `<div class="alert alert-warning">${esc(err.status === 404 ? 'We could not find this order.' : err.message)}
             <a href="index.html">Back to the catalogue</a></div>`
        : errorPanel(err, 'retry-load');
    const retry = $('#retry-load');
    if (retry) retry.addEventListener('click', load);
  }
}

await initLayout('');
load();
