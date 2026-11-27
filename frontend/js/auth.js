import { ENDPOINTS as EP } from './config.js';
import { api } from './api.js';
import { session } from './session.js';

/** After login, moves the books of the guest cart into the user's cart (the backend does not merge). */
async function mergeGuestCart() {
  try {
    const guest = await api.get(EP.cart, { auth: 'none' });
    for (const item of guest.items || []) {
      try {
        await api.post(EP.cartAdd, { body: { bookId: item.book.id, quantity: item.quantity } });
      } catch {
        /* for example not enough stock: skip this book */
      }
      try {
        await api.del(EP.cartItem(item.id), { auth: 'none' });
      } catch {
        /* ignore */
      }
    }
  } catch {
    /* merging is best effort */
  }
}

export async function login(email, password) {
  const auth = await api.post(EP.login, { body: { email, password }, auth: 'none' });
  session.save(auth);
  await mergeGuestCart();
  return auth.user;
}

export async function register(data) {
  await api.post(EP.register, { body: data, auth: 'none' });
  return login(data.email, data.password);
}

export async function logout() {
  const refreshToken = session.refreshToken;
  session.clear();
  if (refreshToken) {
    try {
      await api.post(EP.logout, { body: { refreshToken }, auth: 'none' });
    } catch {
      /* the local session is gone either way */
    }
  }
}
