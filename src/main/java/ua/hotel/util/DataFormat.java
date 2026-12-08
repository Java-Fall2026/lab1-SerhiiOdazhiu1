package ua.hotel.util;

import java.nio.file.Path;
import java.util.Locale;

public enum DataFormat {
    JSON(".json"),
    YAML(".yaml", ".yml");

    private final String[] extensions;

    DataFormat(String... extensions) {
        this.extensions = extensions;
    }

    public static DataFormat fromPath(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        for (DataFormat format : values()) {
            for (String ext : format.extensions) {
                if (name.endsWith(ext)) {
                    return format;
                }
            }
        }
        throw new IllegalArgumentException("Unknown file extension: " + file);
    }
}