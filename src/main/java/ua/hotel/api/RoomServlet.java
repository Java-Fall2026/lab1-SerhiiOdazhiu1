package ua.hotel.api;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ua.hotel.model.Room;
import ua.hotel.util.DuplicateIdentityException;
import ua.hotel.util.RoomRepository;
import java.util.LinkedHashMap;
import java.io.IOException;
import java.util.List;
import ua.hotel.model.RoomType;
import ua.hotel.util.SortOrder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Map;


public class RoomServlet extends HttpServlet {

    private final RoomRepository repository;
    private final JsonSupport json;
    private static final Map<String, Comparator<Room>> SORTS = Map.of(
            "price", Comparator.comparingDouble(Room::getPricePerNight),
            "number", Comparator.comparingInt(Room::getRoomNumber),
            "type", Comparator.comparing(Room::getRoomType));

    public RoomServlet(RoomRepository repository, JsonSupport json) {
        this.repository = repository;
        this.json = json;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String id = PathParser.identityFrom(req.getPathInfo());
        if ("stats".equals(id)) {
            json.write(resp, 200, roomStats());
            return;
        }
        if (id != null) {
            Room room = repository.findByIdentity(id)
                    .orElseThrow(() -> new NotFoundException("Room not found: " + id));
            json.write(resp, 200, room);
            return;
        }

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
            throw new BadRequestException("Unknown sort: " + sort + ", allowed: " + SORTS.keySet());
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
            throw new BadRequestException("Unknown order: " + order + ", allowed: ASC, DESC");
        }
    }

    private static RoomType parseRoomType(String type) {
        try {
            return RoomType.valueOf(type.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Unknown room type: " + type);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (PathParser.identityFrom(req.getPathInfo()) != null) {
            throw new MethodNotAllowedException("POST is allowed only on /api/rooms");
        }
        Room room = json.readValid(req, Room.class);
        try {
            repository.add(room);
        } catch (DuplicateIdentityException e) {
            throw new ConflictException(e.getMessage());
        }
        resp.setHeader("Location", req.getContextPath() + "/api/rooms/" + repository.identityOf(room));
        json.write(resp, 201, room);
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String id = PathParser.identityFrom(req.getPathInfo());
        if (id == null) {
            throw new MethodNotAllowedException("PUT requires /api/rooms/{id}");
        }
        Room room = json.readValid(req, Room.class);
        if (!repository.identityOf(room).equals(id)) {
            throw new BadRequestException("Identity in body does not match path");
        }
        if (!repository.replace(room)) {
            throw new NotFoundException("Room not found: " + id);
        }
        json.write(resp, 200, room);
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String id = PathParser.identityFrom(req.getPathInfo());
        if (id == null) {
            throw new MethodNotAllowedException("DELETE requires /api/rooms/{id}");
        }
        if (!repository.removeByIdentity(id)) {
            throw new NotFoundException("Room not found: " + id);
        }
        resp.setStatus(204);
    }
}