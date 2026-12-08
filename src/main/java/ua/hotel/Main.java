package ua.hotel;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.hotel.api.ApiServer;
import ua.hotel.model.Booking;
import ua.hotel.model.BookingStatus;
import ua.hotel.model.Guest;
import ua.hotel.model.HotelPayment;
import ua.hotel.model.Room;
import ua.hotel.model.RoomType;
import ua.hotel.util.AppConfig;
import ua.hotel.util.DataLoader;
import ua.hotel.util.DuplicateIdentityException;
import ua.hotel.util.FileStorage;
import ua.hotel.util.GenericRepository;
import ua.hotel.util.GuestRepository;
import ua.hotel.util.HotelUtils;
import ua.hotel.util.JsonMapperFactory;
import ua.hotel.util.LoadResult;
import ua.hotel.util.RoomCsvReader;
import ua.hotel.util.RoomRepository;
import ua.hotel.util.SortOrder;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

public class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws Exception {

        // 1
        System.out.println("1. Record: stvorennia i dostup do komponentiv");
        Guest guest1 = new Guest("  AB123456  ", "  oLEH", "pETRENKO  ", LocalDate.of(2001, 4, 12));
        System.out.println("Passport: [" + guest1.passportNumber() + "]");
        System.out.println("First name: [" + guest1.firstName() + "]");
        System.out.println("Last name: [" + guest1.lastName() + "]");

        Room room = new Room(101, RoomType.DOUBLE, 1200.0);
        System.out.println("Room: " + room.getRoomNumber() + ", type: " + room.getRoomType());

        // 2
        System.out.println("\n2. Enum: values(), vlasne pole, valueOf");
        for (RoomType type : RoomType.values()) {
            System.out.println(type + " priceFactor=" + type.getPriceFactor());
        }
        try {
            RoomType.valueOf("PENTHOUSE");
        } catch (IllegalArgumentException e) {
            System.out.println("Pomylka valueOf: " + e.getMessage());
        }

        // 3
        System.out.println("\n3. Switch-vyrazy i obchysliuvani metody");
        Booking booking = new Booking(room, guest1, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 5), BookingStatus.CONFIRMED);
        System.out.println("Room label: " + HotelUtils.roomTypeLabel(room.getRoomType()));
        System.out.println("Action: " + HotelUtils.availableAction(booking.getStatus()));
        System.out.println("Nights: " + HotelUtils.nights(booking));
        System.out.println("Total price: " + HotelUtils.formatMoney(HotelUtils.totalPrice(booking)));

        // 4
        System.out.println("\n4. Nevalidni dani");
        try {
            new Guest("", "Ivan", "Test", LocalDate.of(2000, 1, 1));
        } catch (IllegalArgumentException e) {
            System.out.println("Pomylka 1: " + e.getMessage());
        }
        try {
            new Guest("CD111111", "Ivan", "Malyi", LocalDate.now().minusYears(16));
        } catch (IllegalArgumentException e) {
            System.out.println("Pomylka 2: " + e.getMessage());
        }
        try {
            new Booking(room, guest1, LocalDate.of(2026, 8, 10), LocalDate.of(2026, 8, 5), BookingStatus.CONFIRMED);
        } catch (IllegalArgumentException e) {
            System.out.println("Pomylka 3: " + e.getMessage());
        }

        // 5
        System.out.println("\n5. Porivniannia record (equals, hashCode)");
        Guest twin1 = new Guest("XX999999", "Oleh", "Petrenko", LocalDate.of(2001, 4, 12));
        Guest twin2 = new Guest("XX999999", "Oleh", "Petrenko", LocalDate.of(2001, 4, 12));
        System.out.println("twin1 == twin2: " + (twin1 == twin2));
        System.out.println("twin1.equals(twin2): " + twin1.equals(twin2));
        System.out.println("twin1.hashCode() == twin2.hashCode(): " + (twin1.hashCode() == twin2.hashCode()));

        // 6
        System.out.println("\n6. Vyvid record cherez toString()");
        HotelPayment payment = new HotelPayment("PAY-777", booking, HotelUtils.totalPrice(booking), LocalDate.of(2026, 9, 1));
        System.out.println(guest1);
        System.out.println(room);
        System.out.println(booking);
        System.out.println(payment);

        // 7. CSV reading: valid and invalid rows
        System.out.println("\n7. Chytannia CSV-faila");
        List<Room> rooms = RoomCsvReader.read("data/rooms.csv");
        System.out.println("Zavantazheno kimnat: " + rooms.size());

        // 8. Missing file does not stop the program
        System.out.println("\n8. Vidsutnii fail");
        List<Room> none = RoomCsvReader.read("data/none.csv");
        System.out.println("Zavantazheno kimnat: " + none.size());

        // 9. Invalid value in a setter of a mutable class
        System.out.println("\n9. Nevalidne znachennia v setteri");
        System.out.println("Tsina do: " + room.getPricePerNight());
        try {
            room.setPricePerNight(-500.0);
        } catch (IllegalArgumentException e) {
            log.error("Setter rejected price: {}", e.getMessage());
        }
        System.out.println("Tsina pislia: " + room.getPricePerNight());

        // 10. Logging levels
        System.out.println("\n10. Rivni lohuvannia");
        log.info("Program finished, rooms from file: {}", rooms.size());

        // 11. Repository filled from CSV
        System.out.println("\n11. Repozytorii z CSV");
        GenericRepository<Room> roomRepo =
                new GenericRepository<>("rooms", r -> String.valueOf(r.getRoomNumber()));
        int rejected = 0;
        for (Room r : rooms) {
            if (!roomRepo.addIfAbsent(r)) {
                rejected++;
                System.out.println("Rejected duplicate from CSV: room " + r.getRoomNumber());
            }
        }
        System.out.println("Rejected duplicates from CSV: " + rejected);
        System.out.println("Rozmir repozytoriia: " + roomRepo.size());

        // Duplicate from CSV: add() must throw, addIfAbsent() must return false
        try {
            roomRepo.add(new Room(101, RoomType.SINGLE, 900.0));
        } catch (DuplicateIdentityException e) {
            System.out.println("Dublikat: " + e.getMessage());
        }
        System.out.println("addIfAbsent: " + roomRepo.addIfAbsent(new Room(101, RoomType.SINGLE, 900.0)));

        // 12. Three repositories of different types: search found / not found
        System.out.println("\n12. Tri repozytoriii riznykh typiv");
        GenericRepository<Guest> guestRepo =
                new GenericRepository<>("guests", Guest::passportNumber);
        guestRepo.add(new Guest("AB123456", "Oleh", "Petrenko", LocalDate.of(2001, 4, 12)));

        GenericRepository<Room> roomRepo2 =
                new GenericRepository<>("rooms-typed", r -> String.valueOf(r.getRoomNumber()));
        roomRepo2.add(new Room(201, RoomType.SUITE, 2000.0));

        GenericRepository<HotelPayment> paymentRepo =
                new GenericRepository<>("payments", HotelPayment::paymentId);
        paymentRepo.add(new HotelPayment("PAY-900", booking, 4800.0, LocalDate.of(2026, 9, 1)));

        System.out.println("Guest AB123456 found: " + guestRepo.findByIdentity("AB123456").isPresent());
        System.out.println("Guest ZZ000000 found: " + guestRepo.findByIdentity("ZZ000000").isPresent());
        System.out.println("Room 201 found: " + roomRepo2.findByIdentity("201").isPresent());
        System.out.println("Payment PAY-900 found: " + paymentRepo.findByIdentity("PAY-900").isPresent());
        System.out.println("Room 999 found: " + roomRepo2.findByIdentity("999").isPresent());
        System.out.println("Payment PAY-000 found: " + paymentRepo.findByIdentity("PAY-000").isPresent());

        // 13. Duplicate: add() catches the exception, addIfAbsent() returns false
        System.out.println("\n13. Dublikat: add i addIfAbsent");
        try {
            roomRepo2.add(new Room(201, RoomType.SUITE, 2000.0));
        } catch (DuplicateIdentityException e) {
            System.out.println("add: " + e.getMessage());
        }
        System.out.println("addIfAbsent: " + roomRepo2.addIfAbsent(new Room(201, RoomType.SUITE, 2000.0)));

        // 14. Remove present and missing
        System.out.println("\n14. Vydalennia");
        System.out.println("Remove 201: " + roomRepo2.removeByIdentity("201"));
        System.out.println("Remove 201 again: " + roomRepo2.removeByIdentity("201"));

        // 15. TreeSet with a comparator that is not consistent with equals
        System.out.println("\n15. TreeSet z komparatorom");
        TreeSet<Room> byType = new TreeSet<>(
                Comparator.comparing(Room::getRoomType));
        byType.add(new Room(301, RoomType.SUITE, 2000.0));
        byType.add(new Room(302, RoomType.SUITE, 2100.0));
        System.out.println("Rozmir TreeSet: " + byType.size());
        System.out.println("Element: " + byType.first().getRoomNumber());

        // 16. Stream can be consumed only once
        System.out.println("\n16. Strim odnorazovyi");
        RoomRepository roomRepo5 = new RoomRepository();
        roomRepo5.add(new Room(401, RoomType.SINGLE, 500.0));
        java.util.stream.Stream<Room> once = roomRepo5.stream();
        System.out.println("Pershyi prohin: " + once.count());
        try {
            System.out.println("Drugyi prohin: " + once.count());
        } catch (IllegalStateException e) {
            log.error("Stream reused: {}", e.getMessage());
        }

        // 17. Domain repositories: fill, sort, search, group, aggregate
        System.out.println("\n17. Domenni repozytoriii");
        RoomRepository roomRepo17 = new RoomRepository();
        roomRepo17.add(new Room(501, RoomType.DELUXE, 2400.0));
        roomRepo17.add(new Room(502, RoomType.SINGLE, 850.0));
        roomRepo17.add(new Room(503, RoomType.DOUBLE, 1300.5));
        roomRepo17.add(new Room(504, RoomType.DELUXE, 2400.0));

        GuestRepository guestRepo17 = new GuestRepository();
        guestRepo17.add(new Guest("KK111111", "Ivan", "Shevchenko", LocalDate.of(1990, 5, 20)));
        guestRepo17.add(new Guest("KK222222", "Petro", "Shevchenko", LocalDate.of(1985, 3, 10)));
        guestRepo17.add(new Guest("KK333333", "Olena", "Bondar", LocalDate.of(2000, 7, 1)));

        // Natural order (Comparable)
        System.out.println("Natural order rooms: " + roomRepo17.findAll().stream()
                .sorted().map(Room::getRoomNumber).toList());

        // Domain sort, multi-level with reversed
        System.out.println("Type then price desc: " + roomRepo17.sortedByTypeThenPriceDesc()
                .stream().map(Room::getRoomNumber).toList());
        System.out.println("Guests by last then first name: " + guestRepo17.sortedByLastNameThenFirstName()
                .stream().map(Guest::passportNumber).toList());

        // findAllSortedByIdentity in both directions
        System.out.println("Identity ASC: " + roomRepo17.findAllSortedByIdentity(SortOrder.ASC)
                .stream().map(Room::getRoomNumber).toList());
        System.out.println("Identity DESC: " + roomRepo17.findAllSortedByIdentity(SortOrder.DESC)
                .stream().map(Room::getRoomNumber).toList());

        // TreeSet with a comparator not consistent with equals
        TreeSet<Room> byType17 = new TreeSet<>(Comparator.comparing(Room::getRoomType));
        byType17.add(new Room(601, RoomType.SUITE, 2000.0));
        byType17.add(new Room(602, RoomType.SUITE, 2100.0));
        System.out.println("TreeSet size: " + byType17.size());

        // Search by each criterion
        System.out.println("Type contains DOU: " + roomRepo17.findByTypeContaining("DOU")
                .stream().map(Room::getRoomNumber).toList());
        System.out.println("Price 800..1400: " + roomRepo17.findByPriceBetween(800.0, 1400.0)
                .stream().map(Room::getRoomNumber).toList());
        System.out.println("DELUXE up to 2500: " + roomRepo17.findByTypeAndMaxPrice(RoomType.DELUXE, 2500.0)
                .stream().map(Room::getRoomNumber).toList());
        System.out.println("Last name contains 'shev': " + guestRepo17.findByLastNameContaining("shev")
                .stream().map(Guest::passportNumber).toList());

        // Optional unwrapping without isPresent()/get()
        String firstDeluxe = roomRepo17.findFirstByType(RoomType.DELUXE)
                .map(r -> "room " + r.getRoomNumber()).orElse("none");
        System.out.println("First DELUXE: " + firstDeluxe);
        String missingGuest = guestRepo17.findFirstByPassport("ZZ000000")
                .map(Guest::firstName).orElseGet(() -> "unknown guest");
        System.out.println("Missing guest: " + missingGuest);
        roomRepo17.findFirstByType(RoomType.SUITE)
                .ifPresent(r -> System.out.println("Suite found: " + r.getRoomNumber()));
        try {
            roomRepo17.findFirstByType(RoomType.SUITE)
                    .orElseThrow(() -> new IllegalStateException("no suite"));
        } catch (IllegalStateException e) {
            System.out.println("orElseThrow: " + e.getMessage());
        }

        // Grouping and aggregation
        Map<RoomType, List<Room>> byTypeMap = roomRepo17.groupByType();
        System.out.println("Groups by type: " + byTypeMap.size());
        System.out.println("Counts by type: " + roomRepo17.countByType());
        System.out.println("Total price per night: " + roomRepo17.totalPricePerNight());
        System.out.println("Oldest birth date: " + guestRepo17.oldestBirthDate().orElse(null));

        // Stream consumed twice
        java.util.stream.Stream<Room> once17 = roomRepo17.stream();
        once17.count();
        try {
            once17.count();
        } catch (IllegalStateException e) {
            log.error("Stream reused in block 17: {}", e.getMessage());
        }

        // 18. File storage, validation, loading with rejection
        System.out.println("\n18. Fajly, validatsiia, zavantazhennia");
        AppConfig config = new AppConfig("app.properties");
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        GuestRepository guestFile = new GuestRepository();
        FileStorage<Guest> guestStorage = new FileStorage<>(Guest.class);
        DataLoader<Guest> guestLoader = new DataLoader<>(guestStorage, validator, guestFile);
        LoadResult guestResult = guestLoader.load(config.path("guests.file"));
        System.out.println("Guests: read " + guestResult.read()
                + ", added " + guestResult.added()
                + ", rejected " + guestResult.rejected().size());
        guestResult.rejected().forEach(r -> System.out.println("  rejected: " + r.source()
                + " record " + r.recordNumber() + ": " + r.field() + " " + r.message()));

        RoomRepository roomFile = new RoomRepository();
        FileStorage<Room> roomStorage = new FileStorage<>(Room.class);
        DataLoader<Room> roomLoader = new DataLoader<>(roomStorage, validator, roomFile);
        LoadResult roomResult = roomLoader.load(config.path("rooms.file"));
        System.out.println("Rooms: read " + roomResult.read()
                + ", added " + roomResult.added()
                + ", rejected " + roomResult.rejected().size());
        roomResult.rejected().forEach(r -> System.out.println("  rejected: " + r.source()
                + " record " + r.recordNumber() + ": " + r.field() + " " + r.message()));

        // Broken file must not stop the program
        LoadResult brokenResult = guestLoader.load(config.path("broken.file"));
        System.out.println("Broken file: read " + brokenResult.read()
                + ", added " + brokenResult.added()
                + ", rejected " + brokenResult.rejected().size());

        // Change content, save to a new file, load it back
        guestFile.add(new Guest("ZZ999999", "Test", "Person", LocalDate.of(1999, 9, 9)));
        Path saved = Path.of("data", "guests-saved.json");
        FileStorage<Guest> saveStorage = new FileStorage<>(Guest.class);
        try {
            saveStorage.save(saved, guestFile.findAll());
            System.out.println("Saved " + guestFile.size() + " guests to " + saved);
        } catch (java.io.IOException e) {
            log.error("Cannot save guests to {}: {}", saved, e.getMessage(), e);
        }

        GuestRepository reloaded = new GuestRepository();
        FileStorage<Guest> reloadStorage = new FileStorage<>(Guest.class);
        DataLoader<Guest> reloadLoader = new DataLoader<>(reloadStorage, validator, reloaded);
        LoadResult reloadResult = reloadLoader.load(saved);
        System.out.println("Reloaded: added " + reloadResult.added()
                + ", same content: " + reloaded.findAll().equals(guestFile.findAll()));

        // 19. Start REST API server and register shutdown hook
        System.out.println("\n19. Zapusk REST API servera");
        int serverPort = config.intRequired("server.port");
        Path guestsSavedPath = config.path("guests.saved");
        Path roomsSavedPath = config.path("rooms.saved");
        FileStorage<Room> roomSaveStorage = new FileStorage<>(Room.class);

        ApiServer apiServer = new ApiServer(
                serverPort,
                roomFile,
                guestFile,
                JsonMapperFactory.json(),
                validator
        );
        apiServer.start();
        System.out.println("API server started at http://localhost:" + apiServer.port());

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutdown signal received, stopping API server...");
            try {
                apiServer.stop();
            } catch (Exception e) {
                log.error("Error stopping API server: {}", e.getMessage(), e);
            }

            try {
                guestStorage.save(guestsSavedPath, guestFile.findAll());
                roomSaveStorage.save(roomsSavedPath, roomFile.findAll());
                log.info("Saved repositories to {} and {}", guestsSavedPath, roomsSavedPath);
            } catch (Exception e) {
                log.error("Error saving repositories on shutdown: {}", e.getMessage(), e);
            }
        }, "api-shutdown-hook"));
    }
}