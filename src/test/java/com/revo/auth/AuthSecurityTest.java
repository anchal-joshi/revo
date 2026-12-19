package com.revo.auth;

import com.revo.support.ApiResult;
import com.revo.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AuthSecurityTest extends IntegrationTestBase {

    @Test
    void protectedEndpointsNeedAToken() {
        for (String path : List.of("/users/me", "/cart", "/notifications", "/conversations",
                "/products/me", "/purchase-requests/me", "/reviews/me")) {
            ApiResult result = api.get(path, null);
            assertThat(result.status()).as("GET " + path).isEqualTo(401);
            assertThat(result.str("success")).isEqualTo("false");
        }
        assertThat(api.get("/users/me", "not.a.real-token").status()).isEqualTo(401);
    }

    @Test
    void publicEndpointsWorkWithoutAToken() {
        assertThat(api.get("/products", null).status()).isEqualTo(200);

        ApiResult categories = api.get("/categories", null);
        assertThat(categories.status()).isEqualTo(200);
        assertThat((List<?>) categories.at("data")).hasSize(9);
    }

    @Test
    void normalUsersCannotUseAdminEndpoints() {
        createUser("user@example.com");
        createAdmin("admin@example.com");

        String userToken = token("user@example.com");
        assertThat(api.get("/admin/dashboard", userToken).status()).isEqualTo(403);
        assertThat(api.get("/admin/users", userToken).status()).isEqualTo(403);
        assertThat(api.get("/admin/dashboard", null).status()).isEqualTo(401);

        assertThat(api.get("/admin/dashboard", token("admin@example.com")).status()).isEqualTo(200);
    }

    @Test
    void wrongPasswordAndUnknownEmailLookTheSame() {
        createUser("known@example.com");

        ApiResult wrongPassword = login("known@example.com", "Wrong-password-1");
        ApiResult unknownEmail = login("nobody@example.com", "Wrong-password-1");

        assertThat(wrongPassword.status()).isEqualTo(401);
        assertThat(unknownEmail.status()).isEqualTo(401);
        assertThat(wrongPassword.str("message")).isEqualTo(unknownEmail.str("message"));
    }

    @Test
    void loginIsBlockedAfterFiveFailures() {
        createUser("lockout@example.com");

        for (int i = 0; i < 5; i++) {
            assertThat(login("lockout@example.com", "Wrong-password-1").status()).isEqualTo(401);
        }
        // Even the correct password is refused while blocked
        assertThat(login("lockout@example.com").status()).isEqualTo(429);
    }

    @Test
    void aSuspendedUsersTokenStopsWorkingImmediately() {
        var user = createUser("suspend@example.com");
        String accessToken = token("suspend@example.com");
        assertThat(api.get("/users/me", accessToken).status()).isEqualTo(200);

        jdbc.update("UPDATE users SET status = 'SUSPENDED' WHERE id = ?", user.getId());

        // The token hasn't expired, but the account check happens on every request
        assertThat(api.get("/users/me", accessToken).status()).isEqualTo(401);
        assertThat(login("suspend@example.com").status()).isEqualTo(403);
    }

    @Test
    void changingThePasswordEndsOtherSessions() {
        createUser("change@example.com");
        ApiResult loggedIn = login("change@example.com");
        String accessToken = loggedIn.str("data.accessToken");
        String cookie = loggedIn.cookie("revo_refresh");

        // A wrong current password is a 400, not a 401
        assertThat(api.patch("/auth/change-password",
                Map.of("currentPassword", "Wrong-password-1", "newPassword", "NewStrongPass456!"),
                accessToken).status()).isEqualTo(400);

        assertThat(api.patch("/auth/change-password",
                Map.of("currentPassword", PASSWORD, "newPassword", "NewStrongPass456!"),
                accessToken).status()).isEqualTo(200);

        assertThat(api.postWithCookie("/auth/refresh", cookie, null).status()).isEqualTo(401);
        assertThat(login("change@example.com").status()).isEqualTo(401);
        assertThat(login("change@example.com", "NewStrongPass456!").status()).isEqualTo(200);
    }
}