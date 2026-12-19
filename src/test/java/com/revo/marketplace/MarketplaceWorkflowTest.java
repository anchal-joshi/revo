package com.revo.marketplace;

import com.revo.support.ApiResult;
import com.revo.support.MarketplaceTestBase;
import com.revo.user.entity.User;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MarketplaceWorkflowTest extends MarketplaceTestBase {

    @Test
    void duplicateAndOwnRequestsAreRefused() {
        createUser("seller@example.com");
        createUser("buyer@example.com");
        String seller = token("seller@example.com");
        String buyer = token("buyer@example.com");
        String product = createListing(seller);

        assertThat(requestToBuy(seller, product).status()).isEqualTo(409);   // own listing
        assertThat(requestToBuy(buyer, product).status()).isEqualTo(201);
        assertThat(requestToBuy(buyer, product).status()).isEqualTo(409);    // duplicate active request
        assertThat(countOf("SELECT count(*) FROM purchase_requests")).isEqualTo(1);
    }

    @Test
    void deliveryChoiceRules() {
        createUser("seller@example.com");
        createUser("buyer@example.com");
        String seller = token("seller@example.com");
        String buyer = token("buyer@example.com");

        String both = createListing(seller, "BOTH");
        assertThat(requestToBuy(buyer, both).status()).isEqualTo(400);       // choice required
        assertThat(api.post("/products/" + both + "/purchase-requests",
                Map.of("deliveryChoice", "SELLER_DELIVERY"), buyer).status()).isEqualTo(201);

        String pickupOnly = createListing(seller, "BUYER_PICKUP");
        assertThat(api.post("/products/" + pickupOnly + "/purchase-requests",
                Map.of("deliveryChoice", "SELLER_DELIVERY"), buyer).status()).isEqualTo(400);
        ApiResult automatic = requestToBuy(buyer, pickupOnly);               // filled in automatically
        assertThat(automatic.status()).isEqualTo(201);
        assertThat(automatic.str("data.deliveryChoice")).isEqualTo("BUYER_PICKUP");
    }

    @Test
    void selectingOneApplicantDoesNotNotifyTheOthers() {
        createUser("seller@example.com");
        User b = createUser("b@example.com");
        User c = createUser("c@example.com");
        String seller = token("seller@example.com");
        String tokenB = token("b@example.com");
        String tokenC = token("c@example.com");

        String product = createListing(seller);
        String requestB = requestId(tokenB, product);
        String requestC = requestId(tokenC, product);

        assertThat(api.patch("/purchase-requests/" + requestB + "/select", Map.of("confirmation", false), seller)
                .status()).isEqualTo(400);
        assertThat(select(tokenB, requestB).status()).isEqualTo(403);        // the buyer can't select
        assertThat(select(seller, requestB).status()).isEqualTo(200);
        assertThat(select(seller, requestC).status()).isEqualTo(409);        // only one at a time

        assertThat(requestStatus(requestB)).isEqualTo("SELECTED");
        assertThat(requestStatus(requestC)).isEqualTo("PENDING");
        assertThat(productStatus(product)).isEqualTo("AVAILABLE");           // selecting is not selling
        assertThat(countOf("SELECT count(*) FROM conversations")).isEqualTo(1);

        assertThat(notifications(b, "BUYER_SELECTED")).isEqualTo(1);
        assertThat(allNotifications(c)).isZero();                            // C hears nothing
    }

    @Test
    void releaseAndCancelLetTheSellerPickAgain() {
        User seller = createUser("seller@example.com");
        User b = createUser("b@example.com");
        createUser("c@example.com");
        createUser("d@example.com");
        String sellerToken = token("seller@example.com");
        String tokenB = token("b@example.com");
        String tokenC = token("c@example.com");
        String tokenD = token("d@example.com");

        String product = createListing(sellerToken);
        String requestB = requestId(tokenB, product);
        String requestC = requestId(tokenC, product);
        String requestD = requestId(tokenD, product);

        // Seller releases B, and the chat becomes read-only
        assertThat(select(sellerToken, requestB).status()).isEqualTo(200);
        assertThat(release(sellerToken, requestB).status()).isEqualTo(200);
        assertThat(requestStatus(requestB)).isEqualTo("RELEASED");
        assertThat(conversationStatusFor(requestB)).isEqualTo("READ_ONLY");
        assertThat(notifications(b, "SELECTION_RELEASED")).isEqualTo(1);

        // Seller picks C, and C cancels
        assertThat(select(sellerToken, requestC).status()).isEqualTo(200);
        assertThat(cancel(tokenB, requestC).status()).isEqualTo(404);        // B has nothing to do with it
        assertThat(cancel(tokenC, requestC).status()).isEqualTo(200);
        assertThat(requestStatus(requestC)).isEqualTo("CANCELLED");
        assertThat(conversationStatusFor(requestC)).isEqualTo("READ_ONLY");
        assertThat(notifications(seller, "SELECTION_RELEASED")).isEqualTo(1);

        // The seller can select again, and a released buyer may request again
        assertThat(select(sellerToken, requestD).status()).isEqualTo(200);
        assertThat(requestToBuy(tokenB, product).status()).isEqualTo(201);
    }

    @Test
    void rejectingNotifiesOnlyThatBuyer() {
        createUser("seller@example.com");
        User b = createUser("b@example.com");
        User c = createUser("c@example.com");
        String seller = token("seller@example.com");
        String product = createListing(seller);
        String requestB = requestId(token("b@example.com"), product);
        requestId(token("c@example.com"), product);

        assertThat(reject(seller, requestB).status()).isEqualTo(200);
        assertThat(reject(seller, requestB).status()).isEqualTo(409);        // not pending any more
        assertThat(notifications(b, "REQUEST_REJECTED")).isEqualTo(1);
        assertThat(allNotifications(c)).isZero();
    }

    @Test
    void markSoldUpdatesEverythingTogether() {
        User seller = createUser("seller@example.com");
        User b = createUser("b@example.com");
        User c = createUser("c@example.com");
        String sellerToken = token("seller@example.com");
        String tokenB = token("b@example.com");
        String tokenC = token("c@example.com");

        String product = createListing(sellerToken);
        String requestB = requestId(tokenB, product);
        String requestC = requestId(tokenC, product);
        select(sellerToken, requestB);

        assertThat(markSold(sellerToken, product, requestC).status()).isEqualTo(409);  // C is not selected
        assertThat(markSold(tokenB, product, requestB).status()).isEqualTo(403);       // only the owner
        assertThat(productStatus(product)).isEqualTo("AVAILABLE");

        ApiResult sold = markSold(sellerToken, product, requestB);
        assertThat(sold.status()).isEqualTo(200);
        assertThat(sold.str("data.status")).isEqualTo("COMPLETED");

        assertThat(productStatus(product)).isEqualTo("SOLD");
        String buyerOnRecord = jdbc.queryForObject(
                "SELECT sold_to_user_id::text FROM products WHERE id = ?", String.class, UUID.fromString(product));
        assertThat(buyerOnRecord).isEqualTo(b.getId().toString());               // derived, never client-sent
        assertThat(requestStatus(requestB)).isEqualTo("COMPLETED");
        assertThat(requestStatus(requestC)).isEqualTo("CLOSED_SOLD");
        assertThat(conversationStatusFor(requestB)).isEqualTo("READ_ONLY");

        assertThat(notifications(c, "PRODUCT_SOLD")).isEqualTo(1);               // other applicants only
        assertThat(notifications(b, "PRODUCT_SOLD")).isZero();
        assertThat(notifications(seller, "PRODUCT_SOLD")).isZero();

        // Afterwards: no new requests, no second sale, still visible but not browsable
        assertThat(requestToBuy(tokenC, product).status()).isEqualTo(409);
        assertThat(markSold(sellerToken, product, requestB).status()).isEqualTo(409);
        assertThat(api.get("/products/" + product, null).str("data.status")).isEqualTo("SOLD");
        assertThat(api.get("/products", null).str("data.totalElements")).isEqualTo("0");
    }

    @Test
    void removingAListingClosesItsRequests() {
        User b = createUser("b@example.com");
        User c = createUser("c@example.com");
        createUser("seller@example.com");
        String seller = token("seller@example.com");
        String tokenB = token("b@example.com");
        String tokenC = token("c@example.com");

        String product = createListing(seller);
        String requestB = requestId(tokenB, product);
        String requestC = requestId(tokenC, product);
        select(seller, requestB);

        assertThat(api.delete("/products/" + product, null, seller).status()).isEqualTo(200);

        assertThat(productStatus(product)).isEqualTo("REMOVED");
        assertThat(requestStatus(requestB)).isEqualTo("RELEASED");
        assertThat(requestStatus(requestC)).isEqualTo("REJECTED");
        assertThat(conversationStatusFor(requestB)).isEqualTo("READ_ONLY");
        assertThat(notifications(b, "SELECTION_RELEASED")).isEqualTo(1);
        assertThat(notifications(c, "REQUEST_REJECTED")).isEqualTo(1);
        assertThat(api.get("/products/" + product, null).status()).isEqualTo(404);
        assertThat(requestToBuy(tokenC, product).status()).isEqualTo(404);
    }
}