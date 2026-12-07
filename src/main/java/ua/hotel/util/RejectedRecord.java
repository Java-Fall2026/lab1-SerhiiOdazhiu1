package ua.hotel.util;

public record RejectedRecord(String source, int recordNumber, String field, String message) {
}