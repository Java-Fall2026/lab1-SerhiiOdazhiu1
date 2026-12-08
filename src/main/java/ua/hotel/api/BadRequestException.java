package ua.hotel.api;

public class BadRequestException extends ApiException {
    public BadRequestException(String message) {
        super(400, "Bad Request", message);
    }
}