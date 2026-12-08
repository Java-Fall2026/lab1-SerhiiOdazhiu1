package ua.hotel.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GenericRepository<T> {

    private static final Logger log = LoggerFactory.getLogger(GenericRepository.class);

    private final String name;
    private final IdentityExtractor<T> extractor;
    private final Map<String, T> items = new LinkedHashMap<>();

    public GenericRepository(String name, IdentityExtractor<T> extractor) {
        this.name = name;
        this.extractor = extractor;
    }

    public void add(T item) {
        String id = checkedIdentity(item);
        synchronized (items) {
            if (items.containsKey(id)) {
                log.warn("Duplicate rejected in {}: {}", name, id);
                throw new DuplicateIdentityException(name, id);
            }
            items.put(id, item);
        }
        log.info("Added to {}: {}", name, id);
    }

    public boolean addIfAbsent(T item) {
        String id = checkedIdentity(item);
        synchronized (items) {
            if (items.containsKey(id)) {
                log.warn("Duplicate ignored in {}: {}", name, id);
                return false;
            }
            items.put(id, item);
        }
        log.info("Added to {}: {}", name, id);
        return true;
    }

    public boolean replace(T item) {
        String id = checkedIdentity(item);
        synchronized (items) {
            if (!items.containsKey(id)) {
                return false;
            }
            items.put(id, item);
            return true;
        }
    }

    public void addAll(Collection<? extends T> newItems) {
        for (T item : newItems) {
            add(item);
        }
    }

    public List<T> findAllSorted(Comparator<T> comparator) {
        List<T> result = findAll().stream()
                .sorted(comparator)
                .toList();
        log.info("Sorted {} by custom comparator: {} items", name, result.size());
        return result;
    }

    public List<T> findAllSortedByIdentity(SortOrder order) {
        Comparator<String> byKey = Comparator.naturalOrder();
        if (order == SortOrder.DESC) {
            byKey = byKey.reversed();
        }
        List<T> result;
        synchronized (items) {
            result = items.entrySet().stream()
                    .sorted(Map.Entry.comparingByKey(byKey))
                    .map(Map.Entry::getValue)
                    .toList();
        }
        log.info("Sorted {} by identity {}: {} items", name, order, result.size());
        return result;
    }

    public boolean removeByIdentity(String identity) {
        boolean removed;
        synchronized (items) {
            removed = items.remove(identity) != null;
        }
        if (removed) {
            log.info("Removed from {}: {}", name, identity);
        } else {
            log.warn("Not found for removal in {}: {}", name, identity);
        }
        return removed;
    }

    public Optional<T> findByIdentity(String identity) {
        Optional<T> found;
        synchronized (items) {
            found = Optional.ofNullable(items.get(identity));
        }
        if (found.isEmpty()) {
            log.warn("Not found in {}: {}", name, identity);
        }
        return found;
    }

    public List<T> findAll() {
        synchronized (items) {
            return new ArrayList<>(items.values());
        }
    }

    public Stream<T> stream() {
        return findAll().stream();
    }

    public int size() {
        synchronized (items) {
            return items.size();
        }
    }

    protected void logSearch(String criterion, int found) {
        if (found == 0) {
            log.warn("Search in {} by {}: nothing found", name, criterion);
        } else {
            log.info("Search in {} by {}: found {}", name, criterion, found);
        }
    }

    public String identityOf(T item) {
        return checkedIdentity(item);
    }

    private String checkedIdentity(T item) {
        if (item == null) {
            log.error("Null item rejected in {}", name);
            throw new IllegalArgumentException("Item must not be null in " + name);
        }
        String id = extractor.identityOf(item);
        if (id == null || id.isBlank()) {
            log.error("Blank identity rejected in {}", name);
            throw new IllegalArgumentException("Identity must not be blank in " + name);
        }
        return id;
    }
}