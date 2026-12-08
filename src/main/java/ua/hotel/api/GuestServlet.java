package ua.hotel.api;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ua.hotel.model.Guest;
import ua.hotel.util.DuplicateIdentityException;
import ua.hotel.util.GuestRepository;
import ua.hotel.util.SortOrder;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class GuestServlet extends HttpServlet {

    private static final Map<String, Comparator<Guest>> SORTS = Map.of(
            "lastName", Comparator.comparing(Guest::lastName),
            "birthDate", Comparator.comparing(Guest::birthDate));

    private final GuestRepository repository;
    private final JsonSupport json;

    public GuestServlet(GuestRepository repository, JsonSupport json) {
        this.repository = repository;
        this.json = json;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String id = PathParser.identityFrom(req.getPathInfo());
        if (id != null) {
            Guest guest = repository.findByIdentity(id)
                    .orElseThrow(() -> new NotFoundException("Guest not found: " + id));
            json.write(resp, 200, guest);
            return;
        }

        String sort = QueryParams.text(req, "sort");
        String orderText = QueryParams.text(req, "order");
        String lastNameText = QueryParams.text(req, "lastName");
        String fromText = QueryParams.text(req, "from");
        String toText = QueryParams.text(req, "to");
        int limit = QueryParams.nonNegativeInt(req, "limit", Integer.MAX_VALUE);
        int offset = QueryParams.nonNegativeInt(req, "offset", 0);

        SortOrder order = parseOrder(orderText);
        List<Guest> guests = sort == null
                ? repository.findAllSortedByIdentity(order)
                : repository.findAllSorted(sortBy(sort));
        if (order == SortOrder.DESC && sort != null) {
            guests = new ArrayList<>(guests);
            Collections.reverse(guests);
        }
        if (lastNameText != null) {
            guests = repository.findByLastNameContaining(lastNameText).stream()
                    .filter(guests::contains)
                    .toList();
        }
        if (fromText != null || toText != null) {
            LocalDate from = fromText == null ? LocalDate.MIN : parseDate("from", fromText);
            LocalDate to = toText == null ? LocalDate.MAX : parseDate("to", toText);
            guests = guests.stream()
                    .filter(g -> !g.birthDate().isBefore(from) && !g.birthDate().isAfter(to))
                    .toList();
        }
        List<Guest> page = guests.stream().skip(offset).limit(limit).toList();
        json.write(resp, 200, page);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (PathParser.identityFrom(req.getPathInfo()) != null) {
            throw new MethodNotAllowedException("POST is allowed only on /api/guests");
        }
        Guest guest = json.readValid(req, Guest.class);
        try {
            repository.add(guest);
        } catch (DuplicateIdentityException e) {
            throw new ConflictException(e.getMessage());
        }
        resp.setHeader("Location", req.getContextPath() + "/api/guests/" + repository.identityOf(guest));
        json.write(resp, 201, guest);
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String id = PathParser.identityFrom(req.getPathInfo());
        if (id == null) {
            throw new MethodNotAllowedException("PUT requires /api/guests/{id}");
        }
        Guest guest = json.readValid(req, Guest.class);
        if (!repository.identityOf(guest).equals(id)) {
            throw new BadRequestException("Identity in body does not match path");
        }
        if (!repository.replace(guest)) {
            throw new NotFoundException("Guest not found: " + id);
        }
        json.write(resp, 200, guest);
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String id = PathParser.identityFrom(req.getPathInfo());
        if (id == null) {
            throw new MethodNotAllowedException("DELETE requires /api/guests/{id}");
        }
        if (!repository.removeByIdentity(id)) {
            throw new NotFoundException("Guest not found: " + id);
        }
        resp.setStatus(204);
    }

    private Comparator<Guest> sortBy(String sort) {
        Comparator<Guest> comparator = SORTS.get(sort);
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

    private static LocalDate parseDate(String name, String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("Parameter " + name + " must be a date (yyyy-MM-dd), got: " + value);
        }
    }
}