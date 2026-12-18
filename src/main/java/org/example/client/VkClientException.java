package org.example.client;

/** Запрос к VK не удался: сетевая ошибка, неожиданный HTTP-статус или некорректный JSON. */
public class VkClientException extends RuntimeException {

    public VkClientException(String message) {
        super(message);
    }

    public VkClientException(String message, Throwable cause) {
        super(message, cause);
    }
}
