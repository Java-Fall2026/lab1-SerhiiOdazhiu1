package ua.hotel.util;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ua.hotel.model.Guest;
import ua.hotel.model.Room;
import ua.hotel.model.RoomType;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DataFilesTest {

    private static final Validator VALIDATOR =
            Validation.buildDefaultValidatorFactory().getValidator();

    private static List<Guest> sampleGuests() {
        return List.of(
                new Guest("AB123456", "Oleh", "Petrenko", LocalDate.of(2001, 4, 12)),
                new Guest("KK111111", "Ivan", "Shevchenko", LocalDate.of(1990, 5, 20)));
    }

    @Test
    @DisplayName("JSON: save then load gives an equal list")
    void jsonRoundTrip(@TempDir Path dir) throws Exception {
        FileStorage<Guest> storage = new FileStorage<>(Guest.class);
        Path file = dir.resolve("guests.json");
        storage.save(file, sampleGuests());
        assertEquals(sampleGuests(), storage.load(file));
    }

    @Test
    @DisplayName("YAML: save then load gives the same data")
    void yamlRoundTrip(@TempDir Path dir) throws Exception {
        FileStorage<Room> storage = new FileStorage<>(Room.class);
        Path file = dir.resolve("rooms.yaml");
        storage.save(file, List.of(new Room(101, RoomType.SINGLE, 850.0)));
        List<Room> loaded = storage.load(file);
        assertEquals(101, loaded.get(0).getRoomNumber());
        assertEquals(850.0, loaded.get(0).getPricePerNight());
    }

    @Test
    @DisplayName("date is written as an ISO string, not as an array of numbers")
    void dateWrittenAsIsoString(@TempDir Path dir) throws Exception {
        FileStorage<Guest> storage = new FileStorage<>(Guest.class);
        Path file = dir.resolve("guests.json");
        storage.save(file, sampleGuests());
        String content = Files.readString(file);
        assertTrue(content.contains("\"2001-04-12\""));
        assertFalse(content.contains("[2001"));
    }

    @Test
    @DisplayName("unknown file extension throws IllegalArgumentException")
    void unknownExtensionThrows(@TempDir Path dir) {
        FileStorage<Guest> storage = new FileStorage<>(Guest.class);
        assertThrows(IllegalArgumentException.class,
                () -> storage.save(dir.resolve("guests.txt"), sampleGuests()));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
            "passportNumber, Guest passport must not be blank",
            "birthDate, Guest birth date in future"
    })
    @DisplayName("standard annotations report violations on the expected field")
    void standardAnnotationsCatchInvalid(String field, String description) {
        Guest bad = field.equals("passportNumber")
                ? new Guest("", "Ivan", "Test", LocalDate.of(2000, 1, 1))
                : new Guest("KK111111", "Ivan", "Test", LocalDate.now().plusYears(5));
        var violations = VALIDATOR.validate(bad);
        assertFalse(violations.isEmpty(), description);
        assertTrue(violations.stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals(field)));
    }

    @Test
    @DisplayName("custom annotation: valid room passes, room with too low price fails")
    void customAnnotation() {
        assertTrue(VALIDATOR.validate(new Room(101, RoomType.SINGLE, 850.0)).isEmpty());
        assertFalse(VALIDATOR.validate(new Room(102, RoomType.SUITE, 900.0)).isEmpty());
    }

    @Test
    @DisplayName("file with invalid records: only valid ones are added, rejected count is correct")
    void loadSkipsInvalidRecords(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("rooms.yaml");
        Files.writeString(file, """
                - roomNumber: 1
                  roomType: SINGLE
                  pricePerNight: 850.0
                - roomNumber: 0
                  roomType: SINGLE
                  pricePerNight: 850.0
                - roomNumber: 2
                  roomType: SINGLE
                  pricePerNight: -5.0
                """);
        GenericRepository<Room> repo = new GenericRepository<>("rooms", Room::identity);
        DataLoader<Room> loader = new DataLoader<>(new FileStorage<>(Room.class), VALIDATOR, repo);
        LoadResult result = loader.load(file);
        assertEquals(3, result.read());
        assertEquals(1, result.added());
        long rejectedRecords = result.rejected().stream()
                .map(RejectedRecord::recordNumber)
                .distinct()
                .count();
        assertEquals(2, rejectedRecords);
        assertEquals(1, repo.size());
    }

    @Test
    @DisplayName("duplicate identity goes to rejected, not thrown outward")
    void duplicateGoesToRejected(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("rooms.yaml");
        Files.writeString(file, """
                - roomNumber: 5
                  roomType: SINGLE
                  pricePerNight: 850.0
                - roomNumber: 5
                  roomType: DOUBLE
                  pricePerNight: 1300.0
                """);
        GenericRepository<Room> repo = new GenericRepository<>("rooms", Room::identity);
        DataLoader<Room> loader = new DataLoader<>(new FileStorage<>(Room.class), VALIDATOR, repo);
        LoadResult result = loader.load(file);
        assertEquals(1, result.added());
        assertEquals(1, result.rejected().size());
    }

    @Test
    @DisplayName("syntactically broken and missing files do not stop loading")
    void brokenAndMissingFilesDoNotStop(@TempDir Path dir) throws Exception {
        Path broken = dir.resolve("broken.json");
        Files.writeString(broken, "[ { \"passportNumber\": \"AB123456\" ");
        GenericRepository<Guest> repo = new GenericRepository<>("guests", Guest::passportNumber);
        DataLoader<Guest> loader = new DataLoader<>(new FileStorage<>(Guest.class), VALIDATOR, repo);
        assertEquals(1, loader.load(broken).rejected().size());
        assertEquals(1, loader.load(dir.resolve("missing.json")).rejected().size());
    }

    @Test
    @DisplayName("missing Properties key throws an exception with the key name")
    void missingPropertyKeyThrows() throws Exception {
        AppConfig config = new AppConfig("app.properties");
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> config.path("no.such.key"));
        assertTrue(e.getMessage().contains("no.such.key"));
    }
}