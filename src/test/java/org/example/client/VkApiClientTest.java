package org.example.client;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.example.config.AppConfig;
import org.example.dto.FriendsResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import static org.example.TestFixtures.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Клиент против локального HttpServer. */
class VkApiClientTest {

    private HttpServer server;
    private final Deque<StubResponse> responses = new ArrayDeque<>();
    private final List<URI> requests = new ArrayList<>();

    private record StubResponse(int status, String body) {
    }

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/method/", this::handle);
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        requests.add(exchange.getRequestURI());
        StubResponse stub = responses.isEmpty() ? new StubResponse(500, "") : responses.poll();
        byte[] body = stub.body().getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(stub.status(), body.length == 0 ? -1 : body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }

    private VkApiClient client(int maxRetries) {
        Properties properties = new Properties();
        properties.setProperty("vk.api.token", "secret-token");
        properties.setProperty("vk.api.version", "5.199");
        properties.setProperty("vk.api.base-url", "http://127.0.0.1:" + server.getAddress().getPort() + "/method");
        properties.setProperty("vk.api.request-delay-ms", "0");
        properties.setProperty("vk.api.max-retries", String.valueOf(maxRetries));
        return new VkApiClient(AppConfig.of(properties));
    }

    @Test
    void sendsParametersTokenAndVersionAndParsesResponse() {
        responses.add(new StubResponse(200, json("friends.json")));
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("user_id", 1);
        params.put("fields", "city");

        FriendsResponse response = client(0).call("friends.get", params, FriendsResponse.class);

        assertEquals(3, response.count());
        URI request = requests.getFirst();
        assertEquals("/method/friends.get", request.getPath());
        assertEquals("user_id=1&fields=city&access_token=secret-token&v=5.199", request.getQuery());
    }

    @Test
    void encodesParameterValues() {
        URI uri = client(0).buildUri("users.search", Map.of("q", "Ростов на Дону&x=1"));

        assertTrue(uri.getRawQuery().startsWith("q=%D0%A0"), uri.toString());
        assertFalse(uri.getRawQuery().contains("&x=1"));
    }

    @Test
    void skipsNullParameters() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("sex", null);
        params.put("city", 119);

        URI uri = client(0).buildUri("users.search", params);

        assertTrue(uri.getQuery().startsWith("city=119&"), uri.toString());
    }

    @Test
    void throwsApiExceptionWithVkErrorCode() {
        responses.add(new StubResponse(200, json("error.json")));

        VkApiException error = assertThrows(VkApiException.class,
                () -> client(3).call("friends.get", Map.of(), FriendsResponse.class));

        assertEquals(VkApiException.AUTHORIZATION_FAILED, error.errorCode());
        assertEquals(1, requests.size(), "ошибку авторизации не повторяем");
    }

    @Test
    void retriesTooManyRequestsError() {
        responses.add(new StubResponse(200, "{\"error\":{\"error_code\":6,\"error_msg\":\"Too many requests per second\"}}"));
        responses.add(new StubResponse(200, json("friends.json")));

        FriendsResponse response = client(1).call("friends.get", Map.of(), FriendsResponse.class);

        assertEquals(3, response.count());
        assertEquals(2, requests.size());
    }

    @Test
    void failsAfterRetriesOnServerError() {
        VkClientException error = assertThrows(VkClientException.class,
                () -> client(1).call("friends.get", Map.of(), FriendsResponse.class));

        assertFalse(error instanceof VkApiException);
        assertEquals(2, requests.size());
    }

    @Test
    void failsOnInvalidJson() {
        responses.add(new StubResponse(200, "<html>not json</html>"));

        assertThrows(VkClientException.class, () -> client(0).call("friends.get", Map.of(), FriendsResponse.class));
    }

    @Test
    void masksTokenForLogs() {
        URI uri = URI.create("https://api.vk.com/method/users.get?user_ids=1&access_token=abc123&v=5.199");

        assertEquals("https://api.vk.com/method/users.get?user_ids=1&access_token=***&v=5.199",
                VkApiClient.maskToken(uri));
    }
}
