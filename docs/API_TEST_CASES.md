# E-Bookstore API Test Cases

Total: **420** test cases across **24** API groups. Base path: `/api/v1`. The same data is in [API_TEST_CASES.csv](API_TEST_CASES.csv) (opens in Excel).

## How to read this document

- **Test Case ID** = `TC-<API group>-<type letter><nn>`. Type letters: `P` Positive, `N` Negative, `V` Validation, `B` Boundary.
- **Priority**: `P1` critical (security, money, data integrity, core flow), `P2` important, `P3` minor or cosmetic.
- **Verification**: expected results were checked against the running application (embedded PostgreSQL integration tests, seed data in `V2__sample_data.sql`). Rows ending with `[not executed]` come from code reading and were not run.
- **Seed data** (dev profile): users `asha@example.com` (id 1), `vikram@example.com` (2), `meera@example.com` (3), `admin@ebookstore.example` (4); all with password `Password@123`. Books 1 to 6, orders 1 to 4, addresses 1 to 4.
- Seed order 2 is cancellable only within 48 hours of seeding, so cancellation cases that use it are time dependent.
- Errors use RFC 7807 `application/problem+json` with `type, title, status, detail, instance`. Validation errors add `errors:[{field,message}]`.

## Summary

| Group | API Name | Endpoint | Positive | Negative | Validation | Boundary | Total |
|---|---|---|---:|---:|---:|---:|---:|
| REG | Register User | `POST /auth/register` | 7 | 5 | 9 | 14 | 35 |
| LGN | Login | `POST /auth/login` | 5 | 6 | 5 | 2 | 18 |
| RFT | Refresh Token | `POST /auth/refresh` | 4 | 11 | 5 | 2 | 22 |
| LGO | Logout | `POST /auth/logout` | 6 | 0 | 2 | 1 | 9 |
| PRF | Get User Profile | `GET /users/me` | 2 | 10 | 0 | 0 | 12 |
| BKL | Get All Books | `GET /books` | 14 | 6 | 5 | 8 | 33 |
| BKS | Search Books | `GET /books/search` | 9 | 6 | 3 | 5 | 23 |
| BKD | Get Book Details | `GET /books/{bookId}` | 3 | 3 | 2 | 3 | 11 |
| BKR | Get Related Books | `GET /books/{bookId}/related` | 4 | 2 | 1 | 4 | 11 |
| BKC | Get Books By Category | `GET /categories/{categoryId}/books` | 4 | 2 | 1 | 3 | 10 |
| CRG | Get Cart | `GET /cart` | 6 | 4 | 0 | 3 | 13 |
| CRA | Add To Cart | `POST /cart/items` | 5 | 8 | 4 | 6 | 23 |
| CRU | Update Cart Item | `PUT /cart/items/{itemId}` | 2 | 5 | 2 | 3 | 12 |
| CRD | Remove Cart Item | `DELETE /cart/items/{itemId}` | 2 | 4 | 1 | 0 | 7 |
| ORC | Create Order | `POST /orders` | 8 | 11 | 4 | 8 | 31 |
| ORH | Get Order History | `GET /orders` | 8 | 4 | 2 | 3 | 17 |
| ORX | Cancel Order | `POST /orders/{orderId}/cancel` | 6 | 13 | 2 | 2 | 23 |
| PAY | Process Payment | `POST /payments` | 6 | 7 | 8 | 2 | 23 |
| PCF | Get Payment Confirmation | `GET /payments/{paymentId}/confirmation` | 2 | 7 | 1 | 0 | 10 |
| ADL | List Addresses | `GET /addresses` | 4 | 1 | 0 | 0 | 5 |
| ADA | Add Address | `POST /addresses` | 7 | 3 | 6 | 15 | 31 |
| ADU | Update Address | `PUT /addresses/{addressId}` | 5 | 3 | 4 | 2 | 14 |
| SEC | Cross-cutting: security, errors, CORS | `all endpoints` | 4 | 8 | 1 | 4 | 17 |
| E2E | End-to-end flows | `multiple endpoints` | 10 | 0 | 0 | 0 | 10 |
| | **Total** | | **133** | **129** | **68** | **90** | **420** |

## REG - Register User

Endpoint: `POST /auth/register`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-REG-P01 | Register User | Register with all fields | `{"email":"asha2@example.com","password":"S3cure#Pass1","firstName":"Asha","lastName":"Rao","phone":"+919800000011"}` | 201 Created. `Location` header ends with `/users/me`. Body has id, email, firstName, lastName, phone, role=CUSTOMER, createdAt. Body has no password or passwordHash. | P1 | Positive |
| TC-REG-P02 | Register User | Register with required fields only | `{"email":"min@example.com","password":"12345678","firstName":"Min"}` | 201. lastName and phone are absent from the body. role=CUSTOMER. | P2 | Positive |
| TC-REG-P03 | Register User | Email is stored in lower case | email `Mixed.User@Example.COM` | 201. Body email = `mixed.user@example.com`. | P2 | Positive |
| TC-REG-P04 | Register User | Email with a plus tag is accepted | email `user+tag@example.com` | 201. | P3 | Positive |
| TC-REG-P05 | Register User | New user can log in right after registering | Register, then POST /auth/login with the same credentials | Login returns 200 with accessToken and refreshToken. | P1 | Positive |
| TC-REG-P06 | Register User | Text that looks like SQL is stored as plain data | firstName `Robert'); DROP TABLE users;--` | 201. firstName is echoed unchanged. The users table still exists. | P2 | Positive |
| TC-REG-P07 | Register User | Unknown field `role` is ignored (no privilege escalation) | Valid body plus `"role":"ADMIN"` | 201. Body role=CUSTOMER. | P1 | Positive |
| TC-REG-N01 | Register User | Duplicate email | Register the same email twice | Second call: 409 problem+json, detail `Email is already registered`. | P1 | Negative |
| TC-REG-N02 | Register User | Duplicate email in a different case | Register `a@x.com`, then `A@X.COM` | 409 `Email is already registered`. | P1 | Negative |
| TC-REG-N03 | Register User | Wrong content type | Content-Type `text/plain`, body `hello` | 415 Unsupported Media Type. | P3 | Negative |
| TC-REG-N04 | Register User | Malformed JSON | `{not json` | 400 problem+json, detail `Failed to read request`. | P2 | Negative |
| TC-REG-N05 | Register User | Empty JSON object | `{}` | 400 `Validation failed`. errors contain email, password, firstName. [not executed] | P2 | Negative |
| TC-REG-V01 | Register User | Email missing | Body without `email` | 400. errors has field `email`. | P1 | Validation |
| TC-REG-V02 | Register User | Email is not an email address | email `not-an-email` | 400. errors: field `email`, message `must be a well-formed email address`. | P1 | Validation |
| TC-REG-V03 | Register User | Email without a dot in the domain | email `user@domain` | 400. errors: field `email`. | P2 | Validation |
| TC-REG-V04 | Register User | Email containing a space | email `a b@example.com` | 400. errors: field `email`. | P3 | Validation |
| TC-REG-V05 | Register User | Password made only of spaces | password 8 spaces | 400. errors: field `password`, message `must not be blank`. | P2 | Validation |
| TC-REG-V06 | Register User | First name made only of spaces | firstName `   ` | 400. errors: field `firstName`, message `must not be blank`. | P2 | Validation |
| TC-REG-V07 | Register User | Phone contains letters | phone `abc` | 400. errors: field `phone`, message `must be 7 to 15 digits, optionally starting with +`. | P2 | Validation |
| TC-REG-V08 | Register User | Phone contains dashes | phone `98-000-00001` | 400. errors: field `phone`. | P3 | Validation |
| TC-REG-V09 | Register User | All invalid at once | `{"email":"not-an-email","password":"short","phone":"abc"}` | 400. errors list contains email, password, firstName and phone. | P2 | Validation |
| TC-REG-B01 | Register User | Password 7 characters (min-1) | password `1234567` | 400. errors: field `password`, message `size must be between 8 and 72`. | P1 | Boundary |
| TC-REG-B02 | Register User | Password 8 characters (min) | password `12345678` | 201. | P1 | Boundary |
| TC-REG-B03 | Register User | Password 72 characters (max) | password of 72 `p` | 201. | P2 | Boundary |
| TC-REG-B04 | Register User | Password 73 characters (max+1) | password of 73 `p` | 400. errors: field `password`. | P1 | Boundary |
| TC-REG-B05 | Register User | First name 100 characters (max) | firstName of 100 `f` | 201. | P3 | Boundary |
| TC-REG-B06 | Register User | First name 101 characters (max+1) | firstName of 101 `f` | 400. errors: field `firstName`, message `size must be between 0 and 100`. | P2 | Boundary |
| TC-REG-B07 | Register User | Last name 101 characters (max+1) | lastName of 101 `l` | 400. errors: field `lastName`. | P3 | Boundary |
| TC-REG-B08 | Register User | Phone 6 digits (min-1) | phone `123456` | 400. errors: field `phone`. | P2 | Boundary |
| TC-REG-B09 | Register User | Phone 7 digits (min) | phone `1234567` | 201. | P2 | Boundary |
| TC-REG-B10 | Register User | Phone with `+` and 15 digits (max) | phone `+123456789012345` | 201. | P2 | Boundary |
| TC-REG-B11 | Register User | Phone 16 digits (max+1) | phone `1234567890123456` | 400. errors: field `phone`. | P2 | Boundary |
| TC-REG-B12 | Register User | Email local part 64 characters (max) | email of 64 `a` + `@x.com` | 201. | P3 | Boundary |
| TC-REG-B13 | Register User | Email local part 65 characters (max+1) | email of 65 `a` + `@x.com` | 400. errors: field `email`. | P3 | Boundary |
| TC-REG-B14 | Register User | Email longer than 255 characters | email with a 258 character domain part | 400. errors: field `email` (`size must be between 0 and 255`). | P3 | Boundary |

## LGN - Login

Endpoint: `POST /auth/login`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-LGN-P01 | Login | Login with a seed user | `{"email":"asha.rao@example.com","password":"Password@123"}` | 200. accessToken (JWT), tokenType=Bearer, expiresIn=900, refreshToken non-empty, refreshExpiresIn=1209600, user.email=asha.rao@example.com, user.lastLoginAt set. | P1 | Positive |
| TC-LGN-P02 | Login | Email is not case sensitive | email `ASHA.RAO@EXAMPLE.COM` | 200. | P2 | Positive |
| TC-LGN-P03 | Login | Login with an account registered a moment ago | Register, then login | 200 with both tokens. | P1 | Positive |
| TC-LGN-P04 | Login | Two logins give independent sessions | Login twice with the same user | Two different refreshToken values, both usable (see TC-RFT-P04). | P2 | Positive |
| TC-LGN-P05 | Login | Admin account can log in | `admin@ebookstore.example` / `Password@123` | 200. user.role=ADMIN. | P3 | Positive |
| TC-LGN-N01 | Login | Wrong password | Valid email, password `wrong-password` | 401 problem+json, detail `Invalid email or password`. | P1 | Negative |
| TC-LGN-N02 | Login | Unknown email | `nobody@example.com` | 401 with the same detail as N01 (accounts cannot be enumerated). | P1 | Negative |
| TC-LGN-N03 | Login | Disabled account | User with enabled=false and correct password | 401 `Invalid email or password`. | P1 | Negative |
| TC-LGN-N04 | Login | Malformed JSON | `{not json` | 400 problem+json. | P2 | Negative |
| TC-LGN-N05 | Login | Very long password | password of 1000 characters | 401 `Invalid email or password`. No 500. | P3 | Negative |
| TC-LGN-N06 | Login | SQL injection style password | valid email, password `' OR '1'='1` | 401. [not executed] | P2 | Negative |
| TC-LGN-V01 | Login | Empty object | `{}` | 400. errors contain email and password (`must not be blank`). | P2 | Validation |
| TC-LGN-V02 | Login | Blank password | password `""` | 400. errors: field `password`, message `must not be blank`. | P2 | Validation |
| TC-LGN-V03 | Login | Email is not an email address | email `not-an-email` | 400. errors: field `email`, message `must be a well-formed email address`. | P2 | Validation |
| TC-LGN-V04 | Login | Email with leading and trailing spaces | email ` asha.rao@example.com ` | 400. errors: field `email` (validation runs before trimming). | P3 | Validation |
| TC-LGN-V05 | Login | SQL injection style email | email `' OR '1'='1` | 400. errors: field `email`. [not executed] | P2 | Validation |
| TC-LGN-B01 | Login | Access token lifetime | Decode the JWT from a login | expiresIn=900 and the `exp` claim is `iat` + 900 seconds. | P2 | Boundary |
| TC-LGN-B02 | Login | Refresh token lifetime | Login, then read refresh_tokens.expires_at | refreshExpiresIn=1209600 and expires_at = created_at + 14 days. [not executed] | P2 | Boundary |

## RFT - Refresh Token

Endpoint: `POST /auth/refresh`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-RFT-P01 | Refresh Token | Refresh with a valid token | `{"refreshToken":"<token from login>"}` | 200. New accessToken, new refreshToken (different from the old one), tokenType=Bearer, expiresIn=900, user.email. | P1 | Positive |
| TC-RFT-P02 | Refresh Token | New access token is usable | GET /users/me with the new accessToken | 200 with the user profile. | P1 | Positive |
| TC-RFT-P03 | Refresh Token | Rotation can be repeated | Refresh, then refresh again with the newest token, several times | 200 every time. | P2 | Positive |
| TC-RFT-P04 | Refresh Token | Two devices are independent | Login twice (device A, B). Refresh A. Refresh B. | Both 200. | P2 | Positive |
| TC-RFT-N01 | Refresh Token | Reuse of an already used token | Refresh with token T, then refresh with T again | Second call: 401 problem+json, detail `Invalid or expired refresh token`. | P1 | Negative |
| TC-RFT-N02 | Refresh Token | Reuse revokes the whole session | After N01, refresh with the newer token issued for T | 401 (token family revoked, user must log in again). | P1 | Negative |
| TC-RFT-N03 | Refresh Token | Reuse on one device does not affect another | Reuse a token of device A, then refresh with device B token | Device A: 401. Device B: 200. | P2 | Negative |
| TC-RFT-N04 | Refresh Token | Unknown token | `{"refreshToken":"not-a-real-token"}` | 401 `Invalid or expired refresh token`. | P1 | Negative |
| TC-RFT-N05 | Refresh Token | Expired token | Set expires_at to the past, then refresh | 401 `Invalid or expired refresh token`. | P1 | Negative |
| TC-RFT-N06 | Refresh Token | Token after logout | Logout, then refresh with the same token | 401. | P1 | Negative |
| TC-RFT-N07 | Refresh Token | Disabled user | Set users.enabled=false, then refresh | 401. | P1 | Negative |
| TC-RFT-N08 | Refresh Token | Concurrent use of one token | 4 simultaneous refreshes with the same token | At most one 200. All others 401. | P1 | Negative |
| TC-RFT-N09 | Refresh Token | Wrong HTTP method | GET /auth/refresh | 405 Method Not Allowed. | P3 | Negative |
| TC-RFT-N10 | Refresh Token | Wrong content type | Content-Type `text/plain` | 415. | P3 | Negative |
| TC-RFT-N11 | Refresh Token | Access token used as refresh token | `refreshToken` = the JWT access token | 400. errors: field `refreshToken` (a JWT is longer than 200 characters). | P2 | Negative |
| TC-RFT-V01 | Refresh Token | Missing field | `{}` | 400. errors: field `refreshToken`, message `must not be blank`. | P1 | Validation |
| TC-RFT-V02 | Refresh Token | Empty string | `{"refreshToken":""}` | 400 `must not be blank`. | P2 | Validation |
| TC-RFT-V03 | Refresh Token | Whitespace only | `{"refreshToken":"   "}` | 400 `must not be blank`. | P2 | Validation |
| TC-RFT-V04 | Refresh Token | Null value | `{"refreshToken":null}` | 400 `must not be blank`. | P2 | Validation |
| TC-RFT-V05 | Refresh Token | No request body | POST with Content-Type JSON and no body | 400 `Failed to read request`. | P2 | Validation |
| TC-RFT-B01 | Refresh Token | Token of 200 characters (max) | `refreshToken` of 200 `r` | Passes validation; 401 `Invalid or expired refresh token` (unknown token). | P3 | Boundary |
| TC-RFT-B02 | Refresh Token | Token of 201 characters (max+1) | `refreshToken` of 201 `r` | 400. errors: field `refreshToken`, message `size must be between 0 and 200`. | P2 | Boundary |

## LGO - Logout

Endpoint: `POST /auth/logout`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-LGO-P01 | Logout | Logout with a valid refresh token | `{"refreshToken":"<token>"}` | 204 No Content. A refresh with the same token then returns 401. | P1 | Positive |
| TC-LGO-P02 | Logout | Logout twice | Repeat P01 with the same token | 204 both times. | P2 | Positive |
| TC-LGO-P03 | Logout | Logout with an unknown token | `{"refreshToken":"nope"}` | 204 (no information is leaked). | P2 | Positive |
| TC-LGO-P04 | Logout | Logout with the newest token after several refreshes | Login, refresh twice, logout with the last token | 204. Refresh with the last token returns 401. | P1 | Positive |
| TC-LGO-P05 | Logout | Logout does not end other sessions | Login on device A and B, logout device A, refresh device B | Device B: 200. [not executed] | P2 | Positive |
| TC-LGO-P06 | Logout | Access token stays valid until it expires | Logout, then GET /users/me with the old access token | 200 until the 15 minute expiry (documented limitation). [not executed] | P3 | Positive |
| TC-LGO-V01 | Logout | Missing field | `{}` | 400. errors: field `refreshToken`, message `must not be blank`. | P2 | Validation |
| TC-LGO-V02 | Logout | No request body | POST with no body | 400 `Failed to read request`. [not executed] | P3 | Validation |
| TC-LGO-B01 | Logout | Token of 201 characters (max+1) | `refreshToken` of 201 `r` | 400. errors: field `refreshToken`, message `size must be between 0 and 200`. | P3 | Boundary |

## PRF - Get User Profile

Endpoint: `GET /users/me`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-PRF-P01 | Get User Profile | Profile of the logged-in user | `Authorization: Bearer <accessToken>` | 200. id, email, firstName, lastName, phone, role, createdAt. No password fields. | P1 | Positive |
| TC-PRF-P02 | Get User Profile | Profile of the admin | Admin access token | 200. role=ADMIN. | P3 | Positive |
| TC-PRF-N01 | Get User Profile | No Authorization header | none | 401 problem+json, detail `Missing, invalid or expired token`. | P1 | Negative |
| TC-PRF-N02 | Get User Profile | Garbage token | `Bearer garbage.token.value` | 401. | P1 | Negative |
| TC-PRF-N03 | Get User Profile | Expired access token | JWT signed with the right key, `exp` in the past | 401. | P1 | Negative |
| TC-PRF-N04 | Get User Profile | Tampered signature | Valid JWT with the last signature characters changed | 401. | P1 | Negative |
| TC-PRF-N05 | Get User Profile | Token signed with another key | JWT signed with a different secret | 401. | P1 | Negative |
| TC-PRF-N06 | Get User Profile | JWT with `alg: none` | Unsigned token claiming role ADMIN | 401. | P1 | Negative |
| TC-PRF-N07 | Get User Profile | Role escalation in a forged token | `role` claim changed to ADMIN, signed with another key | 401. | P1 | Negative |
| TC-PRF-N08 | Get User Profile | Lower-case scheme | `Authorization: bearer <token>` | 401. | P3 | Negative |
| TC-PRF-N09 | Get User Profile | Wrong scheme | `Authorization: Basic YXNoYTpwYXNz` | 401. | P2 | Negative |
| TC-PRF-N10 | Get User Profile | Empty bearer value | `Authorization: Bearer ` | 401. | P2 | Negative |

## BKL - Get All Books

Endpoint: `GET /books`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-BKL-P01 | Get All Books | Default listing (public, no token) | `GET /books` | 200. page=0, size=20, totalElements=6, totalPages=1. content ids in order 3,1,2,4,5,6 (relevance = best selling first). | P1 | Positive |
| TC-BKL-P02 | Get All Books | Item fields | `GET /books` | Each item has id, isbn, title, authors[], categoryId, mrp, salePrice, avgRating, ratingCount, inStock. | P1 | Positive |
| TC-BKL-P03 | Get All Books | Pagination | `?size=2&page=1` | 200. ids 2,4. totalElements=6, totalPages=3. | P1 | Positive |
| TC-BKL-P04 | Get All Books | Sort by price ascending | `?sort=price_asc` | ids 1,6,5,3,4,2. | P2 | Positive |
| TC-BKL-P05 | Get All Books | Sort by price descending | `?sort=price_desc` | ids 2,4,3,5,6,1. | P2 | Positive |
| TC-BKL-P06 | Get All Books | Sort by rating | `?sort=rating_desc` | ids 3,1,4,2,5,6. | P2 | Positive |
| TC-BKL-P07 | Get All Books | Sort by newest | `?sort=newest` | ids 6,5,3,1,2,4. | P2 | Positive |
| TC-BKL-P08 | Get All Books | Filter by category | `?categoryId=2` | ids 3,2,4. totalElements=3. | P1 | Positive |
| TC-BKL-P09 | Get All Books | Parent category includes sub-categories | `?categoryId=1` | ids 3,1,2,4. | P1 | Positive |
| TC-BKL-P10 | Get All Books | Filter by author | `?author=3` | ids 3,2. | P1 | Positive |
| TC-BKL-P11 | Get All Books | Filter by publisher (brand), case insensitive | `?publisher=summit books` | ids 3,2. | P1 | Positive |
| TC-BKL-P12 | Get All Books | Filter by price range | `?minPrice=150&maxPrice=200` | ids 3,5,6. | P2 | Positive |
| TC-BKL-P13 | Get All Books | Combined filters | `?categoryId=2&maxPrice=200` | ids 3. | P2 | Positive |
| TC-BKL-P14 | Get All Books | Empty publisher is ignored | `?publisher=` | 200. totalElements=6 (no filter applied). | P3 | Positive |
| TC-BKL-N01 | Get All Books | Unknown sort value | `?sort=bogus` | 400 `Failed to convert 'sort' with value: 'bogus'`. | P2 | Negative |
| TC-BKL-N02 | Get All Books | Sort value in wrong case | `?sort=PRICE_ASC` | 400 (values are lower case). | P3 | Negative |
| TC-BKL-N03 | Get All Books | minPrice greater than maxPrice | `?minPrice=200&maxPrice=100` | 400 detail `minPrice must not be greater than maxPrice`. | P2 | Negative |
| TC-BKL-N04 | Get All Books | Category that does not exist | `?categoryId=999` | 200 with empty content, totalElements=0. | P2 | Negative |
| TC-BKL-N05 | Get All Books | Language with no books | `?language=Hindi` | 200 empty, totalElements=0. | P3 | Negative |
| TC-BKL-N06 | Get All Books | SQL injection in a filter | `?publisher=' OR '1'='1` | 200 empty, totalElements=0. Data unchanged. | P2 | Negative |
| TC-BKL-V01 | Get All Books | Negative minimum price | `?minPrice=-1` | 400. errors: field `minPrice`, message `must be greater than or equal to 0`. | P2 | Validation |
| TC-BKL-V02 | Get All Books | Category id 0 | `?categoryId=0` | 400. errors: field `categoryId`, message `must be greater than or equal to 1`. | P2 | Validation |
| TC-BKL-V03 | Get All Books | Page is not a number | `?page=abc` | 400 `Failed to convert 'page' with value: 'abc'`. | P2 | Validation |
| TC-BKL-V04 | Get All Books | Author is not a number | `?author=abc` | 400 conversion error. | P3 | Validation |
| TC-BKL-V05 | Get All Books | Price is not a number | `?minPrice=abc` | 400 conversion error. | P3 | Validation |
| TC-BKL-B01 | Get All Books | Price bounds are inclusive (lower) | `?minPrice=149&maxPrice=149` | ids 1 (price 149.00). | P2 | Boundary |
| TC-BKL-B02 | Get All Books | Price bounds are inclusive (upper) | `?minPrice=199&maxPrice=199` | ids 3 (price 199.00). | P2 | Boundary |
| TC-BKL-B03 | Get All Books | Zero price range | `?minPrice=0&maxPrice=0` | 200 empty. | P3 | Boundary |
| TC-BKL-B04 | Get All Books | Page size 100 (max) | `?size=100` | 200. | P2 | Boundary |
| TC-BKL-B05 | Get All Books | Page size 101 (max+1) | `?size=101` | 400. errors: field `size`, message `must be less than or equal to 100`. | P1 | Boundary |
| TC-BKL-B06 | Get All Books | Page size 0 (min-1) | `?size=0` | 400. errors: field `size`, message `must be greater than or equal to 1`. | P2 | Boundary |
| TC-BKL-B07 | Get All Books | Page -1 | `?page=-1` | 400. errors: field `page`, message `must be greater than or equal to 0`. | P2 | Boundary |
| TC-BKL-B08 | Get All Books | Page beyond the last page | `?page=999` | 200. content empty, totalElements=6. | P2 | Boundary |

## BKS - Search Books

Endpoint: `GET /books/search`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-BKS-P01 | Search Books | Search by title word | `?q=minimalism` | 200. ids 1. totalElements=1. | P1 | Positive |
| TC-BKS-P02 | Search Books | Search is case insensitive | `?q=MINIMALISM` | ids 1. | P1 | Positive |
| TC-BKS-P03 | Search Books | Search matches the description | `?q=detective` | ids 5 (The Midnight Hour). | P1 | Positive |
| TC-BKS-P04 | Search Books | Search with several matches | `?q=art` | ids 3,4. | P1 | Positive |
| TC-BKS-P05 | Search Books | Exclude a word | `?q=art -learning` | ids 3. | P2 | Positive |
| TC-BKS-P06 | Search Books | Exact phrase | `?q="art of focus"` | totalElements=1 (The Art of Focus). | P2 | Positive |
| TC-BKS-P07 | Search Books | OR search | `?q=minimalism or detective` | totalElements=2. | P2 | Positive |
| TC-BKS-P08 | Search Books | Surrounding spaces are trimmed | `?q=  focus  ` | ids 3. | P3 | Positive |
| TC-BKS-P09 | Search Books | Paging of results | `?q=art&size=1`, then `?q=art&size=1&page=1` | Page 0: id 3, totalElements=2, totalPages=2. Page 1: id 4. | P2 | Positive |
| TC-BKS-N01 | Search Books | No match | `?q=zzzzqq` | 200 empty, totalElements=0. | P2 | Negative |
| TC-BKS-N02 | Search Books | Only a stop word | `?q=the` | 200 empty. | P3 | Negative |
| TC-BKS-N03 | Search Books | Query operators and symbols | `?q=&\|!():*` | 200 empty. No 500. | P2 | Negative |
| TC-BKS-N04 | Search Books | SQL injection | `?q='; DROP TABLE books;--` | 200 empty. The books table is unchanged. | P1 | Negative |
| TC-BKS-N05 | Search Books | Query parameter missing | `GET /books/search` | 400 `Required parameter 'q' is not present.` | P1 | Negative |
| TC-BKS-N06 | Search Books | Query of two spaces | `?q=  ` | 200 empty (length passes, trimmed query matches nothing). | P3 | Negative |
| TC-BKS-V01 | Search Books | Empty query | `?q=` | 400. errors: field `q`, message `size must be between 2 and 100`. | P1 | Validation |
| TC-BKS-V02 | Search Books | Negative page | `?q=art&page=-1` | 400. errors: field `page`. | P2 | Validation |
| TC-BKS-V03 | Search Books | Size 0 | `?q=art&size=0` | 400. errors: field `size`. | P2 | Validation |
| TC-BKS-B01 | Search Books | Query of 1 character (min-1) | `?q=a` | 400. errors: field `q`, message `size must be between 2 and 100`. | P1 | Boundary |
| TC-BKS-B02 | Search Books | Query of 2 characters (min) | `?q=ar` | 200. | P2 | Boundary |
| TC-BKS-B03 | Search Books | Query of 100 characters (max) | `q` = 100 `a` | 200. | P2 | Boundary |
| TC-BKS-B04 | Search Books | Query of 101 characters (max+1) | `q` = 101 `a` | 400. errors: field `q`. | P1 | Boundary |
| TC-BKS-B05 | Search Books | Size 101 (max+1) | `?q=art&size=101` | 400. errors: field `size`, message `must be less than or equal to 100`. | P2 | Boundary |

## BKD - Get Book Details

Endpoint: `GET /books/{bookId}`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-BKD-P01 | Get Book Details | Details of an existing book | `GET /books/1` | 200. id=1, isbn 978-1-00000-001-1, title The Joy of Minimalism, authors [Daniel Reed], categoryId=3, mrp 199.00, salePrice 149.00, avgRating 4.50, ratingCount 210, inStock true, plus description, category, publisher, language, format, pages, publishedOn, stockQty. | P1 | Positive |
| TC-BKD-P02 | Get Book Details | Book with two authors | `GET /books/3` | 200. authors = Lena Hartmann and Arjun Mehta. | P2 | Positive |
| TC-BKD-P03 | Get Book Details | Public access | `GET /books/1` without a token | 200. | P1 | Positive |
| TC-BKD-N01 | Get Book Details | Book does not exist | `GET /books/9999` | 404 problem+json, detail `Book 9999 not found`. | P1 | Negative |
| TC-BKD-N02 | Get Book Details | Book id is not a number | `GET /books/abc` | 400 `Failed to convert 'bookId' with value: 'abc'`. | P2 | Negative |
| TC-BKD-N03 | Get Book Details | Inactive (hidden) book | Book with active=false | 404 `Book <id> not found`. | P2 | Negative |
| TC-BKD-V01 | Get Book Details | Book id 0 | `GET /books/0` | 400. errors: field `bookId`, message `must be greater than or equal to 1`. | P2 | Validation |
| TC-BKD-V02 | Get Book Details | Negative book id | `GET /books/-1` | 400 (same message). | P2 | Validation |
| TC-BKD-B01 | Get Book Details | Smallest valid id | `GET /books/1` | 200. | P3 | Boundary |
| TC-BKD-B02 | Get Book Details | Largest long value | `GET /books/9223372036854775807` | 404 `Book 9223372036854775807 not found`. | P3 | Boundary |
| TC-BKD-B03 | Get Book Details | Largest long value + 1 | `GET /books/9223372036854775808` | 400 conversion error. | P3 | Boundary |

## BKR - Get Related Books

Endpoint: `GET /books/{bookId}/related`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-BKR-P01 | Get Related Books | Related books from stored recommendations | `GET /books/1/related` | 200 array. First item id 3 (reason CO_PURCHASE), then id 2. Sorted by score, highest first. Each item has score and reason. | P1 | Positive |
| TC-BKR-P02 | Get Related Books | Limit the number of results | `GET /books/3/related?limit=1` | 200. One item: id 4, score 0.9100, reason SAME_AUTHOR. | P2 | Positive |
| TC-BKR-P03 | Get Related Books | Book without stored recommendations is topped up | `GET /books/2/related` | 200. Books of the same category (ids 3 and 4). | P2 | Positive |
| TC-BKR-P04 | Get Related Books | Source book is never returned | `GET /books/1/related` | No item has id 1. | P1 | Positive |
| TC-BKR-N01 | Get Related Books | Book does not exist | `GET /books/9999/related` | 404 `Book 9999 not found`. | P2 | Negative |
| TC-BKR-N02 | Get Related Books | Book id is not a number | `GET /books/abc/related` | 400 conversion error. [not executed] | P3 | Negative |
| TC-BKR-V01 | Get Related Books | Book id 0 | `GET /books/0/related` | 400. errors: field `bookId`. [not executed] | P3 | Validation |
| TC-BKR-B01 | Get Related Books | limit=1 (min) | `?limit=1` | 200, at most 1 item. | P3 | Boundary |
| TC-BKR-B02 | Get Related Books | limit=20 (max) | `?limit=20` | 200. | P3 | Boundary |
| TC-BKR-B03 | Get Related Books | limit=0 (min-1) | `?limit=0` | 400. errors: field `limit`, message `must be greater than or equal to 1`. | P2 | Boundary |
| TC-BKR-B04 | Get Related Books | limit=21 (max+1) | `?limit=21` | 400. errors: field `limit`, message `must be less than or equal to 20`. | P2 | Boundary |

## BKC - Get Books By Category

Endpoint: `GET /categories/{categoryId}/books`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-BKC-P01 | Get Books By Category | Books of a category | `GET /categories/2/books` | 200. ids 3,2,4. totalElements=3. | P1 | Positive |
| TC-BKC-P02 | Get Books By Category | Parent category includes sub-categories | `GET /categories/1/books` | ids 3,1,2,4. | P1 | Positive |
| TC-BKC-P03 | Get Books By Category | Another category | `GET /categories/4/books` | ids 5,6. | P2 | Positive |
| TC-BKC-P04 | Get Books By Category | Sorted by price | `GET /categories/2/books?sort=price_asc` | ids 3,4,2. | P2 | Positive |
| TC-BKC-N01 | Get Books By Category | Category does not exist | `GET /categories/999/books` | 404 `Category 999 not found`. | P1 | Negative |
| TC-BKC-N02 | Get Books By Category | Unknown sort value | `?sort=bogus` | 400 conversion error. | P3 | Negative |
| TC-BKC-V01 | Get Books By Category | Category id 0 | `GET /categories/0/books` | 400. errors: field `categoryId`, message `must be greater than or equal to 1`. | P2 | Validation |
| TC-BKC-B01 | Get Books By Category | Page size 100 (max) | `?size=100` | 200. [not executed] | P3 | Boundary |
| TC-BKC-B02 | Get Books By Category | Page size 101 (max+1) | `?size=101` | 400. errors: field `size`. | P2 | Boundary |
| TC-BKC-B03 | Get Books By Category | Page beyond the last page | `?page=99` | 200 empty content. [not executed] | P3 | Boundary |

## CRG - Get Cart

Endpoint: `GET /cart`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-CRG-P01 | Get Cart | Cart of a signed-in user | Bearer token of asha.rao@example.com | 200. id=1, 2 lines: book 4 x1 and book 6 x2. itemCount=3, subtotal=547.00 (seed data). | P1 | Positive |
| TC-CRG-P02 | Get Cart | Guest cart with the seed session | `X-Session-Id: guest-sess-8f3a21c4` | 200. id=3, one line: book 2 x1. subtotal 239.00. | P1 | Positive |
| TC-CRG-P03 | Get Cart | New guest session gets an empty cart | `X-Session-Id: new-guest-1` | 200 `{"items":[],"itemCount":0,"subtotal":0.00}` with no id. | P1 | Positive |
| TC-CRG-P04 | Get Cart | Token wins over the session header | Bearer token of asha plus `X-Session-Id: guest-sess-8f3a21c4` | 200. Asha's cart (id 1), not the guest cart. | P2 | Positive |
| TC-CRG-P05 | Get Cart | Guest sessions are isolated | Add a book with session A, GET /cart with session B | Session B: empty cart. | P1 | Positive |
| TC-CRG-P06 | Get Cart | Cart is empty after checkout | Create an order, then GET /cart | 200 empty cart. | P1 | Positive |
| TC-CRG-N01 | Get Cart | No token and no session header | `GET /cart` | 400 `The X-Session-Id header is required when you are not signed in`. | P1 | Negative |
| TC-CRG-N02 | Get Cart | Blank session header | `X-Session-Id:   ` | 400 (same detail). | P2 | Negative |
| TC-CRG-N03 | Get Cart | Invalid token without a session header | `Bearer garbage` | 400 (invalid token is ignored, request treated as a guest). | P3 | Negative |
| TC-CRG-N04 | Get Cart | Invalid token with a session header | `Bearer garbage` + `X-Session-Id: s1` | 200 empty guest cart. | P3 | Negative |
| TC-CRG-B01 | Get Cart | Session id of 1 character (min) | `X-Session-Id: x` | 200. | P3 | Boundary |
| TC-CRG-B02 | Get Cart | Session id of 64 characters (max) | header of 64 `g` | 200. | P2 | Boundary |
| TC-CRG-B03 | Get Cart | Session id of 65 characters (max+1) | header of 65 `g` | 400 `X-Session-Id must be at most 64 characters`. | P2 | Boundary |

## CRA - Add To Cart

Endpoint: `POST /cart/items`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-CRA-P01 | Add To Cart | Guest adds a book | Header `X-Session-Id: s1`, body `{"bookId":1,"quantity":2}` | 200. One line: book 1, quantity 2, unitPrice 149.00, lineTotal 298.00. itemCount=2, subtotal=298.00. | P1 | Positive |
| TC-CRA-P02 | Add To Cart | Adding the same book again merges the quantity | Add `{"bookId":1,"quantity":2}`, then `{"bookId":1,"quantity":3}` | 200. Still one line with quantity 5. | P1 | Positive |
| TC-CRA-P03 | Add To Cart | Signed-in user adds a book | Bearer token, `{"bookId":1,"quantity":1}` | 200. Cart persists: login again, GET /cart shows the line. | P1 | Positive |
| TC-CRA-P04 | Add To Cart | Client price is ignored | `{"bookId":2,"quantity":1,"unitPrice":1.00}` | 200. unitPrice comes from the catalogue (239.00). | P1 | Positive |
| TC-CRA-P05 | Add To Cart | Add several different books | Add book 1 and book 2 | 200. Two lines. subtotal is the sum of the line totals. | P2 | Positive |
| TC-CRA-N01 | Add To Cart | Book does not exist | `{"bookId":9999,"quantity":1}` | 404 `Book 9999 not found`. | P1 | Negative |
| TC-CRA-N02 | Add To Cart | Inactive (hidden) book | bookId of a book with active=false | 404 `Book <id> not found`. | P2 | Negative |
| TC-CRA-N03 | Add To Cart | No token and no session header | `{"bookId":1,"quantity":1}` | 400 `The X-Session-Id header is required when you are not signed in`. | P1 | Negative |
| TC-CRA-N04 | Add To Cart | Quantity more than the stock | Book with stock 3. Add 3, then add 1 more | Second call: 409 `Only 3 copies of '<title>' are available`. | P1 | Negative |
| TC-CRA-N05 | Add To Cart | Book out of stock | Book with stock 0, quantity 1 | 409 `Only 0 copies of '<title>' are available`. | P1 | Negative |
| TC-CRA-N06 | Add To Cart | Merged quantity above 20 | Add 20, then add 1 more of the same book | 409 `At most 20 copies of a book can be in the cart`. | P1 | Negative |
| TC-CRA-N07 | Add To Cart | Quantity is text | `{"bookId":1,"quantity":"two"}` | 400 `Failed to read request`. | P2 | Negative |
| TC-CRA-N08 | Add To Cart | Malformed JSON | `{bad` | 400. | P3 | Negative |
| TC-CRA-V01 | Add To Cart | Quantity missing | `{"bookId":1}` | 400. errors: field `quantity`, message `must not be null`. | P1 | Validation |
| TC-CRA-V02 | Add To Cart | Book id missing | `{"quantity":1}` | 400. errors: field `bookId`, message `must not be null`. [not executed] | P1 | Validation |
| TC-CRA-V03 | Add To Cart | Book id 0 | `{"bookId":0,"quantity":1}` | 400. errors: field `bookId`, message `must be greater than or equal to 1`. | P2 | Validation |
| TC-CRA-V04 | Add To Cart | Negative quantity | `{"bookId":1,"quantity":-1}` | 400. errors: field `quantity`. [not executed] | P2 | Validation |
| TC-CRA-B01 | Add To Cart | Quantity 0 (min-1) | `{"bookId":1,"quantity":0}` | 400. errors: field `quantity`, message `must be greater than or equal to 1`. | P1 | Boundary |
| TC-CRA-B02 | Add To Cart | Quantity 1 (min) | `{"bookId":1,"quantity":1}` | 200. | P1 | Boundary |
| TC-CRA-B03 | Add To Cart | Quantity 20 (max) with enough stock | Book with stock 25, quantity 20 | 200. quantity 20. | P1 | Boundary |
| TC-CRA-B04 | Add To Cart | Quantity 21 (max+1) | `{"bookId":1,"quantity":21}` | 400. errors: field `quantity`, message `must be less than or equal to 20`. | P1 | Boundary |
| TC-CRA-B05 | Add To Cart | Quantity equal to the stock | Book with stock 3, quantity 3 | 200. | P1 | Boundary |
| TC-CRA-B06 | Add To Cart | Quantity one above the stock | Book with stock 3, quantity 4 | 409 `Only 3 copies ... are available`. | P1 | Boundary |

## CRU - Update Cart Item

Endpoint: `PUT /cart/items/{itemId}`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-CRU-P01 | Update Cart Item | Change the quantity | `PUT /cart/items/{itemId}` body `{"quantity":5}` | 200. Line quantity 5, lineTotal and subtotal recalculated. | P1 | Positive |
| TC-CRU-P02 | Update Cart Item | Reduce the quantity to 1 | `{"quantity":1}` | 200. quantity 1. | P2 | Positive |
| TC-CRU-N01 | Update Cart Item | Item does not exist | `PUT /cart/items/99999` | 404 `Cart item 99999 not found`. | P1 | Negative |
| TC-CRU-N02 | Update Cart Item | Item belongs to another cart | Asha updates item 4 (guest cart item) | 404 `Cart item 4 not found` (no information leak). | P1 | Negative |
| TC-CRU-N03 | Update Cart Item | Guest session has no cart | New session id, `PUT /cart/items/1` | 404 `Cart item 1 not found`. | P2 | Negative |
| TC-CRU-N04 | Update Cart Item | No token and no session header | `PUT /cart/items/1` | 400 `The X-Session-Id header is required ...`. [not executed] | P2 | Negative |
| TC-CRU-N05 | Update Cart Item | Quantity more than the stock | Book with stock 3, quantity 4 | 409 `Only 3 copies of '<title>' are available`. [not executed] | P1 | Negative |
| TC-CRU-V01 | Update Cart Item | Item id 0 | `PUT /cart/items/0` | 400. errors: field `itemId`, message `must be greater than or equal to 1`. | P2 | Validation |
| TC-CRU-V02 | Update Cart Item | Quantity missing | `{}` | 400. errors: field `quantity`, message `must not be null`. [not executed] | P2 | Validation |
| TC-CRU-B01 | Update Cart Item | Quantity 0 (min-1) | `{"quantity":0}` | 400. errors: field `quantity`, message `must be greater than or equal to 1`. | P1 | Boundary |
| TC-CRU-B02 | Update Cart Item | Quantity 21 (max+1) | `{"quantity":21}` | 400. errors: field `quantity`, message `must be less than or equal to 20`. | P1 | Boundary |
| TC-CRU-B03 | Update Cart Item | Quantity 20 (max) with enough stock | `{"quantity":20}` | 200. [not executed] | P2 | Boundary |

## CRD - Remove Cart Item

Endpoint: `DELETE /cart/items/{itemId}`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-CRD-P01 | Remove Cart Item | Remove one of two items | `DELETE /cart/items/{itemId}` | 200. Returned cart has the other line only. subtotal updated. | P1 | Positive |
| TC-CRD-P02 | Remove Cart Item | Remove the last item | Remove the only line | 200. items=[], itemCount=0, subtotal=0.00. [not executed] | P2 | Positive |
| TC-CRD-N01 | Remove Cart Item | Remove the same item twice | Repeat P01 | Second call: 404 `Cart item <id> not found`. | P1 | Negative |
| TC-CRD-N02 | Remove Cart Item | Item does not exist | `DELETE /cart/items/99999` | 404 `Cart item 99999 not found`. | P1 | Negative |
| TC-CRD-N03 | Remove Cart Item | Item belongs to another user | Vikram deletes an item of Asha's cart | 404. Asha's cart is unchanged. [not executed] | P1 | Negative |
| TC-CRD-N04 | Remove Cart Item | No token and no session header | `DELETE /cart/items/1` | 400 `The X-Session-Id header is required ...`. [not executed] | P2 | Negative |
| TC-CRD-V01 | Remove Cart Item | Item id 0 | `DELETE /cart/items/0` | 400. errors: field `itemId`, message `must be greater than or equal to 1`. | P2 | Validation |

## ORC - Create Order

Endpoint: `POST /orders`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-ORC-P01 | Create Order | Checkout a cart with 1 book at 149.00 | Bearer token, `Idempotency-Key: k-1`, `{"addressId":<own address>}` | 201. `Location` ends with `/orders/{id}`. status=PENDING_PAYMENT. orderNumber like `EB-<year>-000005`. subtotal 149.00, shippingAmount 40.00, totalAmount 189.00. cancellableUntil = placedAt + 48 h. shippingAddress snapshot (full_name, line1, city, state, postal_code, country_code). | P1 | Positive |
| TC-ORC-P02 | Create Order | Stock is reserved and the cart is closed | After P01 | books.stock_qty reduced by the ordered quantity. GET /cart returns an empty cart. | P1 | Positive |
| TC-ORC-P03 | Create Order | Repeating the request with the same Idempotency-Key | Same key and body as P01 | 200 (not 201). Same order id and orderNumber. Stock is not reduced again. Only 1 order row for the key. | P1 | Positive |
| TC-ORC-P04 | Create Order | Replay ignores a different body | Same key, `{"addressId":99999}` | 200 with the original order. | P2 | Positive |
| TC-ORC-P05 | Create Order | Price and title are snapshotted | Order a book, then change the book price and title in the database | GET /orders still shows the original unitPrice and title. | P1 | Positive |
| TC-ORC-P06 | Create Order | Address snapshot is not changed by later edits | Order, then PUT /addresses/{id} with city `Delhi` | GET /orders still shows the old city in shippingAddress. | P1 | Positive |
| TC-ORC-P07 | Create Order | Shipping fee below the free shipping limit | Cart subtotal 499.99 | shippingAmount 40.00, totalAmount 539.99. | P1 | Positive |
| TC-ORC-P08 | Create Order | Order numbers increase | Create two orders | Second orderNumber has a higher sequence number. | P3 | Positive |
| TC-ORC-N01 | Create Order | Idempotency-Key header missing | No header | 400 `Required header 'Idempotency-Key' is not present.` | P1 | Negative |
| TC-ORC-N02 | Create Order | Blank Idempotency-Key | `Idempotency-Key:  ` | 400 `Idempotency-Key must be 1 to 64 characters`. | P2 | Negative |
| TC-ORC-N03 | Create Order | Empty cart | Create an order without cart items | 409 `Your cart is empty`. | P1 | Negative |
| TC-ORC-N04 | Create Order | Address of another user | `{"addressId":3}` (Vikram's) as Asha-like user | 404 `Address 3 not found`. | P1 | Negative |
| TC-ORC-N05 | Create Order | Address does not exist | `{"addressId":99999}` | 404 `Address 99999 not found`. | P1 | Negative |
| TC-ORC-N06 | Create Order | No token | POST /orders without Authorization | 401 problem+json. | P1 | Negative |
| TC-ORC-N07 | Create Order | Idempotency-Key already used by another user | User B sends a key used by user A | 409 `This Idempotency-Key has already been used`. | P2 | Negative |
| TC-ORC-N08 | Create Order | Stock dropped below the cart quantity | Cart has 4, stock set to 3 | 409 `'<title>' does not have enough stock for 4 copies`. Stock unchanged. Cart still has its items. | P1 | Negative |
| TC-ORC-N09 | Create Order | Guest session without login | `X-Session-Id` only, no token | 401 problem+json. | P1 | Negative |
| TC-ORC-N10 | Create Order | Two users buy the last copy at the same time | Stock 1, two users send the order at once | Exactly one 201, the other 409. Stock never below 0. | P1 | Negative |
| TC-ORC-N11 | Create Order | Order with an inactive book in the cart | Book set to active=false after carting | 409 `... does not have enough stock ...`. No order created. [not executed] | P2 | Negative |
| TC-ORC-V01 | Create Order | addressId missing | `{}` | 400. errors: field `addressId`, message `must not be null`. | P1 | Validation |
| TC-ORC-V02 | Create Order | addressId 0 | `{"addressId":0}` | 400. errors: field `addressId`, message `must be greater than 0`. | P2 | Validation |
| TC-ORC-V03 | Create Order | addressId is text | `{"addressId":"abc"}` | 400 `Failed to read request`. [not executed] | P3 | Validation |
| TC-ORC-V04 | Create Order | Malformed JSON | `{bad` | 400. [not executed] | P3 | Validation |
| TC-ORC-B01 | Create Order | Idempotency-Key of 1 character (min) | `Idempotency-Key: a` | 201. [not executed] | P3 | Boundary |
| TC-ORC-B02 | Create Order | Idempotency-Key of 64 characters (max) | key of 64 characters | 201. | P2 | Boundary |
| TC-ORC-B03 | Create Order | Idempotency-Key of 65 characters (max+1) | key of 65 `k` | 400 `Idempotency-Key must be 1 to 64 characters`. | P2 | Boundary |
| TC-ORC-B04 | Create Order | Subtotal 500.00 (free shipping limit) | 1 book at 500.00 | shippingAmount 0.00, totalAmount 500.00. | P1 | Boundary |
| TC-ORC-B05 | Create Order | Subtotal 500.01 | 1 book at 500.01 | shippingAmount 0.00, totalAmount 500.01. | P2 | Boundary |
| TC-ORC-B06 | Create Order | Subtotal 499.98 from 2 x 249.99 | quantity 2 at 249.99 | shippingAmount 40.00, totalAmount 539.98. | P2 | Boundary |
| TC-ORC-B07 | Create Order | Subtotal 500.00 from 2 x 250.00 | quantity 2 at 250.00 | shippingAmount 0.00, totalAmount 500.00. | P2 | Boundary |
| TC-ORC-B08 | Create Order | Stock equals the cart quantity | Stock 2, cart 2 | 201. Stock becomes 0. | P1 | Boundary |

## ORH - Get Order History

Endpoint: `GET /orders`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-ORH-P01 | Get Order History | History of a user with seed orders | Bearer token of asha | 200. ids 2,1 (newest first). totalElements=2. | P1 | Positive |
| TC-ORH-P02 | Get Order History | Order fields | GET /orders | Each order has id, orderNumber, status, items[bookId,title,unitPrice,quantity,lineTotal], shippingAddress, subtotal, discountAmount, taxAmount, shippingAmount, totalAmount, placedAt, cancellableUntil, cancellable, cancelledAt, cancelReason. | P1 | Positive |
| TC-ORH-P03 | Get Order History | Filter by status | `?status=CONFIRMED` | ids 2. | P1 | Positive |
| TC-ORH-P04 | Get Order History | Filter returns nothing | `?status=CANCELLED` for asha | 200 empty, totalElements=0. | P2 | Positive |
| TC-ORH-P05 | Get Order History | Another user sees only own orders | Bearer token of vikram | ids 4,3. Asha's orders are not visible. | P1 | Positive |
| TC-ORH-P06 | Get Order History | Pagination | `?size=1` | 200. ids 2. totalElements=2, totalPages=2. | P2 | Positive |
| TC-ORH-P07 | Get Order History | Cancellable flag | Confirmed order inside 48 h and one outside | `cancellable` true inside the window, false outside, false for non-confirmed orders. (Seed order 2 is time dependent: true only for 48 h after the database was seeded.) | P1 | Positive |
| TC-ORH-P08 | Get Order History | Data for Buy Again | Read items of a past order | bookId and quantity are present so the client can call POST /cart/items. | P2 | Positive |
| TC-ORH-N01 | Get Order History | No token | GET /orders | 401 problem+json. | P1 | Negative |
| TC-ORH-N02 | Get Order History | Invalid token | `Bearer x` | 401. Body has no `errors` field. | P2 | Negative |
| TC-ORH-N03 | Get Order History | Status in lower case | `?status=confirmed` | 400 `Failed to convert 'status' with value: 'confirmed'`. | P2 | Negative |
| TC-ORH-N04 | Get Order History | Unknown status | `?status=FOO` | 400 conversion error. | P2 | Negative |
| TC-ORH-V01 | Get Order History | Negative page | `?page=-1` | 400. errors: field `page`, message `must be greater than or equal to 0`. | P2 | Validation |
| TC-ORH-V02 | Get Order History | Size 0 | `?size=0` | 400. errors: field `size`, message `must be greater than or equal to 1`. | P2 | Validation |
| TC-ORH-B01 | Get Order History | Size 100 (max) | `?size=100` | 200. [not executed] | P3 | Boundary |
| TC-ORH-B02 | Get Order History | Size 101 (max+1) | `?size=101` | 400. errors: field `size`, message `must be less than or equal to 100`. | P2 | Boundary |
| TC-ORH-B03 | Get Order History | Page beyond the last page | `?page=99` | 200. content empty, totalElements=2. | P3 | Boundary |

## ORX - Cancel Order

Endpoint: `POST /orders/{orderId}/cancel`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-ORX-P01 | Cancel Order | Cancel a confirmed order inside 48 hours | Paid order of 2 copies, body `{"reason":"  changed my mind  "}` | 200. status=CANCELLED, cancelledAt set, cancelReason=`changed my mind` (trimmed). Stock +2 (8 to 10). Payment status REFUNDED. | P1 | Positive |
| TC-ORX-P02 | Cancel Order | Cancel without a request body | POST with no body | 200. cancelReason absent. | P2 | Positive |
| TC-ORX-P03 | Cancel Order | Cancel 1 minute before the deadline | Order 47 h 59 min old | 200 CANCELLED. | P1 | Positive |
| TC-ORX-P04 | Cancel Order | Cancel exactly at the deadline | now = cancellableUntil | Allowed (covered by unit test `cancellationIsAllowedExactlyAtTheDeadline`). | P1 | Positive |
| TC-ORX-P05 | Cancel Order | Reason of 500 characters (max) | reason of 500 characters (with surrounding spaces) | 200. | P3 | Positive |
| TC-ORX-P06 | Cancel Order | Two cancel requests at the same time | Send 2 cancels for one confirmed order | One 200, one 409 (row is locked). Stock restored once. [not executed] | P1 | Positive |
| TC-ORX-N01 | Cancel Order | 1 second after the deadline | cancellable_until 1 second in the past | 422 problem+json, detail `The cancellation window for this order has passed`. Order stays CONFIRMED. Stock not restored. Payment stays SUCCESS. | P1 | Negative |
| TC-ORX-N02 | Cancel Order | 49 hours after placing | placed_at 49 h ago | 422 (same detail). History shows cancellable=false. | P1 | Negative |
| TC-ORX-N03 | Cancel Order | Order is PENDING_PAYMENT | Unpaid order | 409 `Only confirmed orders can be cancelled. Current status: PENDING_PAYMENT`. | P1 | Negative |
| TC-ORX-N04 | Cancel Order | Order is PAYMENT_FAILED | Order after a declined payment | 409 `... Current status: PAYMENT_FAILED`. | P2 | Negative |
| TC-ORX-N05 | Cancel Order | Order is SHIPPED | Status set to SHIPPED | 409 `... Current status: SHIPPED`. | P1 | Negative |
| TC-ORX-N06 | Cancel Order | Order is DELIVERED | Seed order 1 (asha) | 409 `... Current status: DELIVERED`. | P1 | Negative |
| TC-ORX-N07 | Cancel Order | Order already cancelled | Seed order 3 (vikram) | 409 `... Current status: CANCELLED`. | P1 | Negative |
| TC-ORX-N08 | Cancel Order | Cancel twice | Repeat P01 | Second call: 409 `... Current status: CANCELLED`. | P1 | Negative |
| TC-ORX-N09 | Cancel Order | Order of another user | Vikram cancels Asha's order | 404 `Order <id> not found`. | P1 | Negative |
| TC-ORX-N10 | Cancel Order | Order does not exist | `POST /orders/999999/cancel` | 404 `Order 999999 not found`. | P2 | Negative |
| TC-ORX-N11 | Cancel Order | No token | POST without Authorization | 401. [not executed] | P1 | Negative |
| TC-ORX-N12 | Cancel Order | Order id is not a number | `POST /orders/abc/cancel` | 400 `Failed to convert 'orderId' with value: 'abc'`. | P3 | Negative |
| TC-ORX-N13 | Cancel Order | Malformed JSON body | `{bad` | 400 `Failed to read request`. | P3 | Negative |
| TC-ORX-V01 | Cancel Order | Order id 0 | `POST /orders/0/cancel` | 400. errors: field `orderId`, message `must be greater than or equal to 1`. | P2 | Validation |
| TC-ORX-V02 | Cancel Order | Reason too long | reason of 501 characters | 400. errors: field `reason`, message `size must be between 0 and 500`. | P2 | Validation |
| TC-ORX-B01 | Cancel Order | Reason of 501 characters (max+1) | see V02 | 400. Order stays CONFIRMED. | P2 | Boundary |
| TC-ORX-B02 | Cancel Order | Reason of 500 characters (max) | see P05 | 200. | P3 | Boundary |

## PAY - Process Payment

Endpoint: `POST /payments`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-PAY-P01 | Process Payment | Pay with a credit card token | `{"orderId":<id>,"method":"CREDIT_CARD","paymentToken":"tok_visa_4242"}` | 201. status=SUCCESS, amount = order totalAmount, currency INR, gatewayTxnId `txn_...`, cardLast4=4242, paidAt set. Order becomes CONFIRMED. | P1 | Positive |
| TC-PAY-P02 | Process Payment | Pay with each method | method CREDIT_CARD, DEBIT_CARD, UPI, NET_BANKING, WALLET with token `tok_x_1234` | 201 for all. Card methods return cardLast4=1234. UPI, NET_BANKING and WALLET have no cardLast4. | P1 | Positive |
| TC-PAY-P03 | Process Payment | Declined payment | token `tok_fail_0005`, method CREDIT_CARD | 402. Body status=FAILED, failureReason `Card declined`, cardLast4=0005. Order becomes PAYMENT_FAILED. Stock stays reserved. | P1 | Positive |
| TC-PAY-P04 | Process Payment | Retry after a decline | Decline, then pay again with `tok_ok` | Second call 201 SUCCESS. Order CONFIRMED. payments table has FAILED then SUCCESS. | P1 | Positive |
| TC-PAY-P05 | Process Payment | Amount and card data from the client are ignored | Extra fields `"amount":1,"cardNumber":"4111111111111111"` | 201. Charged amount equals the order total (for example 189.00). Card number is not stored or returned. | P1 | Positive |
| TC-PAY-P06 | Process Payment | Decline with a non-card method | method UPI, token `tok_fail_x` | 402 FAILED. failureReason is `Card declined` (wording is card specific). | P3 | Positive |
| TC-PAY-N01 | Process Payment | Order already paid | Pay a CONFIRMED order again | 409 `The order is not awaiting payment. Current status: CONFIRMED`. | P1 | Negative |
| TC-PAY-N02 | Process Payment | Order cancelled | Pay a CANCELLED order | 409 `... Current status: CANCELLED`. | P1 | Negative |
| TC-PAY-N03 | Process Payment | Order of another user | Another user pays the order | 404 `Order <id> not found`. | P1 | Negative |
| TC-PAY-N04 | Process Payment | Order does not exist | orderId 999999 | 404 `Order 999999 not found`. | P2 | Negative |
| TC-PAY-N05 | Process Payment | No token | POST /payments without Authorization | 401. | P1 | Negative |
| TC-PAY-N06 | Process Payment | Double submit at the same time | Two simultaneous payments for one order | One 201, the other 409. Only one SUCCESS payment. [not executed] | P1 | Negative |
| TC-PAY-N07 | Process Payment | Unpaid order that expired | Order older than 30 minutes after the expiry job ran | 409 (order is CANCELLED). Stock was released. [not executed] | P2 | Negative |
| TC-PAY-V01 | Process Payment | Method in lower case | method `upi` | 400 `Failed to read request`. | P2 | Validation |
| TC-PAY-V02 | Process Payment | Unknown method | method `BITCOIN` | 400 `Failed to read request`. | P2 | Validation |
| TC-PAY-V03 | Process Payment | Method missing | body without `method` | 400. errors: field `method`, message `must not be null`. [not executed] | P2 | Validation |
| TC-PAY-V04 | Process Payment | Payment token blank | `"paymentToken":"   "` | 400. errors: field `paymentToken`, message `must not be blank`. | P1 | Validation |
| TC-PAY-V05 | Process Payment | Payment token missing | body without `paymentToken` | 400 `must not be blank`. [not executed] | P2 | Validation |
| TC-PAY-V06 | Process Payment | orderId 0 | `"orderId":0` | 400. errors: field `orderId`, message `must be greater than 0`. | P2 | Validation |
| TC-PAY-V07 | Process Payment | orderId missing | body without `orderId` | 400 `must not be null`. [not executed] | P2 | Validation |
| TC-PAY-V08 | Process Payment | Malformed JSON | `{bad` | 400. [not executed] | P3 | Validation |
| TC-PAY-B01 | Process Payment | Payment token of 200 characters (max) | token of 200 characters | 201. | P2 | Boundary |
| TC-PAY-B02 | Process Payment | Payment token of 201 characters (max+1) | token of 201 `t` | 400. errors: field `paymentToken`, message `size must be between 0 and 200`. | P2 | Boundary |

## PCF - Get Payment Confirmation

Endpoint: `GET /payments/{paymentId}/confirmation`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-PCF-P01 | Get Payment Confirmation | Confirmation of a successful payment | Own payment id | 200. message `Your purchase of the following books is successful`. payment.status=SUCCESS. order contains the purchased items. | P1 | Positive |
| TC-PCF-P02 | Get Payment Confirmation | Seed payment of asha | `GET /payments/1/confirmation` as asha | 200. payment: CREDIT_CARD, 428.00, txn_1001, cardLast4 4242. | P2 | Positive |
| TC-PCF-N01 | Get Payment Confirmation | Payment of another user | Vikram requests payment 1 | 404 `Payment 1 not found`. | P1 | Negative |
| TC-PCF-N02 | Get Payment Confirmation | Payment FAILED | Seed payment 4 as vikram | 409 `The payment was not successful. Current status: FAILED`. | P1 | Negative |
| TC-PCF-N03 | Get Payment Confirmation | Payment REFUNDED | Seed payment 3 as vikram | 409 `... Current status: REFUNDED`. | P2 | Negative |
| TC-PCF-N04 | Get Payment Confirmation | Order cancelled after payment | Cancel the order, then request the confirmation | 409 `... Current status: REFUNDED`. | P1 | Negative |
| TC-PCF-N05 | Get Payment Confirmation | Payment does not exist | `GET /payments/99999/confirmation` | 404 `Payment 99999 not found`. | P2 | Negative |
| TC-PCF-N06 | Get Payment Confirmation | Payment id is not a number | `GET /payments/abc/confirmation` | 400 `Failed to convert 'paymentId' with value: 'abc'`. | P3 | Negative |
| TC-PCF-N07 | Get Payment Confirmation | No token | GET without Authorization | 401. | P1 | Negative |
| TC-PCF-V01 | Get Payment Confirmation | Payment id 0 | `GET /payments/0/confirmation` | 400. errors: field `paymentId`, message `must be greater than or equal to 1`. | P2 | Validation |

## ADL - List Addresses

Endpoint: `GET /addresses`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-ADL-P01 | List Addresses | List addresses of a user | Bearer token of asha | 200. 2 addresses: id 1 (Home, isDefault true) first, then id 2 (Office, isDefault false). | P1 | Positive |
| TC-ADL-P02 | List Addresses | New user has no addresses | Freshly registered user | 200 `[]`. | P1 | Positive |
| TC-ADL-P03 | List Addresses | Only one default address | Add 3 addresses, the third with isDefault=true | Third is first in the list. Exactly one item has isDefault=true. | P1 | Positive |
| TC-ADL-P04 | List Addresses | Users only see their own addresses | Bearer token of vikram | Only address 3. | P1 | Positive |
| TC-ADL-N01 | List Addresses | No token | GET /addresses | 401 problem+json. | P1 | Negative |

## ADA - Add Address

Endpoint: `POST /addresses`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-ADA-P01 | Add Address | First address becomes the default | Valid body with `"isDefault":false` for a user without addresses | 201. isDefault=true. `Location` ends with `/addresses/{id}`. | P1 | Positive |
| TC-ADA-P02 | Add Address | Second address without the flag | Valid body, no isDefault | 201. isDefault=false. The first address stays the default. | P1 | Positive |
| TC-ADA-P03 | Add Address | New default replaces the old one | Valid body with `"isDefault":true` | 201. isDefault=true. Previous default now false. | P1 | Positive |
| TC-ADA-P04 | Add Address | Country code defaults to IN | Body without countryCode | 201. countryCode=IN. | P2 | Positive |
| TC-ADA-P05 | Add Address | Other valid country code | `"countryCode":"US"` | 201. countryCode=US. | P3 | Positive |
| TC-ADA-P06 | Add Address | All optional fields | label, line2, landmark filled | 201. Fields echoed. | P2 | Positive |
| TC-ADA-P07 | Add Address | Markup in text fields is stored as text | fullName `<script>alert(1)</script>` | 201. Returned as plain JSON text (the client must escape on display). | P3 | Positive |
| TC-ADA-N01 | Add Address | No token | POST without Authorization | 401. | P1 | Negative |
| TC-ADA-N02 | Add Address | Wrong content type | `text/plain` | 415. | P3 | Negative |
| TC-ADA-N03 | Add Address | Malformed JSON | `{bad` | 400. [not executed] | P3 | Negative |
| TC-ADA-V01 | Add Address | Empty body object | `{}` | 400. errors: fullName, phone, line1, city, state, postalCode (`must not be blank`). | P1 | Validation |
| TC-ADA-V02 | Add Address | Phone with 6 digits | phone `123456` | 400. errors: field `phone`, message `must be 7 to 15 digits, optionally starting with +`. | P2 | Validation |
| TC-ADA-V03 | Add Address | Country code in lower case | `"countryCode":"in"` | 400. errors: field `countryCode`, message `must be a 2 letter upper case country code`. | P2 | Validation |
| TC-ADA-V04 | Add Address | Country code of 3 letters | `"countryCode":"IND"` | 400. errors: field `countryCode`. | P2 | Validation |
| TC-ADA-V05 | Add Address | isDefault is text | `"isDefault":"yes"` | 400 `Failed to read request`. | P3 | Validation |
| TC-ADA-V06 | Add Address | Blank full name | fullName `   ` | 400. errors: field `fullName`, message `must not be blank`. [not executed] | P2 | Validation |
| TC-ADA-B01 | Add Address | label 30 characters (max) | label of 30 | 201. | P3 | Boundary |
| TC-ADA-B02 | Add Address | label 31 characters (max+1) | label of 31 | 400. errors: field `label`, message `size must be between 0 and 30`. | P3 | Boundary |
| TC-ADA-B03 | Add Address | fullName 150 characters (max) | fullName of 150 | 201. | P3 | Boundary |
| TC-ADA-B04 | Add Address | fullName 151 characters (max+1) | fullName of 151 | 400. errors: field `fullName`. | P2 | Boundary |
| TC-ADA-B05 | Add Address | line1 255 characters (max) | line1 of 255 | 201. | P3 | Boundary |
| TC-ADA-B06 | Add Address | line1 256 characters (max+1) | line1 of 256 | 400. errors: field `line1`, message `size must be between 0 and 255`. | P2 | Boundary |
| TC-ADA-B07 | Add Address | line2 256 characters (max+1) | line2 of 256 | 400. errors: field `line2`. | P3 | Boundary |
| TC-ADA-B08 | Add Address | landmark 256 characters (max+1) | landmark of 256 | 400. errors: field `landmark`. | P3 | Boundary |
| TC-ADA-B09 | Add Address | city 100 characters (max) | city of 100 | 201. | P3 | Boundary |
| TC-ADA-B10 | Add Address | city 101 characters (max+1) | city of 101 | 400. errors: field `city`. | P2 | Boundary |
| TC-ADA-B11 | Add Address | state 101 characters (max+1) | state of 101 | 400. errors: field `state`. | P3 | Boundary |
| TC-ADA-B12 | Add Address | postalCode 1 character (min) | postalCode `1` | 201. | P3 | Boundary |
| TC-ADA-B13 | Add Address | postalCode 12 characters (max) | postalCode of 12 digits | 201. | P2 | Boundary |
| TC-ADA-B14 | Add Address | postalCode 13 characters (max+1) | postalCode of 13 digits | 400. errors: field `postalCode`, message `size must be between 0 and 12`. | P2 | Boundary |
| TC-ADA-B15 | Add Address | Phone 7 digits (min) | phone `1234567` | 201. | P3 | Boundary |

## ADU - Update Address

Endpoint: `PUT /addresses/{addressId}`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-ADU-P01 | Update Address | Change address fields | Own address id, full valid body with a new line1 and city | 200. Fields updated. createdAt unchanged, updatedAt newer. | P1 | Positive |
| TC-ADU-P02 | Update Address | Make an address the default | `"isDefault":true` on a non-default address | 200. isDefault=true. The previous default is now false. | P1 | Positive |
| TC-ADU-P03 | Update Address | isDefault left out keeps the current value | Update without isDefault | 200. isDefault unchanged. [not executed] | P2 | Positive |
| TC-ADU-P04 | Update Address | Unset the default flag | `"isDefault":false` on the default address | 200. isDefault=false. The user then has no default address (known behaviour). | P3 | Positive |
| TC-ADU-P05 | Update Address | Existing orders keep their address | Edit an address used by an order | GET /orders still shows the old address snapshot. | P1 | Positive |
| TC-ADU-N01 | Update Address | Address of another user | Vikram updates address 1 | 404 `Address 1 not found`. | P1 | Negative |
| TC-ADU-N02 | Update Address | Address does not exist | `PUT /addresses/99999` | 404 `Address 99999 not found`. | P2 | Negative |
| TC-ADU-N03 | Update Address | No token | PUT without Authorization | 401. [not executed] | P1 | Negative |
| TC-ADU-V01 | Update Address | Address id 0 | `PUT /addresses/0` | 400. errors: field `addressId`, message `must be greater than or equal to 1`. | P2 | Validation |
| TC-ADU-V02 | Update Address | Empty body object | `{}` | 400. errors for all required fields. [not executed] | P2 | Validation |
| TC-ADU-V03 | Update Address | Invalid phone | phone `abc` | 400. errors: field `phone`. [not executed] | P2 | Validation |
| TC-ADU-V04 | Update Address | Country code in lower case | `"countryCode":"in"` | 400. errors: field `countryCode`. [not executed] | P3 | Validation |
| TC-ADU-B01 | Update Address | postalCode 13 characters (max+1) | postalCode of 13 digits | 400. errors: field `postalCode`. [not executed] | P3 | Boundary |
| TC-ADU-B02 | Update Address | line1 256 characters (max+1) | line1 of 256 | 400. errors: field `line1`. [not executed] | P3 | Boundary |

## SEC - Cross-cutting: security, errors, CORS

Endpoint: `all endpoints`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-SEC-P01 | Cross-cutting: security, errors, CORS | Public endpoints need no token | GET /books, /books/1, /categories/2/books, /books/search?q=art | 200. | P1 | Positive |
| TC-SEC-P02 | Cross-cutting: security, errors, CORS | API documentation is reachable | GET /swagger-ui.html and GET /v3/api-docs | swagger-ui.html redirects to `/swagger-ui/...`. api-docs returns 200 with `paths`. | P2 | Positive |
| TC-SEC-P03 | Cross-cutting: security, errors, CORS | Health endpoint | GET /actuator/health | 200 `{"status":"UP",...}`. | P2 | Positive |
| TC-SEC-P04 | Cross-cutting: security, errors, CORS | CORS preflight from an allowed origin | OPTIONS /books, `Origin: http://localhost:3000`, `Access-Control-Request-Method: GET` | 200. | P2 | Positive |
| TC-SEC-N01 | Cross-cutting: security, errors, CORS | Protected endpoints without a token | GET /users/me, /addresses, /orders, /payments/1/confirmation. POST /orders, /payments | 401 problem+json, detail `Missing, invalid or expired token`. | P1 | Negative |
| TC-SEC-N02 | Cross-cutting: security, errors, CORS | Unknown path without a token | GET /nothing/here | 401 (not 404). | P3 | Negative |
| TC-SEC-N03 | Cross-cutting: security, errors, CORS | Unknown path with a token | GET /nothing/here with a valid token | 404 problem+json. | P3 | Negative |
| TC-SEC-N04 | Cross-cutting: security, errors, CORS | Method not allowed | DELETE /books/1 and PUT /orders with a token | 405 problem+json. | P3 | Negative |
| TC-SEC-N05 | Cross-cutting: security, errors, CORS | Actuator details are not exposed | GET /actuator/env without and with a token | 401 without a token, 404 with a token. | P1 | Negative |
| TC-SEC-N06 | Cross-cutting: security, errors, CORS | CORS preflight from an unknown origin | `Origin: http://evil.example` | 403 `Invalid CORS request`. | P1 | Negative |
| TC-SEC-N07 | Cross-cutting: security, errors, CORS | Forged JWT with the default development secret | Create a JWT signed with `dev-only-secret-change-me-...` for user 1 | With the default secret: 200 (forgery works). With a custom `JWT_SECRET` set: 401. Deployment check: `JWT_SECRET` must be overridden outside development. | P1 | Negative |
| TC-SEC-N08 | Cross-cutting: security, errors, CORS | Errors never leak internals | Trigger any 4xx or 5xx | Body is problem+json (type, title, status, detail, instance). No stack trace or SQL text. | P1 | Negative |
| TC-SEC-V01 | Cross-cutting: security, errors, CORS | Validation error format | Send an invalid body to any POST endpoint | 400 problem+json, detail `Validation failed`, `errors` array of {field, message}. | P1 | Validation |
| TC-SEC-B01 | Cross-cutting: security, errors, CORS | Access token expiry | Use a token after 900 seconds | 401. | P1 | Boundary |
| TC-SEC-B02 | Cross-cutting: security, errors, CORS | Passwords are hashed | Read users.password_hash after registering | Value starts with `$2` (BCrypt) and does not contain the password. | P1 | Boundary |
| TC-SEC-B03 | Cross-cutting: security, errors, CORS | Refresh tokens are hashed | Read refresh_tokens.token_hash after login | 64 hex characters (SHA-256). The raw token is not stored. | P1 | Boundary |
| TC-SEC-B04 | Cross-cutting: security, errors, CORS | Deleting a user removes refresh tokens | Delete the user row | Rows in refresh_tokens for the user are gone (ON DELETE CASCADE). | P3 | Boundary |

## E2E - End-to-end flows

Endpoint: `multiple endpoints`

| Test Case ID | API Name | Scenario | Input | Expected Result | Priority | Type |
|---|---|---|---|---|---|---|
| TC-E2E-P01 | End-to-end flows | Complete purchase | Register, login, GET /books, search, GET /books/{id}, GET related, add to cart, add address, create order, pay, GET confirmation, GET /orders | Every step succeeds. Order ends CONFIRMED. Payment SUCCESS. Cart empty. Confirmation message is returned. | P1 | Positive |
| TC-E2E-P02 | End-to-end flows | Buy Again | GET /orders, take bookId and quantity from an old order, POST /cart/items, create order | Cart contains the same book. New order created with the current catalogue price. | P1 | Positive |
| TC-E2E-P03 | End-to-end flows | Cancel within 48 hours | Complete purchase, then POST /orders/{id}/cancel | Order CANCELLED. Payment REFUNDED. Stock restored. Confirmation returns 409. | P1 | Positive |
| TC-E2E-P04 | End-to-end flows | Cancel after 48 hours | Complete purchase, move the order past its deadline, cancel | 422. Order stays CONFIRMED. | P1 | Positive |
| TC-E2E-P05 | End-to-end flows | Declined payment, then retry | Create order, pay with `tok_fail_0005`, pay again with `tok_ok` | 402, then 201. Order CONFIRMED. | P1 | Positive |
| TC-E2E-P06 | End-to-end flows | Unpaid order expires | Create an order, do not pay, wait 30 minutes (or move placed_at back) | Expiry job sets the order to CANCELLED (reason `Payment not received in time`) and releases the stock. | P1 | Positive |
| TC-E2E-P07 | End-to-end flows | Token lifecycle | Login, refresh, call an API with the new token, logout, refresh again | Steps 1 to 4 succeed. Last refresh returns 401. | P1 | Positive |
| TC-E2E-P08 | End-to-end flows | Guest cart and login | Fill a guest cart with a session id, login, GET /cart with the token only | The user's own cart is returned. The guest cart is not merged. [not executed] | P3 | Positive |
| TC-E2E-P09 | End-to-end flows | Concurrent checkout of the last copy | 2 users, stock 1, both send POST /orders | One 201, one 409. Stock = 0. No negative stock. | P1 | Positive |
| TC-E2E-P10 | End-to-end flows | Price change after ordering | Order, change the book price, GET /orders, pay | Order totals and item prices stay as at checkout. Payment amount equals the original total. | P1 | Positive |

