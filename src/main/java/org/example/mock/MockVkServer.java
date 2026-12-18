package org.example.mock;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.example.config.AppConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Локальная заглушка {@code api.vk.com/method/} с синтетическими данными.
 * Отдельный запуск: {@code java -cp target/vk-api-client.jar org.example.mock.MockVkServer 8080}.
 */
public final class MockVkServer implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(MockVkServer.class);
    private static final int RATE_LIMIT_PER_SECOND = 3;

    private final HttpServer server;
    private final MockVkMethods methods;
    private final Gson gson = new GsonBuilder().disableHtmlEscaping().create();
    private final boolean emulateRateLimit;
    private final int latencyMs;
    private final Deque<Long> recentRequests = new ArrayDeque<>();

    private MockVkServer(HttpServer server, VkWorld world, boolean emulateRateLimit, int latencyMs) {
        this.server = server;
        this.methods = new MockVkMethods(world);
        this.emulateRateLimit = emulateRateLimit;
        this.latencyMs = latencyMs;
    }

    /** При port = 0 займёт любой свободный. */
    public static MockVkServer start(int port, AppConfig config) throws IOException {
        long startNanos = System.nanoTime();
        // Без nodelay каждый ответ задерживается на ~40 мс
        System.setProperty("sun.net.httpserver.nodelay", "true");
        VkWorld world = new VkWorld(config.mockSeed(), config.mockPopulation(),
                config.searchCityId(), config.searchCityName());
        HttpServer httpServer = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        MockVkServer mock = new MockVkServer(httpServer, world, config.mockEmulateRateLimit(), config.mockLatencyMs());
        httpServer.createContext("/method/", mock::handle);
        httpServer.setExecutor(Executors.newFixedThreadPool(4));
        httpServer.start();
        log.info("Заглушка VK API запущена на {} (seed={}, жителей={}, {}ms)", mock.baseUrl(),
                config.mockSeed(), config.mockPopulation(), (System.nanoTime() - startNanos) / 1_000_000);
        return mock;
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/method/";
    }

    @Override
    public void close() {
        server.stop(0);
        if (server.getExecutor() instanceof java.util.concurrent.ExecutorService executor) {
            executor.shutdownNow();
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        Object body;
        try {
            simulateLatency();
            String method = exchange.getRequestURI().getPath().substring("/method/".length());
            Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());
            checkRequest(params);
            body = Map.of("response", methods.call(method, params));
        } catch (MockVkMethods.MockApiError e) {
            body = Map.of("error", Map.of("error_code", e.code, "error_msg", e.getMessage()));
        } catch (RuntimeException e) {
            log.error("Ошибка в заглушке VK", e);
            body = Map.of("error", Map.of("error_code", 10, "error_msg", "Internal server error: " + e));
        }

        byte[] bytes = gson.toJson(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(200, bytes.length); // VK отдаёт ошибки API с HTTP 200
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private void checkRequest(Map<String, String> params) {
        String token = params.get("access_token");
        if (token == null || token.isBlank()) {
            throw new MockVkMethods.MockApiError(5, "User authorization failed: no access_token passed.");
        }
        if (params.get("v") == null) {
            throw new MockVkMethods.MockApiError(8, "Invalid request: v (version) is required");
        }
        if (emulateRateLimit && !tryAcquire()) {
            throw new MockVkMethods.MockApiError(6, "Too many requests per second");
        }
    }

    /** Не больше 3 запросов за последнюю секунду. */
    private synchronized boolean tryAcquire() {
        long now = System.nanoTime();
        while (!recentRequests.isEmpty() && now - recentRequests.peekFirst() > 1_000_000_000L) {
            recentRequests.pollFirst();
        }
        if (recentRequests.size() >= RATE_LIMIT_PER_SECOND) {
            return false;
        }
        recentRequests.addLast(now);
        return true;
    }

    private void simulateLatency() {
        if (latencyMs <= 0) {
            return;
        }
        try {
            Thread.sleep(latencyMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> params = new HashMap<>();
        if (rawQuery == null) {
            return params;
        }
        for (String pair : rawQuery.split("&")) {
            int separator = pair.indexOf('=');
            String key = separator < 0 ? pair : pair.substring(0, separator);
            String value = separator < 0 ? "" : pair.substring(separator + 1);
            params.put(URLDecoder.decode(key, StandardCharsets.UTF_8), URLDecoder.decode(value, StandardCharsets.UTF_8));
        }
        return params;
    }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        MockVkServer server = start(port, AppConfig.loadOrDefaults());
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));
        System.out.println("Заглушка VK API: " + server.baseUrl());
        System.out.println("Укажите в config.properties: vk.api.base-url=" + server.baseUrl());
        System.out.println("Данные синтетические. Остановка — Ctrl+C.");
    }
}
