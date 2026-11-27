package com.bob.ebookstore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** Refresh tokens: rotation, reuse detection, expiry, logout and storage. */
class RefreshTokenApiTest extends AbstractIntegrationTest {

    private MvcResult loginResult(String email) throws Exception {
        return mvc.perform(post("/auth/login").contentType(APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
                .andExpect(status().isOk()).andReturn();
    }

    private static String body(String refreshToken) {
        return "{\"refreshToken\":\"%s\"}".formatted(refreshToken);
    }

    private org.springframework.test.web.servlet.ResultActions refresh(String refreshToken) throws Exception {
        return mvc.perform(post("/auth/refresh").contentType(APPLICATION_JSON).content(body(refreshToken)));
    }

    private String registered() throws Exception {
        String email = uniqueEmail();
        registerAndLogin(email);
        return email;
    }

    @Test
    void loginReturnsARefreshTokenThatIsStoredOnlyAsAHash() throws Exception {
        String email = registered();
        MvcResult login = loginResult(email);
        String refreshToken = read(login, "$.refreshToken");

        assertThat(refreshToken).isNotBlank().hasSizeGreaterThanOrEqualTo(40);
        assertThat(readLong(login, "$.refreshExpiresIn")).isEqualTo(1_209_600L);

        List<Map<String, Object>> rows = jdbc.queryForList(
                "select token_hash, used_at, revoked_at from refresh_tokens where token_hash = ?",
                RefreshTokenHashes.sha256(refreshToken));
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).get("token_hash").toString()).isNotEqualTo(refreshToken).hasSize(64);
        assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where token_hash = ?", Integer.class,
                refreshToken)).isZero();
    }

    @Test
    void refreshIssuesNewTokensAndTheNewAccessTokenWorks() throws Exception {
        String email = registered();
        String first = read(loginResult(email), "$.refreshToken");

        MvcResult refreshed = refresh(first)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.user.email").value(email))
                .andReturn();

        String second = read(refreshed, "$.refreshToken");
        assertThat(second).isNotEqualTo(first);

        mvc.perform(get("/users/me").with(bearer(read(refreshed, "$.accessToken"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));

        // the new token can be refreshed again (chain of rotations)
        refresh(second).andExpect(status().isOk());
    }

    @Test
    void aUsedRefreshTokenIsRejectedAndRevokesTheWholeSession() throws Exception {
        String email = registered();
        String first = read(loginResult(email), "$.refreshToken");
        String second = read(refresh(first).andExpect(status().isOk()).andReturn(), "$.refreshToken");

        refresh(first)
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.detail").value("Invalid or expired refresh token"));

        // reuse is treated as theft: the token that replaced it is revoked as well
        refresh(second).andExpect(status().isUnauthorized());
    }

    @Test
    void sessionsOfTheSameUserAreIndependent() throws Exception {
        String email = registered();
        String deviceA = read(loginResult(email), "$.refreshToken");
        String deviceB = read(loginResult(email), "$.refreshToken");

        refresh(deviceA).andExpect(status().isOk());
        refresh(deviceA).andExpect(status().isUnauthorized()); // reuse revokes only device A's family
        refresh(deviceB).andExpect(status().isOk());
    }

    @Test
    void unknownAndMalformedTokensAreRejected() throws Exception {
        refresh("not-a-real-token").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid or expired refresh token"));

        mvc.perform(post("/auth/refresh").contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field=='refreshToken')]").isNotEmpty());
        mvc.perform(post("/auth/refresh").contentType(APPLICATION_JSON).content("{\"refreshToken\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void anAccessTokenIsNotAcceptedAsARefreshToken() throws Exception {
        // a JWT is longer than the 200 character limit of the field, so it is rejected as invalid input
        String accessToken = read(loginResult(registered()), "$.accessToken");
        assertThat(accessToken.length()).isGreaterThan(200);
        refresh(accessToken).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field=='refreshToken')]").isNotEmpty());
    }

    @Test
    void anExpiredRefreshTokenIsRejected() throws Exception {
        String refreshToken = read(loginResult(registered()), "$.refreshToken");
        jdbc.update("update refresh_tokens set created_at = now() - interval '20 days', "
                + "expires_at = now() - interval '1 day' where token_hash = ?", RefreshTokenHashes.sha256(refreshToken));

        refresh(refreshToken).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid or expired refresh token"));
    }

    @Test
    void logoutRevokesTheSessionAndIsIdempotent() throws Exception {
        String refreshToken = read(loginResult(registered()), "$.refreshToken");

        mvc.perform(post("/auth/logout").contentType(APPLICATION_JSON).content(body(refreshToken)))
                .andExpect(status().isNoContent());
        refresh(refreshToken).andExpect(status().isUnauthorized());

        mvc.perform(post("/auth/logout").contentType(APPLICATION_JSON).content(body(refreshToken)))
                .andExpect(status().isNoContent());
        mvc.perform(post("/auth/logout").contentType(APPLICATION_JSON).content(body("unknown")))
                .andExpect(status().isNoContent());
    }

    @Test
    void logoutAlsoRevokesTokensIssuedByEarlierRefreshes() throws Exception {
        String first = read(loginResult(registered()), "$.refreshToken");
        String second = read(refresh(first).andExpect(status().isOk()).andReturn(), "$.refreshToken");

        mvc.perform(post("/auth/logout").contentType(APPLICATION_JSON).content(body(second)))
                .andExpect(status().isNoContent());
        refresh(second).andExpect(status().isUnauthorized());
    }

    @Test
    void aDisabledUserCannotRefresh() throws Exception {
        String email = registered();
        String refreshToken = read(loginResult(email), "$.refreshToken");
        jdbc.update("update users set enabled = false where email = ?", email);

        refresh(refreshToken).andExpect(status().isUnauthorized());
    }

    @Test
    void concurrentUseOfOneTokenLetsAtMostOneRequestWin() throws Exception {
        String refreshToken = read(loginResult(registered()), "$.refreshToken");

        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Callable<Integer>> calls = java.util.stream.IntStream.range(0, 4)
                    .<Callable<Integer>>mapToObj(i -> () -> refresh(refreshToken).andReturn().getResponse().getStatus())
                    .toList();
            int ok = 0;
            for (Future<Integer> f : pool.invokeAll(calls)) {
                int code = f.get();
                assertThat(code).isIn(200, 401);
                if (code == 200) {
                    ok++;
                }
            }
            assertThat(ok).isLessThanOrEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void deletingTheUserRemovesTheirRefreshTokens() throws Exception {
        String email = registered();
        String refreshToken = read(loginResult(email), "$.refreshToken");
        String hash = RefreshTokenHashes.sha256(refreshToken);
        assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where token_hash = ?", Integer.class,
                hash)).isEqualTo(1);

        jdbc.update("delete from users where email = ?", email);
        assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where token_hash = ?", Integer.class,
                hash)).isZero();
    }
}
