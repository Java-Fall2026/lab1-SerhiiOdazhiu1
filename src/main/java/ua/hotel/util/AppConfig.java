package ua.hotel.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Properties;

public class AppConfig {

    private final Properties props = new Properties();

    public AppConfig(String resourceName) throws IOException {
        try (InputStream in = AppConfig.class.getClassLoader().getResourceAsStream(resourceName)) {
            if (in == null) {
                throw new IOException("Config resource not found: " + resourceName);
            }
            props.load(in);
        }
    }

    public Path path(String key) {
        String value = props.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing property key: " + key);
        }
        return Path.of(value.trim());
    }
}