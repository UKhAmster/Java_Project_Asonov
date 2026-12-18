package org.example.client;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import org.example.config.AppConfig;
import org.example.dto.ApiError;
import org.example.dto.VkResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Type;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * HTTP-клиент VK API: {@code GET {base}/{method}?{params}&access_token=...&v=...}.
 * Соблюдает лимит частоты, повторяет временные ошибки, логирует запросы и ошибки VK.
 */
public class VkApiClient {

    private static final Logger log = LoggerFactory.getLogger(VkApiClient.class);

    private static final Pattern TOKEN_IN_URL = Pattern.compile("access_token=[^&]*");

    private final HttpClient httpClient;
    private final Gson gson;
    private final RequestThrottler throttler;
    private final String baseUrl;
    private final String accessToken;
    private final String apiVersion;
    private final int maxRetries;
    private final Duration retryBaseDelay;
    private final Duration requestTimeout;

    public VkApiClient(AppConfig config) {
        this(HttpClient.newBuilder().connectTimeout(config.requestTimeout()).build(), config);
    }

    public VkApiClient(HttpClient httpClient, AppConfig config) {
        this.httpClient = httpClient;
        this.gson = new Gson();
        this.throttler = new RequestThrottler(config.requestDelay());
        this.baseUrl = config.baseUrl();
        this.accessToken = config.token();
        this.apiVersion = config.apiVersion();
        this.maxRetries = config.maxRetries();
        // Первая пауза перед повтором, дальше удваивается. Не меньше 1 с
        this.retryBaseDelay = config.requestDelay().compareTo(Duration.ofSeconds(1)) > 0
                ? config.requestDelay() : Duration.ofSeconds(1);
        this.requestTimeout = config.requestTimeout();
    }

    /**
     * Вызывает метод и возвращает поле {@code response}. access_token и v добавляются сами.
     *
     * @throws VkApiException    VK вернул ошибку
     * @throws VkClientException сеть, HTTP-статус или JSON
     */
    public <T> T call(String method, Map<String, ?> params, Type payloadType) {
        URI uri = buildUri(method, params);
        Type envelopeType = TypeToken.getParameterized(VkResponse.class, payloadType).getType();

        for (int attempt = 0; ; attempt++) {
            try {
                String body = executeGet(uri);
                VkResponse<T> envelope = gson.fromJson(body, envelopeType);
                if (envelope == null) {
                    throw new VkClientException("Пустой ответ от " + method);
                }
                if (envelope.error() != null) {
                    throw toApiException(method, envelope.error());
                }
                return envelope.response();
            } catch (VkApiException e) {
                if (!e.isTransient() || attempt >= maxRetries) {
                    throw e;
                }
                waitBeforeRetry(method, attempt, e.getMessage());
            } catch (RetryableHttpException | IOException e) {
                if (attempt >= maxRetries) {
                    throw new VkClientException("Запрос " + method + " не удался после "
                            + (attempt + 1) + " попыток: " + e.getMessage(), e);
                }
                waitBeforeRetry(method, attempt, e.getMessage());
            } catch (JsonParseException e) {
                log.error("Не удалось разобрать ответ {}: {}", method, e.getMessage());
                throw new VkClientException("Некорректный JSON в ответе " + method, e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new VkClientException("Запрос " + method + " прерван", e);
            }
        }
    }

    private String executeGet(URI uri) throws IOException, InterruptedException, RetryableHttpException {
        throttler.awaitTurn();

        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(requestTimeout)
                .GET()
                .build();

        long startNanos = System.nanoTime();
        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            log.error("GET {} failed after {}ms: {}", maskToken(uri), elapsedMillis(startNanos), e.toString());
            throw e;
        }
        long elapsedMs = elapsedMillis(startNanos);
        String body = response.body() == null ? "" : response.body();

        log.info("GET {} -> HTTP {} ({}ms, {} chars)", maskToken(uri), response.statusCode(), elapsedMs, body.length());

        int status = response.statusCode();
        if (status >= 500 || status == 429) {
            throw new RetryableHttpException("HTTP " + status);
        }
        if (status != 200) {
            throw new VkClientException("Неожиданный HTTP статус " + status + " для " + maskToken(uri));
        }
        return body;
    }

    private VkApiException toApiException(String method, ApiError error) {
        log.error("VK API Error [{}]: {} (method {})", error.errorCode(), error.errorMsg(), method);
        return new VkApiException(method, error.errorCode(), error.errorMsg());
    }

    private void waitBeforeRetry(String method, int attempt, String reason) {
        Duration delay = retryBaseDelay.multipliedBy(1L << attempt);
        log.warn("Повтор {} через {}ms (попытка {}/{}): {}",
                method, delay.toMillis(), attempt + 2, maxRetries + 1, reason);
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new VkClientException("Ожидание повтора " + method + " прервано", e);
        }
    }

    URI buildUri(String method, Map<String, ?> params) {
        Map<String, Object> allParams = new LinkedHashMap<>(params);
        allParams.put("access_token", accessToken);
        allParams.put("v", apiVersion);

        String query = allParams.entrySet().stream()
                .filter(entry -> entry.getValue() != null)
                .map(entry -> encode(entry.getKey()) + "=" + encode(String.valueOf(entry.getValue())))
                .collect(Collectors.joining("&"));
        return URI.create(baseUrl + method + "?" + query);
    }

    static String maskToken(URI uri) {
        return TOKEN_IN_URL.matcher(uri.toString()).replaceAll("access_token=***");
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static long elapsedMillis(long startNanos) {
        return Duration.ofNanos(System.nanoTime() - startNanos).toMillis();
    }

    /** HTTP 5xx или 429: можно повторить. */
    private static final class RetryableHttpException extends Exception {
        RetryableHttpException(String message) {
            super(message);
        }
    }
}
