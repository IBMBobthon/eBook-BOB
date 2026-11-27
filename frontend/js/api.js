// Thin fetch wrapper for the E-Bookstore REST API.
//  - adds the bearer token and the guest X-Session-Id header
//  - refreshes an expired access token once (single flight, because refresh tokens are single use)
//  - turns RFC 7807 problem responses into ApiError
import { CONFIG, ENDPOINTS as EP } from './config.js';
import { session } from './session.js';

export class ApiError extends Error {
  constructor(status, problem) {
    super((problem && (problem.detail || problem.title)) || `Request failed (${status})`);
    this.status = status; // 0 = the server could not be reached
    this.problem = problem || null;
    this.fieldErrors = (problem && problem.errors) || [];
  }
}

function buildUrl(path, query) {
  const url = new URL(CONFIG.API_BASE + path);
  Object.entries(query || {}).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') url.searchParams.set(k, v);
  });
  return url.toString();
}

async function toError(res) {
  let problem = null;
  try {
    problem = await res.json();
  } catch {
    /* empty body */
  }
  return new ApiError(res.status, problem);
}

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
    })().finally(() => {
      refreshing = null;
    });
  }
  return refreshing;
}

/** True when the access token is missing its `exp` claim, unreadable, or about to expire. Only reads the claim; the server still validates the token. */
function accessTokenExpired() {
  try {
    const payload = JSON.parse(atob(session.accessToken.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
    return !payload.exp || payload.exp * 1000 < Date.now() + 30_000;
  } catch {
    return true;
  }
}

/**
 * @param {string} method
 * @param {string} path   path below API_BASE, for example "/books"
 * @param {{body?:any, query?:object, headers?:object, auth?:'auto'|'none'}} [opts]
 *        auth "none" never sends the bearer token (public catalogue, guest cart)
 */
export async function request(method, path, opts = {}) {
  const { body, query, headers = {}, auth = 'auto', _retried = false } = opts;
  const h = { Accept: 'application/json', ...headers };
  if (body !== undefined) h['Content-Type'] = 'application/json';
  if (path.startsWith('/cart')) h['X-Session-Id'] = session.guestId;

  // Public endpoints such as /cart treat an expired token as "guest" instead of answering 401, so the
  // token must be renewed BEFORE the call or a signed-in customer would suddenly see an empty guest cart.
  if (auth === 'auto' && session.accessToken && !path.startsWith('/auth/') && accessTokenExpired()) {
    try {
      await refreshTokens();
    } catch {
      session.clear(); // refresh token expired or revoked: the customer has to sign in again
    }
  }
  if (auth === 'auto' && session.accessToken) h.Authorization = `Bearer ${session.accessToken}`;

  let res;
  try {
    res = await fetch(buildUrl(path, query), {
      method,
      headers: h,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(0, { detail: `Cannot reach the server at ${CONFIG.API_BASE}. Is the backend running?` });
  }

  if (res.status === 401 && auth === 'auto' && session.accessToken) {
    if (!_retried && session.refreshToken && !path.startsWith('/auth/')) {
      if (res.body) res.body.cancel().catch(() => {}); // release the connection; the body is not needed
      try {
        await refreshTokens();
        return request(method, path, { ...opts, _retried: true });
      } catch {
        /* fall through to logout */
      }
    }
    session.clear(); // the session is no longer valid
  }
  if (!res.ok) throw await toError(res);
  if (res.status === 204) return null;
  return res.json();
}

export const api = {
  get: (path, opts) => request('GET', path, opts),
  post: (path, opts) => request('POST', path, opts),
  put: (path, opts) => request('PUT', path, opts),
  del: (path, opts) => request('DELETE', path, opts),
};
