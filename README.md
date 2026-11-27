# E-Bookstore Platform

![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 3.3](https://img.shields.io/badge/Spring%20Boot-3.3.5-6db33f)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-14%2B-336791)
![Build](https://img.shields.io/badge/build-Maven-c71a36)
![OpenAPI](https://img.shields.io/badge/OpenAPI-3.0-85ea2d)

REST backend for an online bookstore. Customers can browse and search the catalogue, get book recommendations, fill a
cart (as guest or signed in), place orders, pay, and cancel an order within 48 hours.

## Table of contents

1. [Project overview](#project-overview)
2. [Architecture](#architecture)
3. [Database design](#database-design)
4. [API endpoints](#api-endpoints)
5. [Setup instructions](#setup-instructions)
6. [Run instructions](#run-instructions)
7. [Swagger URL](#swagger-url)
8. [Testing steps](#testing-steps)
9. [Business rules](#business-rules)
10. [Project layout](#project-layout)
11. [Future enhancements](#future-enhancements)

---

## Project overview

| Capability | What it does |
|---|---|
| Registration, login, refresh | JWT access tokens (15 min) plus rotating, single-use refresh tokens (14 days) |
| Catalogue | Browse books, filter by category, author (id) and publisher (brand), sort, paginate |
| Search | PostgreSQL full-text search over title and description |
| Book details | Full details, authors, category, price, stock and rating |
| Recommendations | "Related books" for a book, ranked by a stored score |
| Cart | Guest carts (`X-Session-Id` header) and user carts, max 20 copies per book, stock checked |
| Orders | Idempotent checkout, price and address snapshots, order history with status filter |
| Cancellation | Only for `CONFIRMED` orders within 48 hours; restocks and refunds |
| Delivery addresses | List, add and update; one default address per user |
| Payments | Pluggable gateway (a mock is provided), purchase confirmation, retry after a failure |
| Web storefront | Bootstrap 5 frontend in [`frontend/`](frontend/README.md): listing, details, cart, checkout, confirmation |

**Tech stack:** Java 21, Spring Boot 3.3.5, Spring Web, Spring Data JPA (Hibernate), Spring Security (JWT with
jjwt), Flyway, PostgreSQL, springdoc-openapi, Lombok, Maven (wrapper included).

---

## Architecture

### System context

```mermaid
flowchart LR
    Web["Web / mobile client"] -->|HTTPS + JSON| API
    subgraph API["E-Bookstore API (Spring Boot 3, Java 21)"]
        direction TB
        SEC["Security filter chain<br/>JWT authentication"]
        CTRL["Controllers<br/>(validation, HTTP mapping)"]
        SVC["Services<br/>(business rules, transactions)"]
        REPO["Repositories<br/>(Spring Data JPA)"]
        GW["PaymentGateway interface"]
        JOBS["Scheduled jobs<br/>unpaid-order expiry, token cleanup"]
        SEC --> CTRL --> SVC --> REPO
        SVC --> GW
        JOBS --> SVC
    end
    REPO --> DB[("PostgreSQL<br/>schema owned by Flyway")]
    GW -.-> PSP["Payment provider<br/>(MockPaymentGateway today)"]
```

### Layers

| Layer | Package (`com.bob.ebookstore`) | Responsibility |
|---|---|---|
| Config | `config` | Security rules, OpenAPI, JPA auditing, scheduling, typed `app.*` properties |
| Security | `security` | JWT creation and validation, request filter, JSON 401/403 responses |
| Controller | `controller` | REST endpoints, request validation, status codes |
| Service | `service`, `service.payment` | Business rules, transactions, payment gateway abstraction |
| Repository | `repository` | Spring Data JPA repositories and specifications |
| Entity | `entity` | JPA entities and enums |
| DTO / mapper | `dto`, `mapper` | Immutable request and response records, entity to DTO mapping |
| Exception | `exception` | API exceptions and one `GlobalExceptionHandler` producing RFC 7807 errors |

### Checkout flow

```mermaid
sequenceDiagram
    actor C as Customer
    participant A as API
    participant D as PostgreSQL
    participant P as Payment gateway
    C->>A: POST /cart/items (repeat for each book)
    C->>A: POST /orders (Idempotency-Key, addressId)
    A->>D: lock books, check stock, reserve stock, snapshot prices and address
    A-->>C: 201 order PENDING_PAYMENT
    C->>A: POST /payments (orderId, method, paymentToken)
    A->>P: charge(token, amount)
    alt approved
        P-->>A: success
        A->>D: payment SUCCESS, order CONFIRMED
        A-->>C: 201 payment
        C->>A: GET /payments/{id}/confirmation
        A-->>C: purchase confirmation
    else declined
        P-->>A: declined
        A->>D: payment FAILED, order PAYMENT_FAILED
        A-->>C: 402 (retry allowed)
    end
```

### Design decisions

- **Flyway owns the schema.** Hibernate runs with `ddl-auto=validate`, so a mismatch fails at startup.
- **Stateless API.** Access tokens are JWTs; refresh tokens are opaque, stored only as a SHA-256 hash, rotated on
  every use. Re-using a used refresh token revokes the whole login session.
- **No card data.** The API accepts only a single-use gateway token, never card numbers or CVV.
- **Idempotent checkout.** `POST /orders` requires an `Idempotency-Key`; a replay returns the original order.
- **Prices come from the database.** Client-sent prices are ignored; order items keep a snapshot of title and price.
- **Consistent errors.** All errors are `application/problem+json` (RFC 7807) with a field list for validation.

---

## Database design

PostgreSQL, 13 tables. The full DDL is in [`db/schema.sql`](db/schema.sql) and in the Flyway migrations
[`V1__init_schema.sql`](src/main/resources/db/migration/V1__init_schema.sql) and
[`V3__refresh_tokens.sql`](src/main/resources/db/migration/V3__refresh_tokens.sql).

```mermaid
erDiagram
    USERS ||--o{ ADDRESSES : has
    USERS ||--o{ CARTS : owns
    USERS ||--o{ ORDERS : places
    USERS ||--o{ REFRESH_TOKENS : holds
    USERS ||--o{ RECOMMENDATIONS : "personalised for"
    CATEGORIES ||--o{ CATEGORIES : "parent of"
    CATEGORIES ||--o{ BOOKS : contains
    BOOKS }o--o{ AUTHORS : "written by (book_authors)"
    BOOKS ||--o{ CART_ITEMS : "added as"
    BOOKS ||--o{ ORDER_ITEMS : "sold as"
    BOOKS ||--o{ RECOMMENDATIONS : "source / target"
    CARTS ||--o{ CART_ITEMS : holds
    ADDRESSES ||--o{ ORDERS : "ships to"
    ORDERS ||--|{ ORDER_ITEMS : contains
    ORDERS ||--o{ PAYMENTS : "paid by"

    USERS {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar role "CUSTOMER or ADMIN"
        boolean enabled
    }
    BOOKS {
        bigint id PK
        varchar isbn UK
        varchar title
        bigint category_id FK
        numeric mrp
        numeric sale_price
        int stock_qty
        numeric avg_rating
    }
    ORDERS {
        bigint id PK
        varchar order_number UK
        bigint user_id FK
        bigint address_id FK
        jsonb shipping_address "snapshot"
        varchar status
        numeric total_amount
        timestamptz cancellable_until
        varchar idempotency_key UK
    }
    PAYMENTS {
        bigint id PK
        bigint order_id FK
        varchar method
        varchar status
        numeric amount
        varchar gateway_txn_id UK
    }
```

### Tables

| Table | Purpose | Notable constraints |
|---|---|---|
| `users` | Accounts | Unique `lower(email)`, role `CUSTOMER`/`ADMIN`, phone format check |
| `addresses` | Delivery addresses | `deleted` flag for soft delete, at most one default address per user (partial unique index) |
| `categories` | Hierarchical categories | Unique slug, a category cannot be its own parent |
| `authors`, `book_authors` | Authors and the many-to-many link to books | Composite primary key |
| `books` | Catalogue | Unique ISBN, `sale_price <= mrp`, `stock_qty >= 0`, GIN full-text index |
| `carts`, `cart_items` | Guest and user carts | One active cart per user and per session, quantity 1 to 20 |
| `orders` | Orders | `total = subtotal - discount + tax + shipping`, cancelled state and `cancelled_at` must agree, unique idempotency key |
| `order_items` | Order lines | `line_total = unit_price * quantity`, price and title snapshot |
| `payments` | Payment attempts | One `SUCCESS`/`REFUNDED` payment per order (partial unique index), amount > 0 |
| `recommendations` | `RELATED` (book to book) and `PERSONALIZED` (user to book) | Check constraint on the row shape |
| `refresh_tokens` | Hashed refresh tokens grouped by login family | Unique hash |

### Status values

| Entity | Values |
|---|---|
| Order | `PENDING_PAYMENT`, `PAYMENT_FAILED`, `CONFIRMED`, `SHIPPED`, `DELIVERED`, `CANCELLED` |
| Payment | `INITIATED`, `SUCCESS`, `FAILED`, `REFUNDED` |
| Payment method | `CREDIT_CARD`, `DEBIT_CARD`, `UPI`, `NET_BANKING`, `WALLET` |
| Cart | `ACTIVE`, `CHECKED_OUT`, `ABANDONED` |

### Sample data

| File | Contents | Used by |
|---|---|---|
| [`src/main/resources/db/seed/V2__sample_data.sql`](src/main/resources/db/seed/V2__sample_data.sql) | Small data set (4 users, 6 books, 4 orders) | Loaded automatically by the `dev` profile and by the tests |
| [`db/seed_data.sql`](db/seed_data.sql) | Larger data set: 5 categories, 10 authors, 25 books, 10 users, 11 addresses, 15 orders, 20 payments | Manual load into an empty database (see [Setup](#load-the-larger-seed-data-optional)) |

All sample users have the password `Password@123`.

---

## API endpoints

Base URL: `http://localhost:8080/api/v1`. Machine-readable contract: [`api/openapi.yaml`](api/openapi.yaml)
(22 operations, checked against the running application by a contract test).

| Auth column | Meaning |
|---|---|
| Public | No token needed |
| Optional | Works for guests (`X-Session-Id` header) and for signed-in users (a bearer token wins) |
| Bearer | `Authorization: Bearer <accessToken>` required |

### Authentication and user

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/auth/register` | Public | Create a customer account (201) |
| POST | `/auth/login` | Public | Returns `accessToken` and `refreshToken` |
| POST | `/auth/refresh` | Public | Exchange a refresh token for a new pair (the old token becomes invalid) |
| POST | `/auth/logout` | Public | Revoke the login session (always 204) |
| GET | `/users/me` | Bearer | Current user profile |

### Catalogue

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/books` | Public | Paginated list. Query: `page`, `size` (1-100), `sort` (`relevance`, `price_asc`, `price_desc`, `rating_desc`, `newest`), `categoryId`, `author`, `publisher`, `language`, `minPrice`, `maxPrice` |
| GET | `/books/search?q=` | Public | Full-text search, `q` 2 to 100 characters, plus `page`, `size` |
| GET | `/books/{bookId}` | Public | Book details |
| GET | `/books/{bookId}/related?limit=` | Public | Related books, `limit` 1 to 20 (default 6) |
| GET | `/categories/{categoryId}/books` | Public | Books of a category, including its sub-categories |

### Cart

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/cart` | Optional | Current cart with totals |
| POST | `/cart/items` | Optional | Add a book (`bookId`, `quantity` 1 to 20) |
| PUT | `/cart/items/{itemId}` | Optional | Change the quantity |
| DELETE | `/cart/items/{itemId}` | Optional | Remove an item |

### Addresses

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/addresses` | Bearer | List the user's addresses |
| POST | `/addresses` | Bearer | Add an address |
| PUT | `/addresses/{addressId}` | Bearer | Update an address |

### Orders and payments

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/orders` | Bearer | Create an order from the cart. Header `Idempotency-Key` (1 to 64 chars). 201 on first call, 200 on replay |
| GET | `/orders` | Bearer | Order history. Query: `page`, `size`, `status` |
| POST | `/orders/{orderId}/cancel` | Bearer | Cancel within 48 hours (optional body `{"reason": "..."}`) |
| POST | `/payments` | Bearer | Pay an order: `{"orderId", "method", "paymentToken"}`. 402 if declined |
| GET | `/payments/{paymentId}/confirmation` | Bearer | Purchase confirmation (only for successful payments) |

### Error format

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Validation failed",
  "instance": "/api/v1/auth/register",
  "errors": [{ "field": "email", "message": "must be a well-formed email address" }]
}
```

Common status codes: `400` validation, `401` missing or invalid token, `402` payment declined, `404` not found,
`409` conflict (duplicate email, wrong order state, insufficient stock), `422` cancellation window closed.

### Quick example

```bash
BASE=http://localhost:8080/api/v1

# 1. log in (dev profile sample user)
TOKEN=$(curl -s $BASE/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"asha.rao@example.com","password":"Password@123"}' | jq -r .accessToken)

# 2. add a book to the cart, then create an order for address 1
curl -s $BASE/cart/items -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"bookId":1,"quantity":1}'
curl -s $BASE/orders -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $(uuidgen)" -d '{"addressId":1}'

# 3. pay (orderId from the previous response)
curl -s $BASE/payments -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"orderId":5,"method":"UPI","paymentToken":"tok_demo"}'
```

---

## Setup instructions

### Prerequisites

| Tool | Version | Notes |
|---|---|---|
| JDK | 21 | `java -version` must show 21 |
| PostgreSQL | 14 or newer | A `docker-compose.yml` with PostgreSQL 16 is included |
| Docker | optional | Only to start the database with `docker compose` |
| Maven | not needed | Use the wrapper: `./mvnw` (`mvnw.cmd` on Windows) |

### 1. Clone

```bash
git clone <your-repository-url>
cd BOB-eBook
```

### 2. Start PostgreSQL

With Docker:

```bash
docker compose up -d     # database, user and password are all "ebookstore", port 5432
```

Without Docker, create the database yourself:

```sql
CREATE USER ebookstore WITH PASSWORD 'ebookstore';
CREATE DATABASE ebookstore OWNER ebookstore;
```

### 3. Configuration

Defaults are in [`application.properties`](src/main/resources/application.properties). Override them with
environment variables:

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/ebookstore` | JDBC URL |
| `DB_USERNAME` | `ebookstore` | Database user |
| `DB_PASSWORD` | `ebookstore` | Database password |
| `JWT_SECRET` | development-only value | Signing secret, **at least 32 characters. Always set your own outside development.** |

Other settings (`app.*`): `app.jwt.expiration-seconds` (900), `app.jwt.refresh-expiration-seconds` (1209600),
`app.order.cancel-window-hours` (48), `app.order.unpaid-expiry-minutes` (30), `app.order.shipping-fee` (40.00),
`app.order.free-shipping-threshold` (500.00), `app.order.currency` (INR), `app.cors.allowed-origins`.

### Load the larger seed data (optional)

The `dev` profile already loads a small data set. To use the larger one
([`db/seed_data.sql`](db/seed_data.sql)), start the app once **without** the `dev` profile so Flyway creates the
schema, stop it, then load the file into the empty tables:

```bash
psql -h localhost -U ebookstore -d ebookstore -v ON_ERROR_STOP=1 -f db/seed_data.sql
```

Do not combine it with the `dev` profile: both files use the same ids. The file has a commented-out reset block if
you need to reload.

---

## Run instructions

```bash
# development: schema + small sample data
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev          # Windows: mvnw.cmd ...

# schema only (no sample data)
./mvnw spring-boot:run

# production-style jar
./mvnw clean package -DskipTests
JWT_SECRET='replace-with-a-long-random-secret-of-32+chars' \
DB_URL=jdbc:postgresql://db-host:5432/ebookstore DB_USERNAME=... DB_PASSWORD=... \
java -jar target/ebookstore-1.0.0.jar
```

PowerShell: set variables with `$env:JWT_SECRET = '...'` before `java -jar`.

Verify:

```bash
curl http://localhost:8080/api/v1/actuator/health      # {"status":"UP"}
```

Sample logins (dev profile): `asha.rao@example.com`, `vikram.nair@example.com`, `meera.iyer@example.com`,
`admin@ebookstore.example`, all with `Password@123`.

Web storefront. Spring Boot serves it itself from `src/main/resources/static`, so once the backend is running just open
<http://localhost:8080/api/v1/index.html>. There is nothing else to start and no CORS setup is needed.

A second copy of the storefront in [`frontend/`](frontend/README.md) can run on its own static server (it needs the
backend's CORS origin `http://localhost:3000`):

```bash
cd frontend && python -m http.server 3000      # then open http://localhost:3000
```

---

## Swagger URL

| What | URL |
|---|---|
| **Swagger UI** | <http://localhost:8080/api/v1/swagger-ui.html> |
| OpenAPI JSON (generated) | <http://localhost:8080/api/v1/v3/api-docs> |
| OpenAPI contract (file) | [`api/openapi.yaml`](api/openapi.yaml) |
| Health | <http://localhost:8080/api/v1/actuator/health> |

To call protected endpoints in Swagger UI: run `POST /auth/login`, copy the `accessToken`, click **Authorize** and
paste the token.

---

## Testing steps

### Automated tests

```bash
./mvnw test              # Windows: mvnw.cmd test
```

- **61 tests**, no Docker or local database needed: the tests start an embedded PostgreSQL.
- They run the whole application with the Flyway schema and the sample data.

| Area | Test class |
|---|---|
| Registration, login, profile | `UserApiTest` |
| Refresh tokens and logout | `RefreshTokenApiTest` |
| Catalogue, search, related books | `BookApiTest` |
| Cart and addresses | `CartAndAddressApiTest` |
| Orders, payments, cancellation, stock concurrency, idempotency | `OrderAndPaymentApiTest` |
| 48-hour rule (unit level) | `OrderCancellationTest` |
| Generated OpenAPI document equals `api/openapi.yaml` | `OpenApiContractTest` |

### Manual test cases

[`docs/API_TEST_CASES.md`](docs/API_TEST_CASES.md) (also as [CSV](docs/API_TEST_CASES.csv) for Excel) lists 420 test
cases for every endpoint, split into Positive, Negative, Validation and Boundary, each with ID, scenario, input,
expected result and priority.

### Manual smoke test

1. Start the app with the `dev` profile and open Swagger UI.
2. `POST /auth/login` as `asha.rao@example.com` / `Password@123`, then **Authorize** with the token.
3. `GET /books`, `GET /books/search?q=art`, `GET /books/3/related`.
4. `POST /cart/items` with `{"bookId":1,"quantity":1}`, then `GET /cart`.
5. `POST /orders` with an `Idempotency-Key` header and `{"addressId":1}`. Status is `PENDING_PAYMENT`.
6. `POST /payments` with the order id, `"method":"UPI"` and any `paymentToken` such as `tok_demo`. The order becomes
   `CONFIRMED`.
7. `GET /payments/{id}/confirmation`.
8. `POST /orders/{id}/cancel`. The order is `CANCELLED` and the payment `REFUNDED`.
9. To see a declined payment, create another order (steps 4 and 5) and pay it with `paymentToken` `tok_fail_demo`.
   The response is 402 and the order becomes `PAYMENT_FAILED`; paying again with a normal token succeeds.

---

## Business rules

- **Shipping:** 40.00 when the subtotal is below 500.00, free from 500.00.
- **Stock:** reserved when the order is created, released on cancellation or when an unpaid order expires
  (30 minutes). Concurrent checkouts of the last copy cannot oversell.
- **Cancellation:** only `CONFIRMED` orders (409 otherwise), only before `cancellableUntil` (422 afterwards).
  The payment is refunded.
- **Idempotency:** the same `Idempotency-Key` from the same user returns the original order; a key used by another
  user gives 409.
- **Payments:** the mock gateway declines any token that starts with `tok_fail`. A trailing 4-digit group in the
  token becomes `cardLast4` for card methods.
- **Guest carts:** identified by `X-Session-Id` (1 to 64 characters). Checkout and orders always require sign-in.
- **Recommendations:** `RELATED` rows feed `GET /books/{id}/related`.

---

## Project layout

```
api/openapi.yaml                    OpenAPI 3 contract (22 operations)
db/schema.sql                       standalone schema + small sample data
db/seed_data.sql                    larger seed data (5 / 25 / 10 / 15 / 20 rows)
docs/API_TEST_CASES.{md,csv}        420 manual API test cases
frontend/                           standalone storefront (ES modules, own server on :3000), see frontend/README.md
src/main/resources/static           storefront served by Spring Boot: index, book-details, cart, checkout,
                                    order-confirmation (.html), styles.css, app.js
docker-compose.yml                  PostgreSQL 16
src/main/resources/db/migration     Flyway V1 schema, V3 refresh tokens
src/main/resources/db/seed          Flyway V2 sample data (dev profile only)
src/main/java/com/bob/ebookstore    config, security, controller, service, repository, entity, dto, mapper, exception
src/test/java/com/bob/ebookstore    integration tests on embedded PostgreSQL
```

---

## Future enhancements

- **Buy Again and personalised home page:** expose an endpoint that returns "recommended for you" and previously
  ordered books. The `PERSONALIZED` recommendation rows already exist in the database; no endpoint serves them yet.
- **Real payment provider:** implement `PaymentGateway` for Razorpay, Stripe or similar, with webhooks for
  asynchronous results.
- **Gift points and coupons:** redeemable points and discount codes at checkout (the order already has a
  `discount_amount`).
- **Categories, authors and brands endpoints:** list endpoints for navigation menus (today they are reached through
  book filters).
- **Reviews and ratings:** let customers rate and review books; update `avg_rating` from real data.
- **Admin back office:** catalogue, stock, order and shipment management using the existing `ADMIN` role.
- **Shipment tracking:** shipping-rate calculation, delivery estimates and status updates for `SHIPPED` and
  `DELIVERED`.
- **Notifications:** order confirmation and cancellation e-mails or SMS.
- **Recommendation engine:** compute scores from purchases and views instead of storing them by hand.
- **Operations:** rate limiting, Redis cache for the catalogue, Prometheus metrics, distributed tracing, a
  Dockerfile and CI pipeline (build, test, image push).
- **Security hardening:** secrets from a vault, account lockout after repeated failed logins, e-mail verification and
  password reset.

---

## License

Add a license file before publishing the repository (for example MIT or Apache-2.0).
