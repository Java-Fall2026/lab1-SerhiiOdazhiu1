package ua.hotel.api;

import jakarta.servlet.http.HttpServletRequest;

public final class QueryParams {

    private QueryParams() {}

    /** Returns the parameter value, or null if absent or blank. */
    public static String text(HttpServletRequest req, String name) {
        String value = req.getParameter(name);
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    /** Returns the integer parameter, or the default if absent. Throws 400 for a non-number or a negative value. */
    public static int nonNegativeInt(HttpServletRequest req, String name, int defaultValue) {
        String value = text(req, name);
        if (value == null) {
            return defaultValue;
        }
        int number;
        try {
            number = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new BadRequestException("Parameter " + name + " must be an integer, got: " + value);
        }
        if (number < 0) {
            throw new BadRequestException("Parameter " + name + " must be >= 0, got: " + number);
        }
        return number;
    }

    /** Returns the decimal parameter, or null if absent. Throws 400 for a non-number. */
    public static Double decimal(HttpServletRequest req, String name) {
        String value = text(req, name);
        if (value == null) {
            return null;
        }
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new BadRequestException("Parameter " + name + " must be a number, got: " + value);
        }
    }
}