package com.revo.support;

import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

public final class ApiClient {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .build();
    private final String baseUrl;

    public ApiClient(int port) {
        this.baseUrl = "http://localhost:" + port + "/api/v1";
    }

    public ApiResult get(String path, String token) {
        return send("GET", path, null, token, null);
    }

    public ApiResult post(String path, Object body, String token) {
        return send("POST", path, body, token, null);
    }

    public ApiResult put(String path, Object body, String token) {
        return send("PUT", path, body, token, null);
    }

    public ApiResult patch(String path, Object body, String token) {
        return send("PATCH", path, body, token, null);
    }

    public ApiResult delete(String path, Object body, String token) {
        return send("DELETE", path, body, token, null);
    }

    /** A call that carries the refresh cookie, like a browser would. */
    public ApiResult postWithCookie(String path, String cookie, String token) {
        return send("POST", path, null, token, cookie);
    }

    public ApiResult send(String method, String path, Object body, String token, String cookie) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path));
            if (token != null) {
                builder.header("Authorization", "Bearer " + token);
            }
            if (cookie != null) {
                builder.header("Cookie", cookie);
            }
            HttpRequest.BodyPublisher publisher = HttpRequest.BodyPublishers.noBody();
            if (body != null) {
                builder.header("Content-Type", "application/json");
                publisher = HttpRequest.BodyPublishers.ofString(MAPPER.writeValueAsString(body));
            }
            HttpResponse<String> response =
                    http.send(builder.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
            return new ApiResult(response.statusCode(), response.body(), response.headers());
        } catch (IOException e) {
            throw new IllegalStateException("Request failed: " + method + " " + path, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Request interrupted", e);
        }
    }
}