package com.revo.marketplace;

import com.revo.support.ApiResult;
import com.revo.support.MarketplaceTestBase;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;

class MarketplaceConcurrencyTest extends MarketplaceTestBase {

    @Test
    void oneBuyerCannotCreateSeveralActiveRequestsAtOnce() {
        createUser("seller@example.com");
        createUser("buyer@example.com");
        String seller = token("seller@example.com");
        String buyer = token("buyer@example.com");
        String product = createListing(seller);

        List<Callable<ApiResult>> tasks = List.of(
                () -> requestToBuy(buyer, product),
                () -> requestToBuy(buyer, product),
                () -> requestToBuy(buyer, product));
        List<ApiResult> results = runConcurrently(tasks);

        assertThat(results).extracting(ApiResult::status).containsExactlyInAnyOrder(201, 409, 409);
        assertThat(countOf("SELECT count(*) FROM purchase_requests")).isEqualTo(1);
    }

    @Test
    void aSellerCannotSelectTwoApplicantsAtOnce() {
        createUser("seller@example.com");
        createUser("b@example.com");
        createUser("c@example.com");
        String seller = token("seller@example.com");
        String product = createListing(seller);
        String requestB = requestId(token("b@example.com"), product);
        String requestC = requestId(token("c@example.com"), product);

        List<Callable<ApiResult>> tasks = List.of(
                () -> select(seller, requestB),
                () -> select(seller, requestC));
        List<ApiResult> results = runConcurrently(tasks);

        assertThat(results).extracting(ApiResult::status).containsExactlyInAnyOrder(200, 409);
        assertThat(countOf("SELECT count(*) FROM purchase_requests WHERE status = 'SELECTED'")).isEqualTo(1);
        assertThat(countOf("SELECT count(*) FROM conversations")).isEqualTo(1);
    }

    @Test
    void aSaleAndANewRequestNeverLeaveAnOpenRequestOnASoldListing() {
        createUser("seller@example.com");
        createUser("b@example.com");
        createUser("c@example.com");
        createUser("d@example.com");
        String seller = token("seller@example.com");
        String tokenD = token("d@example.com");
        String product = createListing(seller);
        String requestB = requestId(token("b@example.com"), product);
        requestId(token("c@example.com"), product);
        select(seller, requestB);

        List<Callable<ApiResult>> tasks = List.of(
                () -> markSold(seller, product, requestB),
                () -> requestToBuy(tokenD, product));
        List<ApiResult> results = runConcurrently(tasks);

        assertThat(results.get(0).status()).isEqualTo(200);
        // D's request either arrived first (then it was closed by the sale) or was refused
        assertThat(results.get(1).status()).isIn(201, 409);
        assertThat(productStatus(product)).isEqualTo("SOLD");
        assertThat(countOf("SELECT count(*) FROM purchase_requests "
                + "WHERE status IN ('PENDING', 'SELECTED')")).isZero();
    }
}