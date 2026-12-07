package ua.hotel.util;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import ua.hotel.model.Room;

public class PriceMatchesRoomTypeValidator implements ConstraintValidator<PriceMatchesRoomType, Room> {

    @Override
    public boolean isValid(Room room, ConstraintValidatorContext context) {
        if (room == null || room.getRoomType() == null) {
            return true; // null is handled by @NotNull on the field
        }
        double minPrice = 500.0 * room.getRoomType().getPriceFactor();
        if (room.getPricePerNight() >= minPrice) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(
                        "Ціна не відповідає мінімальній для типу кімнати (мінімум " + minPrice + ")")
                .addPropertyNode("pricePerNight")
                .addConstraintViolation();
        return false;
    }
}