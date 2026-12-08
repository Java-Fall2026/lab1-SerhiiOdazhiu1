package ua.hotel.api;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ua.hotel.model.Guest;
import ua.hotel.util.DuplicateIdentityException;
import ua.hotel.util.GuestRepository;
import ua.hotel.util.SortOrder;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class GuestServlet extends HttpServlet {

    private static final Set<String> ALLOWED_QUERY_PARAMS = Set.of(
            "sort", "order", "lastName", "from", "to", "limit", "offset"
    );

    private static final Set<String> ALLOWED_METHODS = Set.of(
            "GET", "POST", "PUT", "DELETE"
    );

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
        if (id != null) {
            QueryParams.requireAllowed(req, Set.of());
            Guest guest = repository.findByIdentity(id)
                    .orElseThrow(() -> new NotFoundException("Гостя не знайдено: " + id));
            json.write(resp, 200, guest);
            return;
        }

        QueryParams.requireAllowed(req, ALLOWED_QUERY_PARAMS);

        String sort = QueryParams.text(req, "sort");
        String orderText = QueryParams.text(req, "order");
        String lastNameText = QueryParams.text(req, "lastName");
        String fromText = QueryParams.text(req, "from");
        String toText = QueryParams.text(req, "to");
        int limit = QueryParams.nonNegativeInt(req, "limit", Integer.MAX_VALUE);
        int offset = QueryParams.nonNegativeInt(req, "offset", 0);

        LocalDate from = fromText == null ? null : parseDate("from", fromText);
        LocalDate to = toText == null ? null : parseDate("to", toText);

        SortOrder order = parseOrder(orderText);
        List<Guest> guests = sort == null
                ? repository.findAllSortedByIdentity(order)
                : repository.findAllSorted(sortBy(sort));
        if (order == SortOrder.DESC && sort != null) {
            guests = new ArrayList<>(guests);
            Collections.reverse(guests);
        }

        List<List<Guest>> matchedLists = new ArrayList<>();
        if (lastNameText != null) {
            matchedLists.add(repository.findByLastNameContaining(lastNameText));
        }
        if (from != null || to != null) {
            LocalDate effectiveFrom = from == null ? LocalDate.MIN : from;
            LocalDate effectiveTo = to == null ? LocalDate.MAX : to;
            matchedLists.add(repository.findByBirthDateBetween(effectiveFrom, effectiveTo));
        }

        if (!matchedLists.isEmpty()) {
            Set<Guest> intersection = new LinkedHashSet<>(matchedLists.get(0));
            for (int i = 1; i < matchedLists.size(); i++) {
                intersection.retainAll(matchedLists.get(i));
            }
            guests = guests.stream().filter(intersection::contains).toList();
        }

        List<Guest> page = guests.stream().skip(offset).limit(limit).toList();
        json.write(resp, 200, page);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (PathParser.identityFrom(req.getPathInfo()) != null) {
            throw new MethodNotAllowedException("POST дозволено лише для /api/guests");
        }
        Guest guest = json.readValid(req, Guest.class);
        try {
            repository.add(guest);
        } catch (DuplicateIdentityException e) {
            throw new ConflictException("Гість з таким паспортом уже існує");
        }
        String encodedId = encodeSegment(repository.identityOf(guest));
        resp.setHeader("Location", req.getContextPath() + "/api/guests/" + encodedId);
        json.write(resp, 201, guest);
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String id = PathParser.identityFrom(req.getPathInfo());
        if (id == null) {
            throw new MethodNotAllowedException("PUT вимагає /api/guests/{id}");
        }
        Guest guest = json.readValid(req, Guest.class);
        if (!repository.identityOf(guest).equals(id)) {
            throw new BadRequestException("Ідентифікатор у тілі запиту не збігається з параметром шляху");
        }
        if (!repository.replace(guest)) {
            throw new NotFoundException("Гостя не знайдено: " + id);
        }
        json.write(resp, 200, guest);
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String id = PathParser.identityFrom(req.getPathInfo());
        if (id == null) {
            throw new MethodNotAllowedException("DELETE вимагає /api/guests/{id}");
        }
        if (!repository.removeByIdentity(id)) {
            throw new NotFoundException("Гостя не знайдено: " + id);
        }
        resp.setStatus(204);
    }

    private Comparator<Guest> sortBy(String sort) {
        Comparator<Guest> comparator = SORTS.get(sort);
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

    private static LocalDate parseDate(String name, String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("Некоректний формат дати (yyyy-MM-dd) у параметрі " + name);
        }
    }

    private static String encodeSegment(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}