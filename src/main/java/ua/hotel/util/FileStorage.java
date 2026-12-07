package ua.hotel.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

public class FileStorage<T> {

    private final Class<T> type;
    private final ObjectMapper jsonMapper = configure(new ObjectMapper());
    private final ObjectMapper yamlMapper = configure(new ObjectMapper(new YAMLFactory()));

    public FileStorage(Class<T> type) {
        this.type = Objects.requireNonNull(type, "type must not be null");
    }

    public List<T> load(Path file) throws IOException {
        ObjectMapper mapper = mapperFor(file);
        return mapper.readValue(file.toFile(),
                mapper.getTypeFactory().constructCollectionType(List.class, type));
    }

    public void save(Path file, List<T> items) throws IOException {
        mapperFor(file).writeValue(file.toFile(), items);
    }

    private ObjectMapper mapperFor(Path file) {
        return switch (DataFormat.fromPath(file)) {
            case JSON -> jsonMapper;
            case YAML -> yamlMapper;
        };
    }

    private static ObjectMapper configure(ObjectMapper mapper) {
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.enable(SerializationFeature.INDENT_OUTPUT);
        return mapper;
    }
}