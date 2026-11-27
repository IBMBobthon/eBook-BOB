package com.bob.ebookstore;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Starts the whole application against a real PostgreSQL (embedded binaries, no Docker needed)
 * with the Flyway schema and the "dev" sample data. All test classes share one database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
public abstract class AbstractIntegrationTest {

    protected static final String PASSWORD = "S3cure#Pass1";
    private static final AtomicInteger COUNTER = new AtomicInteger();
    private static final EmbeddedPostgres POSTGRES = start();

    private static EmbeddedPostgres start() {
        try {
            return EmbeddedPostgres.builder().start();
        } catch (IOException e) {
            throw new IllegalStateException("Could not start embedded PostgreSQL", e);
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> POSTGRES.getJdbcUrl("postgres", "postgres"));
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JdbcTemplate jdbc;

    // ------------------------------------------------------------------ helpers
    protected static String uniqueEmail() {
        return "tester" + COUNTER.incrementAndGet() + "." + UUID.randomUUID().toString().substring(0, 8)
                + "@example.com";
    }

    protected static String uuid() {
        return UUID.randomUUID().toString();
    }

    protected static RequestPostProcessor bearer(String token) {
        return request -> {
            request.addHeader("Authorization", "Bearer " + token);
            return request;
        };
    }

    protected static <T> T read(MvcResult result, String jsonPath) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), jsonPath);
    }

    protected static long readLong(MvcResult result, String jsonPath) throws Exception {
        Number n = read(result, jsonPath);
        return n.longValue();
    }

    protected String registerBody(String email) {
        return """
                {"email":"%s","password":"%s","firstName":"Test","lastName":"User","phone":"+919811111111"}"""
                .formatted(email, PASSWORD);
    }

    /** Registers a new customer and returns the access token. */
    protected String registerAndLogin(String email) throws Exception {
        mvc.perform(post("/auth/register").contentType(APPLICATION_JSON).content(registerBody(email)))
                .andExpect(status().isCreated());
        return login(email, PASSWORD);
    }

    protected String login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/auth/login").contentType(APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isOk()).andReturn();
        return read(result, "$.accessToken");
    }

    protected int stock(long bookId) {
        return jdbc.queryForObject("select stock_qty from books where id = ?", Integer.class, bookId);
    }
}
