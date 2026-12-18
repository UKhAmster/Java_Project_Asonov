package org.example;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

public final class TestFixtures {

    private TestFixtures() {
    }

    public static String json(String name) {
        try (InputStream input = TestFixtures.class.getResourceAsStream("/json/" + name)) {
            if (input == null) {
                throw new IllegalArgumentException("Нет фикстуры " + name);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
