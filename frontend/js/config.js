// Central settings. Change API_BASE if the backend runs somewhere else.
export const CONFIG = {
  API_BASE: 'http://localhost:8080/api/v1',

  LOCALE: 'en-IN',
  CURRENCY: 'INR',

  PAGE_SIZE: 12,
  MAX_QTY: 20, // the backend allows at most 20 copies of one book in a cart

  // Used only to PREVIEW the shipping cost in the cart. The backend calculates the real amount.
  SHIPPING_FEE: 40,
  FREE_SHIPPING_THRESHOLD: 500,

  // The API has no "list categories" endpoint, so the category chips are configured here.
  // These ids match the sample data of the "dev" profile (V2__sample_data.sql).
  // If you load db/seed_data.sql instead, use: 1 Fiction, 2 Non-Fiction, 3 Science & Technology,
  // 4 Mystery & Thriller, 5 Self-Help.
  CATEGORIES: [
    { id: 1, name: 'Non-Fiction' },
    { id: 2, name: 'Self-Help' },
    { id: 3, name: 'Lifestyle' },
    { id: 4, name: 'Fiction' },
    { id: 5, name: 'Mystery' },
    { id: 6, name: 'Romance' },
  ],
};

// Every backend path used by the storefront, in one place (relative to API_BASE).
// Spring Boot controller -> storefront use:
//   GET    /books                          home page list
//   GET    /books/{id}                     book details
//   POST   /cart/items                     add to cart        (not /cart/add)
//   GET    /cart                           view cart, cart count
//   DELETE /cart/items/{itemId}            remove from cart   (not /cart/{id})
//   POST   /orders                         place order (Idempotency-Key header)
//   POST   /payments                       pay the order      (not /payment)
const enc = encodeURIComponent;
export const ENDPOINTS = {
  books: '/books',
  bookSearch: '/books/search',
  book: (id) => `/books/${enc(id)}`,
  related: (id) => `/books/${enc(id)}/related`,
  categoryBooks: (id) => `/categories/${enc(id)}/books`,

  cart: '/cart',
  cartAdd: '/cart/items',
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