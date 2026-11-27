import { CONFIG, ENDPOINTS as EP } from '../config.js';
import { api } from '../api.js';
import { $, esc, initLayout, bookCard, spinnerHtml, errorPanel } from '../ui.js';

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
  history.replaceState(null, '', p.toString() ? `?${p}` : location.pathname);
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
  const item = (label, page, { disabled = false, active = false } = {}) =>
    `<li class="page-item${disabled ? ' disabled' : ''}${active ? ' active' : ''}">
       <button type="button" class="page-link" data-page="${page}"${disabled ? ' tabindex="-1"' : ''}${active ? ' aria-current="page"' : ''}>${label}</button></li>`;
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
  $('#list-title').textContent = searching
    ? `Results for “${state.q}”`
    : state.categoryId
      ? (CONFIG.CATEGORIES.find((c) => String(c.id) === String(state.categoryId)) || {}).name || 'Books'
      : 'All books';
  $('#hero').classList.toggle('d-none', searching || !!state.categoryId || state.page > 0);
  $('#sort').disabled = searching; // search results are ordered by relevance by the API
  $('#sort').value = state.sort;
  renderChips();
  syncUrl();

  try {
    const query = { page: state.page, size: CONFIG.PAGE_SIZE };
    let data;
    if (searching) {
      data = await api.get(EP.bookSearch, { auth: 'none', query: { ...query, q: state.q } });
    } else if (state.categoryId) {
      data = await api.get(EP.categoryBooks(state.categoryId), { auth: 'none', query: { ...query, sort: state.sort } });
    } else {
      data = await api.get(EP.books, { auth: 'none', query: { ...query, sort: state.sort } });
    }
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

await initLayout('home');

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
