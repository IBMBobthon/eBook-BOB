package com.bob.ebookstore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** User APIs: register, login, profile, and the security rules around them. */
class UserApiTest extends AbstractIntegrationTest {

    @Test
    void registerLoginAndReadProfile() throws Exception {
        String email = uniqueEmail();

        mvc.perform(post("/auth/register").contentType(APPLICATION_JSON).content(registerBody(email)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/users/me")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.firstName").value("Test"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        mvc.perform(post("/auth/login").contentType(APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.lastLoginAt").isNotEmpty());

        String token = login(email, PASSWORD);
        mvc.perform(get("/users/me").with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.phone").value("+919811111111"));
    }

    @Test
    void passwordIsStoredAsBcryptHash() throws Exception {
        String email = uniqueEmail();
        registerAndLogin(email);

        String hash = jdbc.queryForObject("select password_hash from users where email = ?", String.class, email);
        assertThat(hash).startsWith("$2").doesNotContain(PASSWORD);
    }

    @Test
    void duplicateEmailIsRejectedIgnoringCase() throws Exception {
        String email = uniqueEmail();
        mvc.perform(post("/auth/register").contentType(APPLICATION_JSON).content(registerBody(email)))
                .andExpect(status().isCreated());

        mvc.perform(post("/auth/register").contentType(APPLICATION_JSON).content(registerBody(email.toUpperCase())))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Email is already registered"));
    }

    @Test
    void invalidRegistrationReturnsFieldErrors() throws Exception {
        mvc.perform(post("/auth/register").contentType(APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\",\"password\":\"short\",\"phone\":\"abc\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.detail").value("Validation failed"))
                .andExpect(jsonPath("$.errors[?(@.field=='email')]").isNotEmpty())
                .andExpect(jsonPath("$.errors[?(@.field=='password')]").isNotEmpty())
                .andExpect(jsonPath("$.errors[?(@.field=='firstName')]").isNotEmpty())
                .andExpect(jsonPath("$.errors[?(@.field=='phone')]").isNotEmpty());
    }

    @Test
    void malformedJsonReturnsProblemDetail() throws Exception {
        mvc.perform(post("/auth/login").contentType(APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
    }

    @Test
    void wrongPasswordAndUnknownUserGiveTheSameAnswer() throws Exception {
        String email = uniqueEmail();
        registerAndLogin(email);

        mvc.perform(post("/auth/login").contentType(APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"wrong-password\"}".formatted(email)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));

        mvc.perform(post("/auth/login").contentType(APPLICATION_JSON)
                        .content("{\"email\":\"nobody@example.com\",\"password\":\"whatever123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));
    }

    @Test
    void protectedEndpointsNeedAValidToken() throws Exception {
        mvc.perform(get("/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mvc.perform(get("/users/me").with(bearer("garbage.token.value"))).andExpect(status().isUnauthorized());
        mvc.perform(get("/addresses")).andExpect(status().isUnauthorized());
        mvc.perform(get("/orders")).andExpect(status().isUnauthorized());
        mvc.perform(post("/orders").contentType(APPLICATION_JSON).content("{\"addressId\":1}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/payments").contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/payments/1/confirmation")).andExpect(status().isUnauthorized());
    }

    @Test
    void sampleUserCanLogInWithTheDocumentedPassword() throws Exception {
        String token = login("asha.rao@example.com", "Password@123");
        mvc.perform(get("/users/me").with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Asha"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    void catalogueIsPublicAndSwaggerUiIsReachable() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isOk());
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", startsWith("/swagger-ui/")));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths").isNotEmpty());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/orders").with(bearer("x"))).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errors").doesNotExist());
    }
}
