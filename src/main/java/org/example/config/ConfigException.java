package org.example.config;

/** Ошибка конфигурации: файла нет, параметр не задан или задан некорректно. */
public class ConfigException extends RuntimeException {

    public ConfigException(String message) {
        super(message);
    }

    public ConfigException(String message, Throwable cause) {
        super(message, cause);
    }
}
