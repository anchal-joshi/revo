package com.revo.support;

import com.revo.user.entity.User;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

public abstract class MarketplaceTestBase extends IntegrationTestBase {

    // ---------- Workflow helpers (all go through the real API) ----------

    protected String createListing(String token) {
        return createListing(token, "BUYER_PICKUP");
    }

    protected String createListing(String token, String deliveryOption) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "Test item");
        body.put("description", "Good condition");
        body.put("categoryId", categoryRepository.findAll().get(0).getId().toString());
        body.put("price", 850);
        body.put("condition", "GOOD");
        body.put("district", "Kathmandu");
        body.put("municipality", "Kathmandu Metropolitan City");
        body.put("deliveryOption", deliveryOption);
        ApiResult result = api.post("/products", body, token);
        assertThat(result.status()).as("create listing").isEqualTo(201);
        return result.str("data.id");
    }

    protected ApiResult requestToBuy(String token, String productId) {
        return api.post("/products/" + productId + "/purchase-requests", null, token);
    }

    protected String requestId(String token, String productId) {
        ApiResult result = requestToBuy(token, productId);
        assertThat(result.status()).as("create purchase request").isEqualTo(201);
        return result.str("data.id");
    }

    protected ApiResult select(String token, String requestId) {
        return api.patch("/purchase-requests/" + requestId + "/select", Map.of("confirmation", true), token);
    }

    protected ApiResult reject(String token, String requestId) {
        return api.patch("/purchase-requests/" + requestId + "/reject", null, token);
    }

    protected ApiResult release(String token, String requestId) {
        return api.patch("/purchase-requests/" + requestId + "/release", null, token);
    }

    protected ApiResult cancel(String token, String requestId) {
        return api.patch("/purchase-requests/" + requestId + "/cancel", null, token);
    }

    protected ApiResult markSold(String token, String productId, String requestId) {
        return api.post("/products/" + productId + "/mark-sold",
                Map.of("purchaseRequestId", requestId, "confirmation", true), token);
    }

    /** Listing, request, selection and sale, all through the API. Returns the product id. */
    protected String completeSale(String sellerToken, String buyerToken) {
        String product = createListing(sellerToken);
        String request = requestId(buyerToken, product);
        assertThat(select(sellerToken, request).status()).isEqualTo(200);
        assertThat(markSold(sellerToken, product, request).status()).isEqualTo(200);
        return product;
    }

    protected Map<String, Object> registrationBody(String email) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("fullName", "Test Person");
        body.put("email", email);
        body.put("password", PASSWORD);
        body.put("phone", "+9779812345678");
        body.put("district", "Kathmandu");
        body.put("municipality", "Kathmandu Metropolitan City");
        body.put("interestCategoryIds", List.of(categoryRepository.findAll().get(0).getId().toString()));
        body.put("customInterests", List.of("Study lamps"));
        return body;
    }

    // ---------- Database lookups ----------

    protected int countOf(String sql, Object... args) {
        Integer value = jdbc.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }

    protected int notifications(User user, String type) {
        return countOf("SELECT count(*) FROM notifications WHERE user_id = ? AND type = ?", user.getId(), type);
    }

    protected int allNotifications(User user) {
        return countOf("SELECT count(*) FROM notifications WHERE user_id = ?", user.getId());
    }

    protected String requestStatus(String requestId) {
        return jdbc.queryForObject("SELECT status FROM purchase_requests WHERE id = ?",
                String.class, UUID.fromString(requestId));
    }

    protected String productStatus(String productId) {
        return jdbc.queryForObject("SELECT status FROM products WHERE id = ?",
                String.class, UUID.fromString(productId));
    }

    protected String conversationStatusFor(String requestId) {
        return jdbc.queryForObject("SELECT status FROM conversations WHERE purchase_request_id = ?",
                String.class, UUID.fromString(requestId));
    }

    // ---------- Concurrency ----------

    /** Runs every task at the same moment and returns their results in order. */
    protected <T> List<T> runConcurrently(List<Callable<T>> tasks) {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch ready = new CountDownLatch(tasks.size());
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return task.call();
                }));
            }
            ready.await();
            go.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        } catch (Exception e) {
            throw new IllegalStateException("Concurrent run failed", e);
        } finally {
            pool.shutdownNow();
        }
    }
}