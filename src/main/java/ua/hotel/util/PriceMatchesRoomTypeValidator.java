package ua.hotel.util;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import ua.hotel.model.Room;
import ua.hotel.model.RoomType;

public class PriceMatchesRoomTypeValidator implements ConstraintValidator<PriceMatchesRoomType, Room> {

    @Override
    public boolean isValid(Room room, ConstraintValidatorContext context) {
        if (room == null || room.getRoomType() == null) {
            return true; // null is handled by @NotNull on the field
        }
        double minPrice = 500.0 * room.getRoomType().getPriceFactor();
        return room.getPricePerNight() >= minPrice;
    }
}