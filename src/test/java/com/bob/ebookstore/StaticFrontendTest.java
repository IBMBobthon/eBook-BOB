package com.bob.ebookstore;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The storefront in src/main/resources/static must be public, while the rest of the API stays protected. */
class StaticFrontendTest extends AbstractIntegrationTest {

    @ParameterizedTest
    @ValueSource(strings = {"/index.html", "/book-details.html", "/cart.html", "/checkout.html",
            "/order-confirmation.html", "/styles.css", "/app.js"})
    void storefrontFilesAreServedWithoutLogin(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isOk());
    }

    @Test
    void welcomePageIsTheCatalogue() throws Exception {
        // Spring forwards "/" to index.html (MockMvc does not follow forwards)
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("index.html"));
    }

    @Test
    void protectedApiIsStillProtected() throws Exception {
        mvc.perform(get("/orders")).andExpect(status().isUnauthorized());
    }
}
