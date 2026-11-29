package ua.hotel.util;

import ua.hotel.model.Room;
import ua.hotel.model.RoomType;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;


public class RoomRepository extends GenericRepository<Room> {

    public RoomRepository() {
        super("rooms", Room::identity);
    }
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(RoomRepository.class);

    public List<Room> sortedByPrice() {
        List<Room> result = findAllSorted(Comparator.comparingDouble(Room::getPricePerNight));
        return result;
    }

    public List<Room> sortedByTypeThenPriceDesc() {
        return findAllSorted(
                Comparator.comparing(Room::getRoomType)
                        .thenComparing(Comparator.comparingDouble(Room::getPricePerNight).reversed()));
    }

    public List<Room> findByTypeContaining(String fragment) {
        String needle = fragment.toUpperCase();
        List<Room> result = findAll().stream()
                .filter(r -> r.getRoomType().name().contains(needle))
                .sorted()
                .toList();
        logSearch("type contains " + fragment, result.size());
        return result;
    }

    public List<Room> findByPriceBetween(double min, double max) {
        List<Room> result = findAll().stream()
                .filter(r -> r.getPricePerNight() >= min && r.getPricePerNight() <= max)
                .sorted()
                .toList();
        logSearch("price between " + min + " and " + max, result.size());
        return result;
    }

    public List<Room> findByTypeAndMaxPrice(RoomType type, double maxPrice) {
        List<Room> result = findAll().stream()
                .filter(r -> r.getRoomType() == type)
                .filter(r -> r.getPricePerNight() <= maxPrice)
                .sorted()
                .toList();
        logSearch("type " + type + " and price <= " + maxPrice, result.size());
        return result;
    }

    public Optional<Room> findFirstByType(RoomType type) {
        Optional<Room> result = findAll().stream()
                .filter(r -> r.getRoomType() == type)
                .findFirst();
        if (result.isEmpty()) {
            log.warn("Search in rooms by first of type {}: nothing found", type);
        } else {
            log.info("Search in rooms by first of type {}: found", type);
        }
        return result;
    }

    public Map<RoomType, List<Room>> groupByType() {
        return findAll().stream()
                .collect(Collectors.groupingBy(Room::getRoomType));
    }

    public Map<RoomType, Long> countByType() {
        return findAll().stream()
                .collect(Collectors.groupingBy(Room::getRoomType, Collectors.counting()));
    }

    public double totalPricePerNight() {
        return findAll().stream()
                .mapToDouble(Room::getPricePerNight)
                .sum();
    }
}