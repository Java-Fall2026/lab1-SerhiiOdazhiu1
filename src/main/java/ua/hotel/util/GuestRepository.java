package ua.hotel.util;

import ua.hotel.model.Guest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public class GuestRepository extends GenericRepository<Guest> {

    private static final Logger log = LoggerFactory.getLogger(GuestRepository.class);

    public GuestRepository() {
        super("guests", Guest::passportNumber);
    }

    public List<Guest> sortedByLastNameThenFirstName() {
        return findAllSorted(
                Comparator.comparing(Guest::lastName)
                        .thenComparing(Guest::firstName));
    }

    public List<Guest> sortedByBirthDateNullsLast() {
        return findAllSorted(
                Comparator.comparing(Guest::birthDate,
                        Comparator.nullsLast(Comparator.naturalOrder())));
    }

    public List<Guest> findByLastNameContaining(String fragment) {
        String needle = fragment.toLowerCase();
        List<Guest> result = findAll().stream()
                .filter(g -> g.lastName().toLowerCase().contains(needle))
                .sorted(Comparator.comparing(Guest::lastName))
                .toList();
        logSearch("last name contains " + fragment, result.size());
        return result;
    }

    public List<Guest> findByBirthDateBetween(LocalDate from, LocalDate to) {
        List<Guest> result = findAll().stream()
                .filter(g -> !g.birthDate().isBefore(from) && !g.birthDate().isAfter(to))
                .sorted()
                .toList();
        logSearch("birth date between " + from + " and " + to, result.size());
        return result;
    }

    public List<Guest> findByLastNameAndBornAfter(String fragment, LocalDate after) {
        String needle = fragment.toLowerCase();
        List<Guest> result = findAll().stream()
                .filter(g -> g.lastName().toLowerCase().contains(needle))
                .filter(g -> g.birthDate().isAfter(after))
                .sorted()
                .toList();
        logSearch("last name contains " + fragment + " and born after " + after, result.size());
        return result;
    }

    public Optional<Guest> findFirstByPassport(String passportNumber) {
        Optional<Guest> result = findAll().stream()
                .filter(g -> g.passportNumber().equals(passportNumber))
                .findFirst();
        if (result.isEmpty()) {
            log.warn("Search in guests by passport {}: nothing found", passportNumber);
        } else {
            log.info("Search in guests by passport {}: found", passportNumber);
        }
        return result;
    }

    public Map<String, List<Guest>> groupByLastName() {
        return findAll().stream()
                .collect(Collectors.groupingBy(Guest::lastName));
    }

    public Map<String, Long> countByLastName() {
        return findAll().stream()
                .collect(Collectors.groupingBy(Guest::lastName, Collectors.counting()));
    }

    public Optional<LocalDate> oldestBirthDate() {
        return findAll().stream()
                .map(Guest::birthDate)
                .min(Comparator.naturalOrder());
    }
}