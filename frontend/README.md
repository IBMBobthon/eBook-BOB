# E-Bookstore frontend

Responsive storefront for the E-Bookstore API. Plain HTML, CSS, JavaScript (ES modules) and Bootstrap 5.3. There is
no build step and no `npm install`.

## Pages

| Page | File | What it does |
|---|---|---|
| Home / book listing | `index.html` | Books from `GET /books`, category chips, sort, search (`?q=`), pagination |
| Book details | `book.html?id=3` | `GET /books/{id}`, quantity picker, Add to cart, Buy now, related books |
| Cart | `cart.html` | View cart, change quantity, remove items, shipping estimate, proceed to checkout |
| Checkout | `checkout.html` | Pick or add a delivery address, choose a payment method, place the order and pay |
| Order confirmation | `confirmation.html?payment=ID` | "Your purchase is successful" screen from `GET /payments/{id}/confirmation`, printable |

Also built in: sign-in / create-account dialog, guest cart (kept in the browser, merged into the account after
sign-in), silent access-token refresh, toast messages, loading and error states with a retry button.

## Project structure

```
frontend/
├── index.html            home / book listing
├── book.html             book details
├── cart.html             shopping cart
├── checkout.html         checkout and payment
├── confirmation.html     order confirmation
├── css/
│   └── styles.css        small additions on top of Bootstrap (covers, cards, print styles)
└── js/
    ├── config.js         API base URL, categories, limits   <- edit this first
    ├── session.js        localStorage: tokens, guest cart id, unpaid order, idempotency key
    ├── api.js            fetch wrapper: auth header, token refresh, RFC 7807 errors
    ├── auth.js           login, register, logout, guest-cart merge
    ├── ui.js             navbar, footer, sign-in dialog, toasts, book cards, formatting
    └── pages/
        ├── home.js
        ├── book.js
        ├── cart.js
        ├── checkout.js
        └── confirmation.js
```

## Run it

1. Start the backend with the `dev` profile (see the main [README](../README.md)):

   ```bash
   docker compose up -d
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
   ```

2. Serve this folder on **port 3000** (the backend only allows the origins `http://localhost:3000` and
   `http://localhost:4200` through CORS; opening the files with `file://` will not work):

   ```bash
   cd frontend
   python -m http.server 3000        # or: npx serve -l 3000 .
   ```

3. Open <http://localhost:3000>. Sign in with `asha.rao@example.com` / `Password@123`, or create an account.

To use another port or host, add it to `app.cors.allowed-origins` in the backend (or the environment variable
`APP_CORS_ALLOWED_ORIGINS`) and change `API_BASE` in [`js/config.js`](js/config.js).

## How it talks to the API

| User action | Calls |
|---|---|
| Browse, search, details | `GET /books`, `/books/search`, `/categories/{id}/books`, `/books/{id}`, `/books/{id}/related` |
| Add, change, remove cart items | `POST /cart/items`, `PUT /cart/items/{id}`, `DELETE /cart/items/{id}`, `GET /cart` |
| Sign in / out | `POST /auth/login`, `/auth/register`, `/auth/refresh`, `/auth/logout` |
| Checkout | `GET /addresses`, `POST /addresses`, `POST /orders` (with `Idempotency-Key`), `POST /payments` |
| Confirmation | `GET /payments/{id}/confirmation` |

All paths live in one `ENDPOINTS` table in [`js/config.js`](js/config.js); no page hard-codes a URL. Three paths differ
from the shorthand used in the brief, because the backend defines them differently:

| Shorthand | Real endpoint |
|---|---|
| `POST /cart/add` | `POST /cart/items` with `{bookId, quantity}` |
| `DELETE /cart/{id}` | `DELETE /cart/items/{itemId}` |
| `POST /payment` | `POST /payments` with `{orderId, method, paymentToken}` |

Behaviour worth knowing:

- **Guest cart.** Guests get a random id stored in `localStorage` and sent as `X-Session-Id`. The backend does not
  merge carts, so after sign-in the frontend adds the guest items to the account cart and deletes them from the guest cart.
- **Checkout.** The cart must belong to a signed-in user. The order is created as `PENDING_PAYMENT` and then paid.
  If the payment is declined (HTTP 402) the unpaid order is kept in `localStorage`, so the customer can pay again
  without creating a second order, even after a page reload.
- **Payment tokens.** The backend never accepts card numbers. This demo sends a fake token (`tok_visa_4242`, …) to
  the mock gateway. The checkbox "Simulate a declined payment" sends a `tok_fail…` token to test the failure path.
- **Prices and totals** shown in the cart are previews. The server calculates the real amounts when the order is created.
- **Categories.** The API has no "list categories" endpoint, so the chips come from `CONFIG.CATEGORIES` in `js/config.js`.
  The ids match the dev sample data. If you load `db/seed_data.sql` instead, use the ids listed in the comment in that file.
- **Covers.** The sample data has no cover images, so a cover is drawn from the title and author. A real `coverUrl` is used when present.

## Security notes

- All text from the API is escaped before it is put into the page (`esc()` in `ui.js`).
- Tokens are kept in `localStorage` to keep the demo simple. Any script running on the page can read them. For production,
  have the backend set the refresh token in an `httpOnly`, `Secure`, `SameSite` cookie and serve the site over HTTPS.
- Bootstrap is loaded from the jsDelivr CDN with Subresource Integrity hashes. To work offline, download both files
  into a `vendor/` folder and change the `<link>` and `<script>` tags.

## Browser support

Current Chrome, Edge, Firefox and Safari (ES modules, `fetch`, top-level `await`).
