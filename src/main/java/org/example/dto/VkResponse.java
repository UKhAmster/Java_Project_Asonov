package org.example.dto;

/** Любой ответ VK: либо response, либо error. */
public record VkResponse<T>(T response, ApiError error) {
}
