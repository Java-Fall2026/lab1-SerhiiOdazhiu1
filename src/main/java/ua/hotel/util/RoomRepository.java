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
        return findAllSorted(Comparator.comparingDouble(Room::getPricePerNight), "price");
    }

    public List<Room> sortedByTypeThenPriceDesc() {
        return findAllSorted(
                Comparator.comparing(Room::getRoomType)
                        .thenComparing(Comparator.comparingDouble(Room::getPricePerNight).reversed()),
                "type, then price desc");
    }

    public List<Room> findByTypeContaining(String fragment) {
        String needle = fragment.toUpperCase();
        List<Room> result = stream()
                .filter(r -> r.getRoomType().name().contains(needle))
                .sorted()
                .toList();
        logSearch("type contains " + fragment, result.size());
        return result;
    }

    public List<Room> findByPriceBetween(double min, double max) {
        List<Room> result = stream()
                .filter(r -> r.getPricePerNight() >= min && r.getPricePerNight() <= max)
                .sorted()
                .toList();
        logSearch("price between " + min + " and " + max, result.size());
        return result;
    }

    public List<Room> findByTypeAndMaxPrice(RoomType type, double maxPrice) {
        List<Room> result = stream()
                .filter(r -> r.getRoomType() == type)
                .filter(r -> r.getPricePerNight() <= maxPrice)
                .sorted()
                .toList();
        logSearch("type " + type + " and price <= " + maxPrice, result.size());
        return result;
    }

    public Optional<Room> findFirstByType(RoomType type) {
        Optional<Room> result = stream()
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
        Map<RoomType, List<Room>> result = stream()
                .collect(Collectors.groupingBy(Room::getRoomType));
        log.info("Grouped rooms by type: {} groups", result.size());
        return result;
    }

    public Map<RoomType, Long> countByType() {
        Map<RoomType, Long> result = stream()
                .collect(Collectors.groupingBy(Room::getRoomType, Collectors.counting()));
        log.info("Counted rooms by type: {} groups", result.size());
        return result;
    }

    public double totalPricePerNight() {
        double total = stream()
                .mapToDouble(Room::getPricePerNight)
                .sum();
        log.info("Total price per night of {} rooms: {}", size(), total);
        return total;
    }

    public List<Room> cheapestRooms(int count) {
        List<Room> result = stream()
                .sorted(Comparator.comparingDouble(Room::getPricePerNight))
                .limit(count)
                .toList();
        log.info("Cheapest {} rooms: {} found", count, result.size());
        return result;
    }

    public List<RoomType> distinctTypes() {
        List<RoomType> result = stream()
                .map(Room::getRoomType)
                .distinct()
                .toList();
        log.info("Distinct room types: {}", result.size());
        return result;
    }
}