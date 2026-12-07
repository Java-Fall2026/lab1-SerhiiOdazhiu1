package ua.hotel.util;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Constraint(validatedBy = PriceMatchesRoomTypeValidator.class)
@Target({ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface PriceMatchesRoomType {

    String message() default "Ціна не відповідає мінімальній для типу кімнати";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}