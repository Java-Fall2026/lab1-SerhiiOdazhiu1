package ua.hotel.api;

public class UnsupportedMediaTypeException extends ApiException {
    public UnsupportedMediaTypeException(String message) {
        super(415, "Unsupported Media Type", message);
    }
}