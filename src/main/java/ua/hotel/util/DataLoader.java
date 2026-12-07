package ua.hotel.util;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class DataLoader<T> {

    private static final Logger log = LoggerFactory.getLogger(DataLoader.class);

    private final FileStorage<T> storage;
    private final Validator validator;
    private final GenericRepository<T> repository;

    public DataLoader(FileStorage<T> storage, Validator validator, GenericRepository<T> repository) {
        this.storage = storage;
        this.validator = validator;
        this.repository = repository;
    }

    public LoadResult load(Path file) {
        List<String> rejected = new ArrayList<>();
        List<T> items;
        try {
            items = storage.load(file);
        } catch (IOException | RuntimeException e) {
            log.error("Cannot read file {}: {}", file, e.getMessage(), e);
            rejected.add(file + ": " + e.getMessage());
            return new LoadResult(0, 0, rejected);
        }

        int added = 0;
        for (int i = 0; i < items.size(); i++) {
            T item = items.get(i);
            int lineNo = i + 1;
            Set<ConstraintViolation<T>> violations = validator.validate(item);
            if (!violations.isEmpty()) {
                String details = violations.stream()
                        .map(v -> v.getPropertyPath() + " " + v.getMessage())
                        .collect(Collectors.joining("; "));
                String msg = file.getFileName() + " record " + lineNo + ": " + details;
                rejected.add(msg);
                log.warn("Rejected: {}", msg);
                continue;
            }
            try {
                repository.add(item);
                added++;
            } catch (DuplicateIdentityException e) {
                String msg = file.getFileName() + " record " + lineNo + ": duplicate identity";
                rejected.add(msg);
                log.warn("Rejected: {}", msg);
            }
        }

        log.info("File {}: read {}, added {}, rejected {}", file.getFileName(),
                items.size(), added, rejected.size());
        return new LoadResult(items.size(), added, rejected);
    }
}