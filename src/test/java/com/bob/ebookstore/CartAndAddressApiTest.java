package com.bob.ebookstore;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** Cart APIs (guest and signed-in) and Address APIs. */
class CartAndAddressApiTest extends AbstractIntegrationTest {

    private static final String ADD = "{\"bookId\":%d,\"quantity\":%d}";

    // ------------------------------------------------------------------ cart
    @Test
    void guestCartLifecycle() throws Exception {
        String session = "guest-" + uuid();

        mvc.perform(get("/cart").header("X-Session-Id", session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.itemCount").value(0))
                .andExpect(jsonPath("$.subtotal").value(0.0));

        // add the same book twice: quantities add up
        mvc.perform(post("/cart/items").header("X-Session-Id", session).contentType(APPLICATION_JSON)
                        .content(ADD.formatted(1, 1)))
                .andExpect(status().isOk());
        MvcResult added = mvc.perform(post("/cart/items").header("X-Session-Id", session)
                        .contentType(APPLICATION_JSON).content(ADD.formatted(1, 2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.items[0].unitPrice").value(149.0))
                .andExpect(jsonPath("$.items[0].lineTotal").value(447.0))
                .andExpect(jsonPath("$.items[0].book.title").value("The Joy of Minimalism"))
                .andExpect(jsonPath("$.subtotal").value(447.0))
                .andExpect(jsonPath("$.itemCount").value(3))
                .andReturn();
        long itemId = readLong(added, "$.items[0].id");

        mvc.perform(post("/cart/items").header("X-Session-Id", session).contentType(APPLICATION_JSON)
                        .content(ADD.formatted(5, 1)))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.subtotal").value(626.0));

        mvc.perform(put("/cart/items/" + itemId).header("X-Session-Id", session).contentType(APPLICATION_JSON)
                        .content("{\"quantity\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(1))
                .andExpect(jsonPath("$.subtotal").value(328.0));

        mvc.perform(delete("/cart/items/" + itemId).header("X-Session-Id", session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.subtotal").value(179.0));

        // the item is gone: removing it again is a 404
        mvc.perform(delete("/cart/items/" + itemId).header("X-Session-Id", session))
                .andExpect(status().isNotFound());
    }

    @Test
    void guestWithoutSessionHeaderGets400() throws Exception {
        mvc.perform(get("/cart")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("The X-Session-Id header is required when you are not signed in"));
        mvc.perform(post("/cart/items").contentType(APPLICATION_JSON).content(ADD.formatted(1, 1)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cartValidationAndLimits() throws Exception {
        String s = "guest-" + uuid();
        mvc.perform(post("/cart/items").header("X-Session-Id", s).contentType(APPLICATION_JSON)
                        .content(ADD.formatted(1, 0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field=='quantity')]").isNotEmpty());
        mvc.perform(post("/cart/items").header("X-Session-Id", s).contentType(APPLICATION_JSON)
                        .content(ADD.formatted(1, 21)))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/cart/items").header("X-Session-Id", s).contentType(APPLICATION_JSON)
                        .content("{\"quantity\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field=='bookId')]").isNotEmpty());
        mvc.perform(post("/cart/items").header("X-Session-Id", s).contentType(APPLICATION_JSON)
                        .content(ADD.formatted(99999, 1)))
                .andExpect(status().isNotFound());
        // more than the stock of 55 (book 6) is a conflict, not a server error
        long bookWith3 = insertBookWithStock(3);
        mvc.perform(post("/cart/items").header("X-Session-Id", s).contentType(APPLICATION_JSON)
                        .content(ADD.formatted(bookWith3, 4)))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mvc.perform(post("/cart/items").header("X-Session-Id", s).contentType(APPLICATION_JSON)
                        .content(ADD.formatted(bookWith3, 3)))
                .andExpect(status().isOk());
        mvc.perform(post("/cart/items").header("X-Session-Id", s).contentType(APPLICATION_JSON)
                        .content(ADD.formatted(bookWith3, 1)))
                .andExpect(status().isConflict());
    }

    @Test
    void signedInUserCartIsPrivateAndPersistent() throws Exception {
        String tokenA = registerAndLogin(uniqueEmail());
        String tokenB = registerAndLogin(uniqueEmail());

        MvcResult added = mvc.perform(post("/cart/items").with(bearer(tokenA)).contentType(APPLICATION_JSON)
                        .content(ADD.formatted(2, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andReturn();
        long itemId = readLong(added, "$.items[0].id");

        mvc.perform(get("/cart").with(bearer(tokenA)))
                .andExpect(jsonPath("$.items", hasSize(1)));
        mvc.perform(get("/cart").with(bearer(tokenB)))
                .andExpect(jsonPath("$.items", hasSize(0)));

        // user B can neither see, change nor delete user A's cart item
        mvc.perform(put("/cart/items/" + itemId).with(bearer(tokenB)).contentType(APPLICATION_JSON)
                        .content("{\"quantity\":5}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/cart/items/" + itemId).with(bearer(tokenB))).andExpect(status().isNotFound());
        mvc.perform(get("/cart").with(bearer(tokenA)))
                .andExpect(jsonPath("$.items[0].quantity").value(1));
    }

    // ------------------------------------------------------------------ addresses
    private static String address(String city, boolean isDefault) {
        return """
                {"label":"Home","fullName":"Asha Rao","phone":"+919800000001","line1":"12 Lake View Road",
                 "city":"%s","state":"Karnataka","postalCode":"560001","isDefault":%s}""".formatted(city, isDefault);
    }

    @Test
    void addUpdateAndListAddresses() throws Exception {
        String token = registerAndLogin(uniqueEmail());

        mvc.perform(get("/addresses").with(bearer(token)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));

        // the first address becomes the default even if the client did not ask for it
        MvcResult first = mvc.perform(post("/addresses").with(bearer(token)).contentType(APPLICATION_JSON)
                        .content(address("Bengaluru", false)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.isDefault").value(true))
                .andExpect(jsonPath("$.countryCode").value("IN"))
                .andExpect(jsonPath("$.postalCode").value("560001"))
                .andReturn();
        long firstId = readLong(first, "$.id");

        // a new default address takes the flag from the old one
        MvcResult second = mvc.perform(post("/addresses").with(bearer(token)).contentType(APPLICATION_JSON)
                        .content(address("Mysuru", true)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isDefault").value(true))
                .andReturn();
        long secondId = readLong(second, "$.id");

        mvc.perform(get("/addresses").with(bearer(token)))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(secondId))      // default address is listed first
                .andExpect(jsonPath("$[0].isDefault").value(true))
                .andExpect(jsonPath("$[1].id").value(firstId))
                .andExpect(jsonPath("$[1].isDefault").value(false));

        // update fields; leaving isDefault out keeps the current value
        mvc.perform(put("/addresses/" + firstId).with(bearer(token)).contentType(APPLICATION_JSON)
                        .content("""
                                {"label":"Office","fullName":"Asha Rao","phone":"+919800000001",
                                 "line1":"88 Tech Park","city":"Bengaluru","state":"Karnataka","postalCode":"560103"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.label").value("Office"))
                .andExpect(jsonPath("$.line1").value("88 Tech Park"))
                .andExpect(jsonPath("$.isDefault").value(false));

        // make the first one the default again
        mvc.perform(put("/addresses/" + firstId).with(bearer(token)).contentType(APPLICATION_JSON)
                        .content(address("Bengaluru", true)))
                .andExpect(jsonPath("$.isDefault").value(true));
        mvc.perform(get("/addresses").with(bearer(token)))
                .andExpect(jsonPath("$[0].id").value(firstId))
                .andExpect(jsonPath("$[1].isDefault").value(false));
        org.assertj.core.api.Assertions.assertThat(jdbc.queryForObject(
                "select count(*) from addresses where is_default and not deleted and user_id = "
                        + "(select user_id from addresses where id = ?)", Integer.class, firstId)).isEqualTo(1);
    }

    @Test
    void addressValidationAndOwnership() throws Exception {
        String owner = registerAndLogin(uniqueEmail());
        String other = registerAndLogin(uniqueEmail());

        mvc.perform(post("/addresses").with(bearer(owner)).contentType(APPLICATION_JSON)
                        .content("{\"fullName\":\"X\",\"phone\":\"12\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field=='phone')]").isNotEmpty())
                .andExpect(jsonPath("$.errors[?(@.field=='line1')]").isNotEmpty())
                .andExpect(jsonPath("$.errors[?(@.field=='postalCode')]").isNotEmpty());

        MvcResult created = mvc.perform(post("/addresses").with(bearer(owner)).contentType(APPLICATION_JSON)
                        .content(address("Bengaluru", true)))
                .andExpect(status().isCreated()).andReturn();
        long id = readLong(created, "$.id");

        mvc.perform(put("/addresses/" + id).with(bearer(other)).contentType(APPLICATION_JSON)
                        .content(address("Hacked", true)))
                .andExpect(status().isNotFound());
        mvc.perform(put("/addresses/99999").with(bearer(owner)).contentType(APPLICATION_JSON)
                        .content(address("Nowhere", false)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/addresses").with(bearer(other))).andExpect(jsonPath("$", hasSize(0)));
    }

    // ------------------------------------------------------------------ test data
    private long insertBookWithStock(int stock) {
        String isbn = "978-9-" + (10000 + (int) (Math.random() * 89999)) + "-" + (100 + (int) (Math.random() * 899))
                + "-0";
        return jdbc.queryForObject("""
                insert into books (isbn, title, category_id, mrp, sale_price, stock_qty)
                values (?, 'Limited Edition', 2, 100.00, 90.00, ?) returning id""", Long.class, isbn, stock);
    }
}
