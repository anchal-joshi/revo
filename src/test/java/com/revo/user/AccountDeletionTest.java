package com.revo.user;

import com.revo.support.ApiResult;
import com.revo.support.MarketplaceTestBase;
import com.revo.user.entity.User;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AccountDeletionTest extends MarketplaceTestBase {

    private ApiResult deleteAccount(String token, Object confirmation, String password) {
        return api.delete("/users/me", Map.of("confirmation", confirmation, "password", password), token);
    }

    @Test
    void wrongPasswordAndAdminsAreRefused() {
        User dee = createUser("dee@example.com");
        createAdmin("admin@example.com");
        String deeToken = token("dee@example.com");

        assertThat(api.delete("/users/me", null, deeToken).status()).isEqualTo(400);
        assertThat(deleteAccount(deeToken, false, PASSWORD).status()).isEqualTo(400);
        assertThat(deleteAccount(deeToken, true, "Wrong-password-1").status()).isEqualTo(400);
        assertThat(deleteAccount(null, true, PASSWORD).status()).isEqualTo(401);
        assertThat(deleteAccount(token("admin@example.com"), true, PASSWORD).status()).isEqualTo(403);

        String status = jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, dee.getId());
        assertThat(status).isEqualTo("ACTIVE");
    }

    @Test
    void deletionAnonymizesTheAccountAndClosesItsDeals() {
        User dee = createUser("dee@example.com");
        createUser("anna@example.com");
        User bob = createUser("bob@example.com");
        String deeToken = token("dee@example.com");
        String annaToken = token("anna@example.com");
        String bobToken = token("bob@example.com");

        String soldProduct = completeSale(deeToken, bobToken);                  // Dee sold to Bob
        ApiResult review = api.post("/reviews", Map.of("productId", soldProduct,
                "revieweeId", dee.getId().toString(), "rating", 5), bobToken);
        assertThat(review.status()).isEqualTo(201);

        String openListing = createListing(deeToken);                           // Dee is selling to Bob
        String bobRequest = requestId(bobToken, openListing);
        select(deeToken, bobRequest);

        String annaListing = createListing(annaToken);                          // Dee wants to buy from Anna
        String deeRequest = requestId(deeToken, annaListing);

        assertThat(deleteAccount(deeToken, true, PASSWORD).status()).isEqualTo(200);

        // The row is anonymized, nothing personal is left
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT full_name, email, phone, status, length(deleted_email_hash) AS hash_length "
                        + "FROM users WHERE id = ?", dee.getId());
        assertThat(row.get("full_name")).isEqualTo("Deleted user");
        assertThat((String) row.get("email")).startsWith("deleted-").endsWith("@deleted.invalid");
        assertThat(row.get("phone")).isEqualTo("Deleted");
        assertThat(row.get("status")).isEqualTo("DELETED");
        assertThat(row.get("hash_length")).isEqualTo(64);

        // Deals are closed, history is kept
        assertThat(productStatus(openListing)).isEqualTo("REMOVED");
        assertThat(productStatus(soldProduct)).isEqualTo("SOLD");
        assertThat(requestStatus(bobRequest)).isEqualTo("RELEASED");
        assertThat(conversationStatusFor(bobRequest)).isEqualTo("READ_ONLY");
        assertThat(requestStatus(deeRequest)).isEqualTo("CANCELLED");
        assertThat(productStatus(annaListing)).isEqualTo("AVAILABLE");
        assertThat(notifications(bob, "SELECTION_RELEASED")).isEqualTo(1);
        assertThat(allNotifications(dee)).isZero();

        // Dee is locked out immediately
        assertThat(api.get("/users/me", deeToken).status()).isEqualTo(401);
        assertThat(login("dee@example.com").status()).isEqualTo(401);
        assertThat(api.get("/users/" + dee.getId(), null).status()).isEqualTo(404);

        // The review survives, but shows no personal data
        String reviews = api.get("/products/" + soldProduct + "/reviews", null).body();
        assertThat(reviews).contains("Deleted user").doesNotContain("dee@example.com");
        String listing = api.get("/products/" + soldProduct, null).body();
        assertThat(listing).contains("Deleted user").doesNotContain("dee@example.com");
    }

    @Test
    void aDeletedEmailStaysReserved() {
        createUser("gone@example.com");
        String token = token("gone@example.com");
        assertThat(deleteAccount(token, true, PASSWORD).status()).isEqualTo(200);

        assertThat(api.post("/auth/register", registrationBody("gone@example.com"), null).status())
                .isEqualTo(409);
        assertThat(api.post("/auth/register", registrationBody("GONE@Example.com"), null).status())
                .isEqualTo(409);
        assertThat(api.post("/auth/register", registrationBody("someone-else@example.com"), null).status())
                .isEqualTo(201);
    }
}