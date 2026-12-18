package org.example.stats.model;

/** Среднее число друзей у первых sampleSize друзей. counted: у скольких удалось его узнать. */
public record SampleAverage(int sampleSize, int counted, double average) {
}
