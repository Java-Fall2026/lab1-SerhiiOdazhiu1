package ua.hotel.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.hotel.model.Guest;
import ua.hotel.model.Room;
import ua.hotel.model.RoomType;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainRepositoryTest {

    private RoomRepository roomsWith(Room... rooms) {
        RoomRepository repo = new RoomRepository();
        for (Room r : rooms) {
            repo.add(r);
        }
        return repo;
    }

    private GuestRepository guestsWith(Guest... guests) {
        GuestRepository repo = new GuestRepository();
        for (Guest g : guests) {
            repo.add(g);
        }
        return repo;
    }

    @Test
    @DisplayName("natural order: Collections.sort orders rooms by room number")
    void naturalOrderSortsByRoomNumber() {
        List<Room> list = new ArrayList<>(List.of(
                new Room(103, RoomType.SINGLE, 100.0),
                new Room(101, RoomType.SINGLE, 100.0),
                new Room(102, RoomType.SINGLE, 100.0)));
        Collections.sort(list);
        assertEquals(101, list.get(0).getRoomNumber());
        assertEquals(102, list.get(1).getRoomNumber());
        assertEquals(103, list.get(2).getRoomNumber());
    }

    @Test
    @DisplayName("multi-level comparator: equal type is ordered by price")
    void multiLevelComparator() {
        RoomRepository repo = roomsWith(
                new Room(201, RoomType.DOUBLE, 900.0),
                new Room(202, RoomType.DOUBLE, 1500.0),
                new Room(203, RoomType.DOUBLE, 1200.0));
        List<Room> sorted = repo.sortedByTypeThenPriceDesc();
        assertEquals(1500.0, sorted.get(0).getPricePerNight());
        assertEquals(1200.0, sorted.get(1).getPricePerNight());
        assertEquals(900.0, sorted.get(2).getPricePerNight());
    }

    @Test
    @DisplayName("findAllSortedByIdentity: ASC and DESC are reverse of each other")
    void identitySortAscAndDescAreReverse() {
        RoomRepository repo = roomsWith(
                new Room(101, RoomType.SINGLE, 100.0),
                new Room(102, RoomType.SINGLE, 100.0),
                new Room(103, RoomType.SINGLE, 100.0));
        List<Room> asc = repo.findAllSortedByIdentity(SortOrder.ASC);
        List<Room> desc = repo.findAllSortedByIdentity(SortOrder.DESC);
        List<Room> reversed = new ArrayList<>(asc);
        Collections.reverse(reversed);
        assertEquals(reversed, desc);
    }

    @Test
    @DisplayName("prices differing by less than one are sorted correctly")
    void smallPriceDifferenceSortsCorrectly() {
        RoomRepository repo = roomsWith(
                new Room(301, RoomType.SINGLE, 100.5),
                new Room(302, RoomType.SINGLE, 100.2));
        List<Room> sorted = repo.sortedByPrice();
        assertEquals(100.2, sorted.get(0).getPricePerNight());
        assertEquals(100.5, sorted.get(1).getPricePerNight());
    }

    @Test
    @DisplayName("TreeSet with a comparator not consistent with equals keeps one of two equal-by-type rooms")
    void treeSetComparatorNotConsistentWithEquals() {
        TreeSet<Room> byType = new TreeSet<>(Comparator.comparing(Room::getRoomType));
        byType.add(new Room(301, RoomType.SUITE, 2000.0));
        byType.add(new Room(302, RoomType.SUITE, 2100.0));
        assertEquals(1, byType.size());
    }

    @Test
    @DisplayName("range search excludes values outside the range")
    void rangeSearchExcludesOutside() {
        RoomRepository repo = roomsWith(
                new Room(401, RoomType.SINGLE, 500.0),
                new Room(402, RoomType.SINGLE, 1000.0),
                new Room(403, RoomType.SINGLE, 1500.0));
        List<Room> found = repo.findByPriceBetween(600.0, 1200.0);
        assertEquals(1, found.size());
        assertEquals(1000.0, found.get(0).getPricePerNight());
    }

    @Test
    @DisplayName("two-condition search does not return an object matching only one condition")
    void twoConditionsRequireBoth() {
        RoomRepository repo = roomsWith(
                new Room(501, RoomType.SUITE, 3000.0),
                new Room(502, RoomType.SINGLE, 500.0),
                new Room(503, RoomType.SUITE, 1000.0));
        List<Room> found = repo.findByTypeAndMaxPrice(RoomType.SUITE, 2000.0);
        assertEquals(1, found.size());
        assertEquals(503, found.get(0).getRoomNumber());
    }

    @Test
    @DisplayName("findFirstByType returns Optional.empty() when nothing matches")
    void findFirstReturnsEmptyWhenNoMatch() {
        RoomRepository repo = roomsWith(new Room(601, RoomType.SINGLE, 500.0));
        Optional<Room> found = repo.findFirstByType(RoomType.DELUXE);
        assertTrue(found.isEmpty());
    }

    @Test
    @DisplayName("groupingBy gives the expected number of groups and group size")
    void groupingByCountsGroups() {
        RoomRepository repo = roomsWith(
                new Room(701, RoomType.SINGLE, 500.0),
                new Room(702, RoomType.SINGLE, 600.0),
                new Room(703, RoomType.DOUBLE, 900.0));
        assertEquals(2, repo.groupByType().size());
        assertEquals(2, repo.groupByType().get(RoomType.SINGLE).size());
    }

    @Test
    @DisplayName("aggregation on an empty collection does not throw and returns zero")
    void aggregationOnEmptyReturnsZero() {
        RoomRepository rooms = new RoomRepository();
        assertEquals(0.0, rooms.totalPricePerNight());

        GuestRepository guests = new GuestRepository();
        assertTrue(guests.oldestBirthDate().isEmpty());
    }

    @Test
    @DisplayName("reusing a consumed stream throws IllegalStateException")
    void reusingStreamThrows() {
        RoomRepository repo = roomsWith(new Room(801, RoomType.SINGLE, 500.0));
        Stream<Room> once = repo.stream();
        once.count();
        assertThrows(IllegalStateException.class, once::count);
    }

    @Test
    @DisplayName("text search returns only rooms whose type contains the fragment")
    void textSearchFiltersByFragment() {
        RoomRepository repo = roomsWith(
                new Room(901, RoomType.DOUBLE, 900.0),
                new Room(902, RoomType.SINGLE, 500.0));
        List<Room> found = repo.findByTypeContaining("DOU");
        assertEquals(1, found.size());
        assertEquals(901, found.get(0).getRoomNumber());
    }

    @Test
    @DisplayName("guest text search is case-insensitive and excludes non-matching names")
    void guestTextSearchCaseInsensitive() {
        GuestRepository repo = guestsWith(
                new Guest("GG111111", "Ivan", "Shevchenko", LocalDate.of(1990, 1, 1)),
                new Guest("GG222222", "Olena", "Bondar", LocalDate.of(1991, 1, 1)));
        List<Guest> found = repo.findByLastNameContaining("SHEV");
        assertEquals(1, found.size());
        assertEquals("GG111111", found.get(0).passportNumber());
    }

    @Test
    @DisplayName("guest date range excludes dates outside the range")
    void guestDateRangeExcludesOutside() {
        GuestRepository repo = guestsWith(
                new Guest("HH111111", "Ivan", "A", LocalDate.of(1980, 1, 1)),
                new Guest("HH222222", "Petro", "B", LocalDate.of(1990, 1, 1)),
                new Guest("HH333333", "Olena", "C", LocalDate.of(2000, 1, 1)));
        List<Guest> found = repo.findByBirthDateBetween(
                LocalDate.of(1985, 1, 1), LocalDate.of(1995, 1, 1));
        assertEquals(1, found.size());
        assertEquals("HH222222", found.get(0).passportNumber());
    }

    @Test
    @DisplayName("guest two-condition search requires both name and birth date")
    void guestTwoConditionsRequireBoth() {
        GuestRepository repo = guestsWith(
                new Guest("JJ111111", "Ivan", "Shevchenko", LocalDate.of(1990, 1, 1)),
                new Guest("JJ222222", "Petro", "Shevchenko", LocalDate.of(2005, 1, 1)),
                new Guest("JJ333333", "Olena", "Bondar", LocalDate.of(2005, 1, 1)));
        List<Guest> found = repo.findByLastNameAndBornAfter("shev", LocalDate.of(2000, 1, 1));
        assertEquals(1, found.size());
        assertEquals("JJ222222", found.get(0).passportNumber());
    }
}