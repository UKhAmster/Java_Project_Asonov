package org.example.stats.model;

public record PostSummary(long id, String textPreview, int likes, int reposts, int comments, int activity) {
}
