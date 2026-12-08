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
        String source = file.getFileName().toString();
        List<RejectedRecord> rejected = new ArrayList<>();
        List<T> items;
        try {
            items = storage.load(file);
        } catch (IOException | RuntimeException e) {
            log.error("Cannot read file {}: {}", file, e.getMessage());
            rejected.add(new RejectedRecord(source, 0, null, "cannot read file: " + e.getMessage()));
            return new LoadResult(0, 0, rejected);
        }

        int added = 0;
        for (int i = 0; i < items.size(); i++) {
            T item = items.get(i);
            int recordNo = i + 1;

            if (item == null) {
                rejected.add(new RejectedRecord(source, recordNo, null, "record is empty"));
                log.warn("Rejected: {} record {}: record is empty", source, recordNo);
                continue;
            }

            Set<ConstraintViolation<T>> violations = validator.validate(item);
            if (!violations.isEmpty()) {
                for (ConstraintViolation<T> v : violations) {
                    String field = v.getPropertyPath().toString();
                    rejected.add(new RejectedRecord(source, recordNo, field, v.getMessage()));
                    log.warn("Rejected: {} record {}: {} {}", source, recordNo, field, v.getMessage());
                }
                continue;
            }

            try {
                repository.add(item);
                added++;
            } catch (DuplicateIdentityException e) {
                rejected.add(new RejectedRecord(source, recordNo, null, "duplicate identity"));
                log.warn("Rejected: {} record {}: duplicate identity", source, recordNo);
            }
        }

        log.info("File {}: read {}, added {}, rejected {}", source,
                items.size(), added, rejected.size());
        return new LoadResult(items.size(), added, rejected);
    }
}