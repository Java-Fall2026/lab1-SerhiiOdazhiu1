package ua.hotel.api;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ua.hotel.model.Room;
import ua.hotel.model.RoomType;
import ua.hotel.util.DuplicateIdentityException;
import ua.hotel.util.RoomRepository;
import ua.hotel.util.SortOrder;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class RoomServlet extends HttpServlet {

    private static final Set<String> ALLOWED_QUERY_PARAMS = Set.of(
            "sort", "order", "type", "minPrice", "maxPrice", "limit", "offset"
    );

    private static final Set<String> ALLOWED_METHODS = Set.of(
            "GET", "POST", "PUT", "DELETE"
    );

    private static final Map<String, Comparator<Room>> SORTS = Map.of(
            "price", Comparator.comparingDouble(Room::getPricePerNight),
            "number", Comparator.comparingInt(Room::getRoomNumber),
            "type", Comparator.comparing(Room::getRoomType));

    private final RoomRepository repository;
    private final JsonSupport json;

    public RoomServlet(RoomRepository repository, JsonSupport json) {
        this.repository = repository;
        this.json = json;
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!ALLOWED_METHODS.contains(req.getMethod())) {
            throw new MethodNotAllowedException(
                    "Метод " + req.getMethod() + " не підтримується для цього ресурсу");
        }
        super.service(req, resp);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String id = PathParser.identityFrom(req.getPathInfo());
        if ("stats".equals(id)) {
            QueryParams.requireAllowed(req, Set.of());
            json.write(resp, 200, roomStats());
            return;
        }
        if (id != null) {
            QueryParams.requireAllowed(req, Set.of());
            Room room = repository.findByIdentity(id)
                    .orElseThrow(() -> new NotFoundException("Кімнату не знайдено: " + id));
            json.write(resp, 200, room);
            return;
        }

        QueryParams.requireAllowed(req, ALLOWED_QUERY_PARAMS);

        String sort = QueryParams.text(req, "sort");
        String orderText = QueryParams.text(req, "order");
        String typeText = QueryParams.text(req, "type");
        Double minPrice = QueryParams.decimal(req, "minPrice");
        Double maxPrice = QueryParams.decimal(req, "maxPrice");
        int limit = QueryParams.nonNegativeInt(req, "limit", Integer.MAX_VALUE);
        int offset = QueryParams.nonNegativeInt(req, "offset", 0);

        SortOrder order = parseOrder(orderText);
        List<Room> rooms = sort == null
                ? repository.findAllSortedByIdentity(order)
                : repository.findAllSorted(sortBy(sort));
        if (order == SortOrder.DESC && sort != null) {
            rooms = new ArrayList<>(rooms);
            Collections.reverse(rooms);
        }
        if (typeText != null) {
            RoomType type = parseRoomType(typeText);
            rooms = rooms.stream().filter(r -> r.getRoomType() == type).toList();
        }
        if (minPrice != null || maxPrice != null) {
            double lo = minPrice == null ? Double.NEGATIVE_INFINITY : minPrice;
            double hi = maxPrice == null ? Double.POSITIVE_INFINITY : maxPrice;
            rooms = rooms.stream()
                    .filter(r -> r.getPricePerNight() >= lo && r.getPricePerNight() <= hi)
                    .toList();
        }
        List<Room> page = rooms.stream().skip(offset).limit(limit).toList();
        json.write(resp, 200, page);
    }

    private Map<String, Object> roomStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("countByType", repository.countByType());
        stats.put("totalPricePerNight", repository.totalPricePerNight());
        stats.put("roomCount", repository.size());
        return stats;
    }

    private Comparator<Room> sortBy(String sort) {
        Comparator<Room> comparator = SORTS.get(sort);
        if (comparator == null) {
            throw new BadRequestException("Невідомий параметр сортування: " + sort);
        }
        return comparator;
    }

    private static SortOrder parseOrder(String order) {
        if (order == null) {
            return SortOrder.ASC;
        }
        try {
            return SortOrder.valueOf(order.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Невідомий напрямок сортування: " + order);
        }
    }

    private static RoomType parseRoomType(String type) {
        try {
            return RoomType.valueOf(type.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Невідомий тип кімнати: " + type);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (PathParser.identityFrom(req.getPathInfo()) != null) {
            throw new MethodNotAllowedException("POST дозволено лише для /api/rooms");
        }
        Room room = json.readValid(req, Room.class);
        try {
            repository.add(room);
        } catch (DuplicateIdentityException e) {
            throw new ConflictException("Кімната з таким ідентифікатором уже існує");
        }
        String encodedId = encodeSegment(repository.identityOf(room));
        resp.setHeader("Location", req.getContextPath() + "/api/rooms/" + encodedId);
        json.write(resp, 201, room);
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String id = PathParser.identityFrom(req.getPathInfo());
        if (id == null) {
            throw new MethodNotAllowedException("PUT вимагає /api/rooms/{id}");
        }
        Room room = json.readValid(req, Room.class);
        if (!repository.identityOf(room).equals(id)) {
            throw new BadRequestException("Ідентифікатор у тілі запиту не збігається з параметром шляху");
        }
        if (!repository.replace(room)) {
            throw new NotFoundException("Кімнату не знайдено: " + id);
        }
        json.write(resp, 200, room);
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String id = PathParser.identityFrom(req.getPathInfo());
        if (id == null) {
            throw new MethodNotAllowedException("DELETE вимагає /api/rooms/{id}");
        }
        if (!repository.removeByIdentity(id)) {
            throw new NotFoundException("Кімнату не знайдено: " + id);
        }
        resp.setStatus(204);
    }

    private static String encodeSegment(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}