package ua.hotel.api;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Set;

public final class QueryParams {

    private QueryParams() {}

    /** Перевіряє, що всі передані query-параметри входять до білого списку. */
    public static void requireAllowed(HttpServletRequest req, Set<String> allowed) {
        for (String key : req.getParameterMap().keySet()) {
            if (!allowed.contains(key)) {
                throw new BadRequestException("Невідомий query-параметр: " + key);
            }
        }
    }

    /** Повертає значення параметра або null, якщо воно відсутнє чи порожнє. */
    public static String text(HttpServletRequest req, String name) {
        String value = req.getParameter(name);
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    /** Повертає ціле число >= 0 або значення за замовчуванням. */
    public static int nonNegativeInt(HttpServletRequest req, String name, int defaultValue) {
        String value = text(req, name);
        if (value == null) {
            return defaultValue;
        }
        int number;
        try {
            number = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new BadRequestException("Параметр " + name + " має бути цілим числом");
        }
        if (number < 0) {
            throw new BadRequestException("Параметр " + name + " не може бути від'ємним");
        }
        return number;
    }

    /** Повертає дробове число або null, якщо параметр відсутній. */
    public static Double decimal(HttpServletRequest req, String name) {
        String value = text(req, name);
        if (value == null) {
            return null;
        }
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new BadRequestException("Параметр " + name + " має бути числом");
        }
    }
}