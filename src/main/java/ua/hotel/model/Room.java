package ua.hotel.model;

import ua.common.BaseEntity;
import ua.hotel.util.HotelUtils;
import ua.hotel.util.PriceMatchesRoomType;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@PriceMatchesRoomType
public class Room extends BaseEntity implements Comparable<Room> {

    @Positive(message = "Номер кімнати має бути більше нуля")
    private final int roomNumber;

    @NotNull(message = "Тип кімнати обов'язковий")
    private final RoomType roomType;

    @Positive(message = "Ціна за ніч має бути більше нуля")
    private double pricePerNight;

    @JsonCreator
    public Room(@JsonProperty("roomNumber") int roomNumber,
                @JsonProperty("roomType") RoomType roomType,
                @JsonProperty("pricePerNight") double pricePerNight) {
        super();
        this.roomNumber = roomNumber;
        this.roomType = roomType;
        this.pricePerNight = pricePerNight;
    }

    @JsonIgnore
    public String identity() {
        return String.valueOf(roomNumber);
    }

    @Override
    public int compareTo(Room other) {
        return Integer.compare(this.roomNumber, other.roomNumber);
    }

    public int getRoomNumber() {
        return roomNumber;
    }

    public RoomType getRoomType() {
        return roomType;
    }

    public double getPricePerNight() {
        return pricePerNight;
    }

    public final void setPricePerNight(double pricePerNight) {
        this.pricePerNight = HotelUtils.requirePositive(pricePerNight, "Price per night");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Room room = (Room) o;
        return roomNumber == room.roomNumber;
    }

    @Override
    public int hashCode() {
        return Objects.hash(roomNumber);
    }

    @Override
    public String toString() {
        return "Room{" + "roomNumber=" + roomNumber + ", roomType=" + roomType
                + ", pricePerNight=" + pricePerNight + ", createdAt=" + createdAt + '}';
    }
}