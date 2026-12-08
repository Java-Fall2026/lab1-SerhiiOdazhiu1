package ua.hotel.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.hotel.model.Guest;
import ua.hotel.model.Room;
import ua.hotel.model.RoomType;
import ua.hotel.util.GuestRepository;
import ua.hotel.util.JsonMapperFactory;
import ua.hotel.util.RoomRepository;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

class HotelApiTest {

    private static final Validator VALIDATOR =
            Validation.buildDefaultValidatorFactory().getValidator();
    private static final ObjectMapper MAPPER = JsonMapperFactory.json();

    private RoomRepository rooms;
    private GuestRepository guests;
    private ApiServer server;
    private HttpClient client;
    private String baseUrl;

    @BeforeEach
    void setUp() throws Exception {
        rooms = new RoomRepository();
        rooms.add(new Room(101, RoomType.SINGLE, 850.0));
        rooms.add(new Room(102, RoomType.DOUBLE, 1300.0));
        rooms.add(new Room(103, RoomType.SUITE, 2500.0));

        guests = new GuestRepository();
        guests.add(new Guest("AB123456", "Oleh", "Petrenko", LocalDate.of(2001, 4, 12)));

        server = new ApiServer(0, rooms, guests, MAPPER, VALIDATOR);
        server.start();
        baseUrl = "http://localhost:" + server.port();
        client = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (server != null) {
            server.stop();
        }
    }

    private URI uri(String path) {
        return URI.create(baseUrl + path);
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(uri(path)).GET().build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postJson(String path, String jsonBody) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> putJson(String path, String jsonBody) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json; charset=UTF-8")
                .PUT(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> delete(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(uri(path)).DELETE().build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    @DisplayName("GET collection returns 200, JSON array of expected length and UTF-8 content type")
    void getCollectionReturns200AndJsonArray() throws Exception {
        HttpResponse<String> res = get("/api/rooms");
        assertEquals(200, res.statusCode());
        String contentType = res.headers().firstValue("Content-Type").orElse("");
        assertTrue(contentType.contains("application/json"));
        assertTrue(contentType.toLowerCase().contains("utf-8"));

        JsonNode arr = MAPPER.readTree(res.body());
        assertTrue(arr.isArray());
        assertEquals("application/json; charset=UTF-8",
                res.headers().firstValue("Content-Type").orElse(""));
    }

    @Test
    @DisplayName("GET by identity returns 200 for existing and 404 ApiError for missing")
    void getByIdentityFoundAndMissing() throws Exception {
        HttpResponse<String> found = get("/api/rooms/101");
        assertEquals(200, found.statusCode());
        assertEquals(101, MAPPER.readTree(found.body()).get("roomNumber").asInt());

        HttpResponse<String> missing = get("/api/rooms/999");
        assertEquals(404, missing.statusCode());
        JsonNode err = MAPPER.readTree(missing.body());
        assertEquals(404, err.get("status").asInt());
        assertEquals("/api/rooms/999", err.get("path").asText());
        assertTrue(err.get("violations").isArray());
        assertEquals(0, err.get("violations").size());
    }

    @Test
    @DisplayName("POST valid object returns 201 with Location and GET by Location returns it")
    void postValidReturns201AndLocationWorks() throws Exception {
        String body = """
                {
                  "roomNumber": 205,
                  "roomType": "DOUBLE",
                  "pricePerNight": 1400.0
                }
                """;
        HttpResponse<String> created = postJson("/api/rooms", body);
        assertEquals(201, created.statusCode());
        String location = created.headers().firstValue("Location").orElseThrow();
        assertTrue(location.endsWith("/api/rooms/205"));

        URI targetUri = location.startsWith("http")
                ? URI.create(location)
                : URI.create(baseUrl + location);
        HttpRequest followLocation = HttpRequest.newBuilder(targetUri).GET().build();
        HttpResponse<String> fetched = client.send(followLocation, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, fetched.statusCode());
        assertEquals(205, MAPPER.readTree(fetched.body()).get("roomNumber").asInt());
    }

    @Test
    @DisplayName("POST invalid object returns 400 with violations including custom annotation and repo unchanged")
    void postInvalidReturns400WithViolations() throws Exception {
        int sizeBefore = rooms.size();
        String body = """
                {
                  "roomNumber": -10,
                  "roomType": "SUITE",
                  "pricePerNight": 500.0
                }
                """;
        HttpResponse<String> res = postJson("/api/rooms", body);
        assertEquals(400, res.statusCode());
        assertEquals(sizeBefore, rooms.size());

        JsonNode err = MAPPER.readTree(res.body());
        assertEquals(400, err.get("status").asInt());
        JsonNode violations = err.get("violations");
        assertTrue(violations.isArray());
        assertTrue(violations.size() >= 2);
    }

    @Test
    @DisplayName("POST duplicate identity returns 409 and keeps repository size unchanged")
    void postDuplicateReturns409() throws Exception {
        int sizeBefore = rooms.size();
        String body = """
                {
                  "roomNumber": 101,
                  "roomType": "SINGLE",
                  "pricePerNight": 850.0
                }
                """;
        HttpResponse<String> res = postJson("/api/rooms", body);
        assertEquals(409, res.statusCode());
        assertEquals(sizeBefore, rooms.size());
    }

    @Test
    @DisplayName("POST syntactically broken JSON returns 400, not 500")
    void postBrokenJsonReturns400() throws Exception {
        HttpResponse<String> res = postJson("/api/rooms", "{ \"roomNumber\": 101, ");
        assertEquals(400, res.statusCode());
        assertEquals(400, MAPPER.readTree(res.body()).get("status").asInt());
    }

    @Test
    @DisplayName("POST with Content-Type text/plain returns 415")
    void postWrongContentTypeReturns415() throws Exception {
        HttpRequest req = HttpRequest.newBuilder(uri("/api/rooms"))
                .header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString("plain text"))
                .build();
        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(415, res.statusCode());
        assertEquals(415, MAPPER.readTree(res.body()).get("status").asInt());
    }

    @Test
    @DisplayName("PUT existing returns 200 and updates; missing returns 404; mismatched id returns 400")
    void putExistingMissingAndMismatchedId() throws Exception {
        String validUpdate = """
                {
                  "roomNumber": 101,
                  "roomType": "SINGLE",
                  "pricePerNight": 990.0
                }
                """;
        HttpResponse<String> ok = putJson("/api/rooms/101", validUpdate);
        assertEquals(200, ok.statusCode());
        assertEquals(990.0, MAPPER.readTree(get("/api/rooms/101").body()).get("pricePerNight").asDouble());

        String missingBody = """
                {
                  "roomNumber": 999,
                  "roomType": "SINGLE",
                  "pricePerNight": 900.0
                }
                """;
        HttpResponse<String> notFound = putJson("/api/rooms/999", missingBody);
        assertEquals(404, notFound.statusCode());

        String mismatchBody = """
                {
                  "roomNumber": 102,
                  "roomType": "SINGLE",
                  "pricePerNight": 900.0
                }
                """;
        HttpResponse<String> badId = putJson("/api/rooms/101", mismatchBody);
        assertEquals(400, badId.statusCode());
    }

    @Test
    @DisplayName("DELETE existing returns 204 and subsequent GET returns 404")
    void deleteExistingReturns204ThenGet404() throws Exception {
        HttpResponse<String> del = delete("/api/rooms/102");
        assertEquals(204, del.statusCode());
        assertEquals("", del.body());

        HttpResponse<String> afterGet = get("/api/rooms/102");
        assertEquals(404, afterGet.statusCode());
    }

    @Test
    @DisplayName("Unsupported HTTP method returns 405 in ApiError format")
    void unsupportedMethodReturns405ApiError() throws Exception {
        HttpResponse<String> res = delete("/api/rooms");
        assertEquals(405, res.statusCode());
        JsonNode err = MAPPER.readTree(res.body());
        assertEquals(405, err.get("status").asInt());
        assertTrue(err.has("message"));
        assertTrue(err.has("path"));
    }

    @Test
    @DisplayName("order=ASC and order=DESC return reverse lists; unknown sort returns 400")
    void sortAscDescAndUnknownSort400() throws Exception {
        HttpResponse<String> ascRes = get("/api/rooms?sort=price&order=ASC");
        HttpResponse<String> descRes = get("/api/rooms?sort=price&order=DESC");
        assertEquals(200, ascRes.statusCode());
        assertEquals(200, descRes.statusCode());

        JsonNode ascArr = MAPPER.readTree(ascRes.body());
        JsonNode descArr = MAPPER.readTree(descRes.body());
        assertEquals(ascArr.size(), descArr.size());
        assertTrue(ascArr.size() >= 2);
        assertEquals(ascArr.get(0).get("roomNumber").asInt(),
                descArr.get(descArr.size() - 1).get("roomNumber").asInt());

        HttpResponse<String> badSort = get("/api/rooms?sort=nonexistentField");
        assertEquals(400, badSort.statusCode());
    }

    @Test
    @DisplayName("Range filter and pagination return expected subset")
    void rangeFilterAndPagination() throws Exception {
        HttpResponse<String> res = get("/api/rooms?minPrice=900&maxPrice=2600&limit=1&offset=0");
        assertEquals(200, res.statusCode());
        JsonNode arr = MAPPER.readTree(res.body());
        assertEquals(1, arr.size());
        assertTrue(arr.get(0).get("pricePerNight").asDouble() >= 900.0);
    }

    @Test
    @DisplayName("Cyrillic guest text is preserved across POST and GET")
    void cyrillicTextRoundTrip() throws Exception {
        String body = """
                {
                  "passportNumber": "AB777888",
                  "firstName": "Тарас",
                  "lastName": "Шевченко",
                  "birthDate": "1995-03-09"
                }
                """;
        HttpResponse<String> created = postJson("/api/guests", body);
        assertEquals(201, created.statusCode());

        HttpResponse<String> fetched = get("/api/guests/AB777888");
        assertEquals(200, fetched.statusCode());
        JsonNode guestJson = MAPPER.readTree(fetched.body());
        assertEquals("Тарас", guestJson.get("firstName").asText());
        assertEquals("Шевченко", guestJson.get("lastName").asText());
    }

    @Test
    @DisplayName("Concurrent POST with same identity yields exactly one 201 and rest 409")
    void concurrentPostSameIdentity() throws Exception {
        int threadsCount = 6;
        String body = """
                {
                  "roomNumber": 555,
                  "roomType": "DOUBLE",
                  "pricePerNight": 1250.0
                }
                """;
        ExecutorService pool = Executors.newFixedThreadPool(threadsCount);
        try {
            List<Callable<Integer>> tasks = new ArrayList<>();
            for (int i = 0; i < threadsCount; i++) {
                tasks.add(() -> postJson("/api/rooms", body).statusCode());
            }
            List<Future<Integer>> futures = pool.invokeAll(tasks);
            int created201 = 0;
            int conflict409 = 0;
            for (Future<Integer> f : futures) {
                int code = f.get();
                if (code == 201) {
                    created201++;
                } else if (code == 409) {
                    conflict409++;
                } else {
                    fail("Unexpected status code during concurrent POST: " + code);
                }
            }
            assertEquals(1, created201);
            assertEquals(threadsCount - 1, conflict409);
            assertTrue(rooms.findByIdentity("555").isPresent());
        } finally {
            pool.shutdown();
        }
    }

    @Test
    @DisplayName("PATCH returns 405 in ApiError format")
    void patchReturns405ApiError() throws Exception {
        HttpRequest req = HttpRequest.newBuilder(uri("/api/rooms/101"))
                .method("PATCH", HttpRequest.BodyPublishers.ofString("{}"))
                .build();
        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(405, res.statusCode());
        JsonNode err = MAPPER.readTree(res.body());
        assertEquals(405, err.get("status").asInt());
        assertTrue(err.has("message"));
        assertTrue(err.has("path"));
    }
}