package org.example.service;

/** Обратный вызов для долгих операций: сколько сделано из скольких. */
@FunctionalInterface
public interface ProgressListener {

    ProgressListener NONE = (done, total) -> { };

    void onProgress(int done, int total);
}
