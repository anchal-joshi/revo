package com.revo.review;

import com.revo.support.ApiResult;
import com.revo.support.MarketplaceTestBase;
import com.revo.user.entity.User;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReviewRulesTest extends MarketplaceTestBase {

    @Test
    void reviewsNeedACompletedSale() {
        User seller = createUser("seller@example.com");
        createUser("buyer@example.com");
        String sellerToken = token("seller@example.com");
        String buyerToken = token("buyer@example.com");

        String product = createListing(sellerToken);             // never sold
        ApiResult result = review(buyerToken, product, seller, 5);
        assertThat(result.status()).isEqualTo(409);
    }

    @Test
    void onlyTheTwoPartiesCanReviewOnceEach() {
        User seller = createUser("seller@example.com");
        User buyer = createUser("buyer@example.com");
        User stranger = createUser("stranger@example.com");
        String sellerToken = token("seller@example.com");
        String buyerToken = token("buyer@example.com");
        String strangerToken = token("stranger@example.com");
        String product = completeSale(sellerToken, buyerToken);

        assertThat(review(strangerToken, product, seller, 5).status()).isEqualTo(403);
        assertThat(review(buyerToken, product, stranger, 5).status()).isEqualTo(400);   // wrong reviewee
        assertThat(review(buyerToken, product, buyer, 5).status()).isEqualTo(400);      // yourself
        assertThat(review(buyerToken, product, seller, 6).status()).isEqualTo(400);     // rating range
        assertThat(review(buyerToken, product, seller, 0).status()).isEqualTo(400);

        assertThat(review(buyerToken, product, seller, 5).status()).isEqualTo(201);
        assertThat(review(buyerToken, product, seller, 1).status()).isEqualTo(409);     // once only
        assertThat(review(sellerToken, product, buyer, 4).status()).isEqualTo(201);     // other direction

        assertThat(countOf("SELECT count(*) FROM reviews")).isEqualTo(2);
    }

    @Test
    void theReviewerAlwaysComesFromTheToken() {
        User seller = createUser("seller@example.com");
        User buyer = createUser("buyer@example.com");
        String sellerToken = token("seller@example.com");
        String buyerToken = token("buyer@example.com");
        String product = completeSale(sellerToken, buyerToken);

        Map<String, Object> body = reviewBody(product, seller, 5);
        body.put("reviewerId", seller.getId().toString());          // an attempt to review as someone else
        assertThat(api.post("/reviews", body, buyerToken).status()).isEqualTo(201);

        String reviewer = jdbc.queryForObject("SELECT reviewer_id::text FROM reviews", String.class);
        assertThat(reviewer).isEqualTo(buyer.getId().toString());
    }

    @Test
    void averageRatingAppearsOnProfiles() {
        User seller = createUser("seller@example.com");
        createUser("b1@example.com");
        createUser("b2@example.com");
        createUser("b3@example.com");
        String sellerToken = token("seller@example.com");

        int[] ratings = {5, 4, 4};
        String[] buyers = {"b1@example.com", "b2@example.com", "b3@example.com"};
        for (int i = 0; i < 3; i++) {
            String buyerToken = token(buyers[i]);
            String product = completeSale(sellerToken, buyerToken);
            assertThat(review(buyerToken, product, seller, ratings[i]).status()).isEqualTo(201);
        }

        ApiResult profile = api.get("/users/" + seller.getId(), null);
        assertThat(profile.str("data.averageRating")).isEqualTo("4.3");   // (5 + 4 + 4) / 3 rounded
        assertThat(profile.str("data.totalReviews")).isEqualTo("3");
        assertThat(api.get("/users/me", sellerToken).str("data.averageRating")).isEqualTo("4.3");
    }

    // ---------- Helpers ----------

    private ApiResult review(String token, String productId, User reviewee, int rating) {
        return api.post("/reviews", reviewBody(productId, reviewee, rating), token);
    }

    private Map<String, Object> reviewBody(String productId, User reviewee, int rating) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("productId", UUID.fromString(productId).toString());
        body.put("revieweeId", reviewee.getId().toString());
        body.put("rating", rating);
        body.put("comment", "Friendly and smooth transaction.");
        return body;
    }
}