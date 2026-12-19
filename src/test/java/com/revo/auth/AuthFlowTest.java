package com.revo.auth;

import com.revo.support.ApiResult;
import com.revo.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

class AuthFlowTest extends IntegrationTestBase {

    @Test
    void fullSessionLifecycle() {
        String email = "flow@example.com";

        // Register: 201, unverified, and no session is issued
        ApiResult registered = api.post("/auth/register", registrationBody(email), null);
        assertThat(registered.status()).isEqualTo(201);
        assertThat(registered.str("data.emailVerified")).isEqualTo("false");
        assertThat(registered.body()).doesNotContain("accessToken");

        // The app asked the (mocked) email service to send the verification token
        ArgumentCaptor<String> tokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService, timeout(5000))
                .sendVerificationEmail(eq(email), anyString(), tokenCaptor.capture(), anyLong());
        String verificationToken = tokenCaptor.getValue();

        // Not verified yet: login is refused
        assertThat(login(email).status()).isEqualTo(403);

        // Verify once: OK. The same token again: refused.
        assertThat(api.post("/auth/verify-email", Map.of("token", verificationToken), null).status())
                .isEqualTo(200);
        assertThat(api.post("/auth/verify-email", Map.of("token", verificationToken), null).status())
                .isEqualTo(400);

        // Login: access token in the body, refresh token ONLY in the cookie
        ApiResult loggedIn = login(email);
        assertThat(loggedIn.status()).isEqualTo(200);
        String accessToken = loggedIn.str("data.accessToken");
        assertThat(accessToken).isNotBlank();
        assertThat(loggedIn.str("data.tokenType")).isEqualTo("Bearer");
        assertThat(loggedIn.body()).doesNotContain("refresh");
        String firstCookie = loggedIn.cookie("revo_refresh");
        assertThat(firstCookie).isNotNull();
        assertThat(loggedIn.headers().allValues("set-cookie").get(0))
                .contains("HttpOnly").contains("Path=/api/v1/auth");

        // The access token works, and /me never shows a password hash
        ApiResult me = api.get("/auth/me", accessToken);
        assertThat(me.status()).isEqualTo(200);
        assertThat(me.str("data.email")).isEqualTo(email);
        assertThat(me.body()).doesNotContain("password");

        // Refresh rotates the cookie
        ApiResult refreshed = api.postWithCookie("/auth/refresh", firstCookie, null);
        assertThat(refreshed.status()).isEqualTo(200);
        String secondCookie = refreshed.cookie("revo_refresh");
        assertThat(secondCookie).isNotNull().isNotEqualTo(firstCookie);

        // Replaying the OLD cookie is detected: refused, and every session is revoked
        assertThat(api.postWithCookie("/auth/refresh", firstCookie, null).status()).isEqualTo(401);
        assertThat(api.postWithCookie("/auth/refresh", secondCookie, null).status()).isEqualTo(401);
    }

    @Test
    void logoutRevokesTheRefreshToken() {
        createUser("logout@example.com");
        ApiResult loggedIn = login("logout@example.com");
        String accessToken = loggedIn.str("data.accessToken");
        String cookie = loggedIn.cookie("revo_refresh");

        assertThat(api.send("POST", "/auth/logout", null, accessToken, cookie).status()).isEqualTo(200);
        assertThat(api.postWithCookie("/auth/refresh", cookie, null).status()).isEqualTo(401);
    }

    @Test
    void registrationNeedsAtLeastOneInterest() {
        Map<String, Object> body = registrationBody("nointerest@example.com");
        body.put("interestCategoryIds", List.of());
        body.put("customInterests", List.of());

        ApiResult result = api.post("/auth/register", body, null);
        assertThat(result.status()).isEqualTo(400);
        assertThat(result.body()).contains("atLeastOneInterest");
    }

    @Test
    void registeringTheSameEmailTwiceIsRefused() {
        assertThat(api.post("/auth/register", registrationBody("dup@example.com"), null).status())
                .isEqualTo(201);
        // Same address in different capitals counts as the same email
        assertThat(api.post("/auth/register", registrationBody("DUP@Example.com"), null).status())
                .isEqualTo(409);
    }

    @Test
    void registrationCannotChooseARoleOrVerifiedFlag() {
        Map<String, Object> body = registrationBody("sneaky@example.com");
        body.put("role", "ADMIN");
        body.put("emailVerified", true);
        body.put("status", "ACTIVE");

        assertThat(api.post("/auth/register", body, null).status()).isEqualTo(201);

        Map<String, Object> row = jdbc.queryForMap(
                "SELECT role, email_verified FROM users WHERE email = 'sneaky@example.com'");
        assertThat(row.get("role")).isEqualTo("USER");
        assertThat(row.get("email_verified")).isEqualTo(false);
    }

    // ---------- Helpers ----------

    private Map<String, Object> registrationBody(String email) {
        UUID categoryId = categoryRepository.findAll().get(0).getId();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("fullName", "Test Person");
        body.put("email", email);
        body.put("password", PASSWORD);
        body.put("phone", "+9779812345678");
        body.put("district", "Kathmandu");
        body.put("municipality", "Kathmandu Metropolitan City");
        body.put("bio", "Testing");
        body.put("interestCategoryIds", List.of(categoryId.toString()));
        body.put("customInterests", List.of("Computer accessories"));
        return body;
    }
}