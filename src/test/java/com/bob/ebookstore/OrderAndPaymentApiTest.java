package com.bob.ebookstore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import com.bob.ebookstore.service.OrderService;

/** Order, payment, cancellation (48 hour rule) and stock handling, end to end on real PostgreSQL. */
class OrderAndPaymentApiTest extends AbstractIntegrationTest {

    @Autowired
    private OrderService orderService;

    private static final String ADD = "{\"bookId\":%d,\"quantity\":%d}";

    // ------------------------------------------------------------------ helpers
    private long newBook(int stock, String price) {
        String isbn = "978-8-" + (10000 + (int) (Math.random() * 89999)) + "-" + (100 + (int) (Math.random() * 899))
                + "-0";
        return jdbc.queryForObject("""
                insert into books (isbn, title, category_id, mrp, sale_price, stock_qty)
                values (?, 'Test Book', 2, ?::numeric, ?::numeric, ?) returning id""",
                Long.class, isbn, price, price, stock);
    }

    private long newAddress(String token) throws Exception {
        MvcResult r = mvc.perform(post("/addresses").with(bearer(token)).contentType(APPLICATION_JSON)
                        .content("""
                                {"fullName":"Test User","phone":"+919800000009","line1":"1 Main Street",
                                 "city":"Pune","state":"Maharashtra","postalCode":"411001"}"""))
                .andExpect(status().isCreated()).andReturn();
        return readLong(r, "$.id");
    }

    private void addToCart(String token, long bookId, int qty) throws Exception {
        mvc.perform(post("/cart/items").with(bearer(token)).contentType(APPLICATION_JSON)
                        .content(ADD.formatted(bookId, qty)))
                .andExpect(status().isOk());
    }

    private MvcResult placeOrder(String token, long addressId, String key) throws Exception {
        return mvc.perform(post("/orders").with(bearer(token)).header("Idempotency-Key", key)
                        .contentType(APPLICATION_JSON).content("{\"addressId\":" + addressId + "}"))
                .andReturn();
    }

    private long createOrder(String token, long addressId) throws Exception {
        MvcResult r = placeOrder(token, addressId, uuid());
        assertThat(r.getResponse().getStatus()).as(r.getResponse().getContentAsString()).isEqualTo(201);
        return readLong(r, "$.id");
    }

    private MvcResult pay(String token, long orderId, String method, String paymentToken) throws Exception {
        return mvc.perform(post("/payments").with(bearer(token)).contentType(APPLICATION_JSON)
                        .content("{\"orderId\":%d,\"method\":\"%s\",\"paymentToken\":\"%s\"}"
                                .formatted(orderId, method, paymentToken)))
                .andReturn();
    }

    /** A paid, CONFIRMED order for a fresh user: returns {token, orderId, bookId}. */
    private Object[] confirmedOrder(int stock, int qty) throws Exception {
        String token = registerAndLogin(uniqueEmail());
        long book = newBook(stock, "100.00");
        long address = newAddress(token);
        addToCart(token, book, qty);
        long order = createOrder(token, address);
        MvcResult p = pay(token, order, "CREDIT_CARD", "tok_visa_4242");
        assertThat(p.getResponse().getStatus()).isEqualTo(201);
        return new Object[] {token, order, book};
    }

    // ------------------------------------------------------------------ create order
    @Test
    void createOrderFromCartPricesItAndReservesStock() throws Exception {
        String token = registerAndLogin(uniqueEmail());
        long book = newBook(10, "100.00");
        long address = newAddress(token);
        addToCart(token, book, 3);

        String key = uuid();
        MvcResult created = mvc.perform(post("/orders").with(bearer(token)).header("Idempotency-Key", key)
                        .contentType(APPLICATION_JSON).content("{\"addressId\":" + address + "}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.containsString("/orders/")))
                .andExpect(jsonPath("$.orderNumber", startsWith("EB-")))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.items[0].unitPrice").value(100.0))
                .andExpect(jsonPath("$.items[0].lineTotal").value(300.0))
                .andExpect(jsonPath("$.subtotal").value(300.0))
                .andExpect(jsonPath("$.shippingAmount").value(40.0))       // below the 500 free-shipping threshold
                .andExpect(jsonPath("$.totalAmount").value(340.0))
                .andExpect(jsonPath("$.shippingAddress.city").value("Pune"))
                .andExpect(jsonPath("$.shippingAddress.full_name").value("Test User"))
                .andExpect(jsonPath("$.cancellable").value(false))          // not paid yet
                .andReturn();

        assertThat(stock(book)).isEqualTo(7);
        // the cart is consumed
        mvc.perform(get("/cart").with(bearer(token))).andExpect(jsonPath("$.items", hasSize(0)));

        // the cancellation deadline is exactly 48 hours after placement
        long hours = jdbc.queryForObject(
                "select extract(epoch from (cancellable_until - placed_at)) / 3600 from orders where id = ?",
                Long.class, readLong(created, "$.id"));
        assertThat(hours).isEqualTo(48);
    }

    @Test
    void freeShippingAboveTheThreshold() throws Exception {
        String token = registerAndLogin(uniqueEmail());
        long book = newBook(10, "300.00");
        long address = newAddress(token);
        addToCart(token, book, 2);

        mvc.perform(post("/orders").with(bearer(token)).header("Idempotency-Key", uuid())
                        .contentType(APPLICATION_JSON).content("{\"addressId\":" + address + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subtotal").value(600.0))
                .andExpect(jsonPath("$.shippingAmount").value(0.0))
                .andExpect(jsonPath("$.totalAmount").value(600.0));
    }

    @Test
    void sameIdempotencyKeyReturnsTheSameOrderWithoutReservingStockTwice() throws Exception {
        String token = registerAndLogin(uniqueEmail());
        long book = newBook(10, "100.00");
        long address = newAddress(token);
        addToCart(token, book, 1);

        String key = uuid();
        MvcResult first = placeOrder(token, address, key);
        assertThat(first.getResponse().getStatus()).isEqualTo(201);

        MvcResult replay = placeOrder(token, address, key);
        assertThat(replay.getResponse().getStatus()).isEqualTo(200);
        assertThat(readLong(replay, "$.id")).isEqualTo(readLong(first, "$.id"));
        assertThat(stock(book)).isEqualTo(9);
        assertThat(jdbc.queryForObject("select count(*) from orders where idempotency_key = ?", Integer.class, key))
                .isEqualTo(1);

        // another user cannot hijack the key
        String other = registerAndLogin(uniqueEmail());
        long otherAddress = newAddress(other);
        addToCart(other, book, 1);
        assertThat(placeOrder(other, otherAddress, key).getResponse().getStatus()).isEqualTo(409);
    }

    @Test
    void createOrderRejectsBadInput() throws Exception {
        String token = registerAndLogin(uniqueEmail());
        long address = newAddress(token);

        // empty cart
        assertThat(placeOrder(token, address, uuid()).getResponse().getStatus()).isEqualTo(409);

        long book = newBook(5, "100.00");
        addToCart(token, book, 1);
        // missing / oversized idempotency key
        mvc.perform(post("/orders").with(bearer(token)).contentType(APPLICATION_JSON)
                        .content("{\"addressId\":" + address + "}"))
                .andExpect(status().isBadRequest());
        assertThat(placeOrder(token, address, "x".repeat(65)).getResponse().getStatus()).isEqualTo(400);
        // missing body field
        mvc.perform(post("/orders").with(bearer(token)).header("Idempotency-Key", uuid())
                        .contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field=='addressId')]").isNotEmpty());
        // somebody else's / unknown address
        String other = registerAndLogin(uniqueEmail());
        long foreign = newAddress(other);
        assertThat(placeOrder(token, foreign, uuid()).getResponse().getStatus()).isEqualTo(404);
        assertThat(placeOrder(token, 999999, uuid()).getResponse().getStatus()).isEqualTo(404);
        // nothing was reserved by any failed attempt
        assertThat(stock(book)).isEqualTo(5);
    }

    @Test
    void insufficientStockRollsTheWholeOrderBack() throws Exception {
        String token = registerAndLogin(uniqueEmail());
        long plenty = newBook(10, "100.00");
        long scarce = newBook(5, "100.00");
        long address = newAddress(token);
        addToCart(token, plenty, 2);
        addToCart(token, scarce, 5);
        // someone else buys most of the scarce book after it was added to the cart
        jdbc.update("update books set stock_qty = 2 where id = ?", scarce);

        MvcResult r = placeOrder(token, address, uuid());
        assertThat(r.getResponse().getStatus()).isEqualTo(409);
        assertThat(r.getResponse().getContentAsString()).contains("does not have enough stock");

        assertThat(stock(plenty)).as("stock of the first book is restored").isEqualTo(10);
        assertThat(stock(scarce)).isEqualTo(2);
        mvc.perform(get("/cart").with(bearer(token))).andExpect(jsonPath("$.items", hasSize(2)));
        mvc.perform(get("/orders").with(bearer(token))).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void concurrentOrdersCanNeverOversell() throws Exception {
        long book = newBook(3, "100.00");
        int buyers = 6;
        String[] tokens = new String[buyers];
        long[] addresses = new long[buyers];
        for (int i = 0; i < buyers; i++) {
            tokens[i] = registerAndLogin(uniqueEmail());
            addresses[i] = newAddress(tokens[i]);
            addToCart(tokens[i], book, 1); // stock is 3, so at most 3 of the 6 orders can succeed
        }

        ExecutorService pool = Executors.newFixedThreadPool(buyers);
        try {
            List<Callable<Integer>> jobs = new java.util.ArrayList<>();
            for (int i = 0; i < buyers; i++) {
                int n = i;
                jobs.add(() -> placeOrder(tokens[n], addresses[n], uuid()).getResponse().getStatus());
            }
            int created = 0;
            int conflicts = 0;
            for (Future<Integer> f : pool.invokeAll(jobs)) {
                int s = f.get();
                if (s == 201) {
                    created++;
                } else if (s == 409) {
                    conflicts++;
                }
            }
            assertThat(created).isEqualTo(3);
            assertThat(conflicts).isEqualTo(3);
            assertThat(stock(book)).isZero();
        } finally {
            pool.shutdownNow();
        }
    }

    // ------------------------------------------------------------------ payment
    @Test
    void successfulPaymentConfirmsTheOrderAndProducesAConfirmation() throws Exception {
        String token = registerAndLogin(uniqueEmail());
        long book = newBook(10, "100.00");
        long address = newAddress(token);
        addToCart(token, book, 1);
        long order = createOrder(token, address);

        MvcResult paid = pay(token, order, "CREDIT_CARD", "tok_visa_4242");
        assertThat(paid.getResponse().getStatus()).isEqualTo(201);
        assertThat(this.<String>read(paid, "$.status")).isEqualTo("SUCCESS");
        assertThat(this.<String>read(paid, "$.cardLast4")).isEqualTo("4242");
        assertThat(this.<String>read(paid, "$.gatewayTxnId")).startsWith("txn_");
        assertThat(this.<String>read(paid, "$.currency")).isEqualTo("INR");
        assertThat(((Number) read(paid, "$.amount")).doubleValue()).isEqualTo(140.0); // 100 + 40 shipping
        long paymentId = readLong(paid, "$.id");

        mvc.perform(get("/payments/" + paymentId + "/confirmation").with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Your purchase of the following books is successful"))
                .andExpect(jsonPath("$.payment.status").value("SUCCESS"))
                .andExpect(jsonPath("$.order.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.order.cancellable").value(true))
                .andExpect(jsonPath("$.order.items", hasSize(1)));

        // paying a confirmed order again is a conflict
        assertThat(pay(token, order, "CREDIT_CARD", "tok_visa_4242").getResponse().getStatus()).isEqualTo(409);
        assertThat(jdbc.queryForObject("select count(*) from payments where order_id = ?", Integer.class, order))
                .isEqualTo(1);
    }

    @Test
    void declinedPaymentCanBeRetried() throws Exception {
        String token = registerAndLogin(uniqueEmail());
        long book = newBook(10, "100.00");
        long address = newAddress(token);
        addToCart(token, book, 1);
        long order = createOrder(token, address);

        MvcResult declined = pay(token, order, "DEBIT_CARD", "tok_fail_0005");
        assertThat(declined.getResponse().getStatus()).isEqualTo(402);
        assertThat(this.<String>read(declined, "$.status")).isEqualTo("FAILED");
        assertThat(this.<String>read(declined, "$.failureReason")).isEqualTo("Card declined");
        long failedId = readLong(declined, "$.id");

        mvc.perform(get("/orders").with(bearer(token)))
                .andExpect(jsonPath("$.content[0].status").value("PAYMENT_FAILED"));
        // a failed payment has no confirmation
        mvc.perform(get("/payments/" + failedId + "/confirmation").with(bearer(token)))
                .andExpect(status().isConflict());

        MvcResult retry = pay(token, order, "UPI", "tok_upi_ok");
        assertThat(retry.getResponse().getStatus()).isEqualTo(201);
        assertThat(this.<String>read(retry, "$.status")).isEqualTo("SUCCESS");
        assertThat(jdbc.queryForObject("select status from orders where id = ?", String.class, order))
                .isEqualTo("CONFIRMED");
        assertThat(jdbc.queryForObject("select count(*) from payments where order_id = ?", Integer.class, order))
                .isEqualTo(2);
    }

    @Test
    void paymentValidationAndOwnership() throws Exception {
        String owner = registerAndLogin(uniqueEmail());
        String other = registerAndLogin(uniqueEmail());
        long book = newBook(10, "100.00");
        long address = newAddress(owner);
        addToCart(owner, book, 1);
        long order = createOrder(owner, address);

        mvc.perform(post("/payments").with(bearer(owner)).contentType(APPLICATION_JSON)
                        .content("{\"orderId\":%d,\"method\":\"CASH\",\"paymentToken\":\"t\"}".formatted(order)))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/payments").with(bearer(owner)).contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field=='paymentToken')]").isNotEmpty());
        // another user's order looks like a missing order
        assertThat(pay(other, order, "UPI", "tok_ok").getResponse().getStatus()).isEqualTo(404);
        assertThat(pay(owner, 999999, "UPI", "tok_ok").getResponse().getStatus()).isEqualTo(404);

        MvcResult paid = pay(owner, order, "UPI", "tok_ok");
        long paymentId = readLong(paid, "$.id");
        mvc.perform(get("/payments/" + paymentId + "/confirmation").with(bearer(other)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/payments/999999/confirmation").with(bearer(owner))).andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ history
    @Test
    void orderHistoryIsPrivatePagedAndFilterable() throws Exception {
        Object[] a = confirmedOrder(10, 1);
        String tokenA = (String) a[0];
        long address = newAddress(tokenA);
        long book = newBook(10, "100.00");
        addToCart(tokenA, book, 2);
        long second = createOrder(tokenA, address); // stays PENDING_PAYMENT
        String tokenB = registerAndLogin(uniqueEmail());

        mvc.perform(get("/orders").with(bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(second))        // newest first
                .andExpect(jsonPath("$.content[0].items", hasSize(1)))
                .andExpect(jsonPath("$.content[1].status").value("CONFIRMED"));
        mvc.perform(get("/orders").with(bearer(tokenA)).param("status", "CONFIRMED"))
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/orders").with(bearer(tokenA)).param("size", "1").param("page", "1"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get("/orders").with(bearer(tokenB)))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content", hasSize(0)));
        mvc.perform(get("/orders").with(bearer(tokenA)).param("status", "BOGUS")).andExpect(status().isBadRequest());
    }

    @Test
    void sampleDataHistoryMatchesTheSeed() throws Exception {
        String token = login("asha.rao@example.com", "Password@123");
        mvc.perform(get("/orders").with(bearer(token)).param("status", "CONFIRMED"))
                .andExpect(jsonPath("$.content[0].orderNumber").value("EB-2026-000002"))
                .andExpect(jsonPath("$.content[0].items[0].title").value("The Art of Focus"))
                .andExpect(jsonPath("$.content[0].shippingAddress.city").value("Bengaluru"));
    }

    // ------------------------------------------------------------------ cancel (48 hour rule)
    @Test
    void cancelInsideTheWindowRestocksAndRefunds() throws Exception {
        Object[] c = confirmedOrder(10, 2);
        String token = (String) c[0];
        long order = (Long) c[1];
        long book = (Long) c[2];
        assertThat(stock(book)).isEqualTo(8);

        mvc.perform(post("/orders/" + order + "/cancel").with(bearer(token)).contentType(APPLICATION_JSON)
                        .content("{\"reason\":\"Ordered by mistake\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelReason").value("Ordered by mistake"))
                .andExpect(jsonPath("$.cancelledAt").isNotEmpty())
                .andExpect(jsonPath("$.cancellable").value(false));

        assertThat(stock(book)).as("stock is put back").isEqualTo(10);
        assertThat(jdbc.queryForObject("select status from payments where order_id = ?", String.class, order))
                .isEqualTo("REFUNDED");
        assertThat(jdbc.queryForObject("select refunded_at is not null from payments where order_id = ?",
                Boolean.class, order)).isTrue();

        // cancelling twice is a conflict and does not restock twice
        mvc.perform(post("/orders/" + order + "/cancel").with(bearer(token))).andExpect(status().isConflict());
        assertThat(stock(book)).isEqualTo(10);
    }

    @Test
    void cancelWithoutABodyIsAllowed() throws Exception {
        Object[] c = confirmedOrder(10, 1);
        mvc.perform(post("/orders/" + c[1] + "/cancel").with(bearer((String) c[0])))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void cancelAfter48HoursIsRejectedWith422() throws Exception {
        Object[] c = confirmedOrder(10, 1);
        String token = (String) c[0];
        long order = (Long) c[1];
        long book = (Long) c[2];

        // pretend the order was placed 49 hours ago
        jdbc.update("update orders set placed_at = now() - interval '49 hours', "
                + "cancellable_until = now() - interval '1 hour' where id = ?", order);

        mvc.perform(get("/orders").with(bearer(token)))
                .andExpect(jsonPath("$.content[0].cancellable").value(false));
        mvc.perform(post("/orders/" + order + "/cancel").with(bearer(token)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.detail").value("The cancellation window for this order has passed"));

        assertThat(jdbc.queryForObject("select status from orders where id = ?", String.class, order))
                .isEqualTo("CONFIRMED");
        assertThat(stock(book)).as("nothing restocked").isEqualTo(9);
        assertThat(jdbc.queryForObject("select status from payments where order_id = ?", String.class, order))
                .isEqualTo("SUCCESS");
    }

    @Test
    void unpaidShippedAndForeignOrdersCannotBeCancelled() throws Exception {
        String token = registerAndLogin(uniqueEmail());
        long book = newBook(10, "100.00");
        long address = newAddress(token);
        addToCart(token, book, 1);
        long unpaid = createOrder(token, address);
        mvc.perform(post("/orders/" + unpaid + "/cancel").with(bearer(token))).andExpect(status().isConflict());

        Object[] c = confirmedOrder(10, 1);
        long shipped = (Long) c[1];
        jdbc.update("update orders set status = 'SHIPPED' where id = ?", shipped);
        mvc.perform(post("/orders/" + shipped + "/cancel").with(bearer((String) c[0])))
                .andExpect(status().isConflict());

        // somebody else's order is reported as not found
        mvc.perform(post("/orders/" + shipped + "/cancel").with(bearer(token))).andExpect(status().isNotFound());
        mvc.perform(post("/orders/999999/cancel").with(bearer(token))).andExpect(status().isNotFound());
        mvc.perform(post("/orders/0/cancel").with(bearer(token))).andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ unpaid expiry
    @Test
    void unpaidOrdersExpireAndReleaseTheirStock() throws Exception {
        String token = registerAndLogin(uniqueEmail());
        long book = newBook(10, "100.00");
        long address = newAddress(token);
        addToCart(token, book, 4);
        long order = createOrder(token, address);
        assertThat(stock(book)).isEqualTo(6);

        // too recent: nothing happens
        orderService.expireUnpaidOrders();
        assertThat(stock(book)).isEqualTo(6);

        // older than the 30 minute limit
        jdbc.update("update orders set placed_at = now() - interval '2 hours' where id = ?", order);
        assertThat(orderService.expireUnpaidOrders()).isGreaterThanOrEqualTo(1);

        assertThat(stock(book)).isEqualTo(10);
        assertThat(jdbc.queryForObject("select status from orders where id = ?", String.class, order))
                .isEqualTo("CANCELLED");
        // paying an expired order is refused
        assertThat(pay(token, order, "UPI", "tok_ok").getResponse().getStatus()).isEqualTo(409);
    }

    @Test
    void confirmedOrdersAreNeverExpired() throws Exception {
        Object[] c = confirmedOrder(10, 1);
        jdbc.update("update orders set placed_at = now() - interval '5 hours' where id = ?", (Long) c[1]);
        orderService.expireUnpaidOrders();
        assertThat(jdbc.queryForObject("select status from orders where id = ?", String.class, (Long) c[1]))
                .isEqualTo("CONFIRMED");
    }
}
