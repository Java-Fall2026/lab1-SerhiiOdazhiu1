package ua.hotel.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ua.hotel.util.HotelUtils;

import java.time.LocalDate;

public record Guest(
        @NotBlank(message = "Паспорт не може бути порожнім")
        @Pattern(regexp = "^[A-Z]{2}\\d{6}$", message = "Паспорт має формат двох великих літер і шести цифр")
        String passportNumber,

        @NotBlank(message = "Ім'я не може бути порожнім")
        @Size(max = 50, message = "Ім'я не довше 50 символів")
        String firstName,

        @NotBlank(message = "Прізвище не може бути порожнім")
        @Size(max = 50, message = "Прізвище не довше 50 символів")
        String lastName,

        @NotNull(message = "Дата народження обов'язкова")
        @Past(message = "Дата народження має бути в минулому")
        LocalDate birthDate
) implements Comparable<Guest> {

    public Guest {
        if (passportNumber != null) passportNumber = passportNumber.trim();
        if (firstName != null) firstName = HotelUtils.capitalize(firstName);
        if (lastName != null) lastName = HotelUtils.capitalize(lastName);
    }

    @Override
    public int compareTo(Guest other) {
        return java.util.Comparator.comparing(Guest::passportNumber)
                .thenComparing(Guest::firstName)
                .thenComparing(Guest::lastName)
                .thenComparing(Guest::birthDate)
                .compare(this, other);
    }
}