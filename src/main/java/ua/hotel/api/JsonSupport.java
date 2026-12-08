package ua.hotel.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class JsonSupport {

    private static final String JSON_MEDIA_TYPE = "application/json";
    private static final String JSON_CONTENT_TYPE_HEADER = "application/json; charset=UTF-8";

    private final ObjectMapper mapper;
    private final Validator validator;

    public JsonSupport(ObjectMapper mapper, Validator validator) {
        this.mapper = mapper;
        this.validator = validator;
    }

    public <T> T readValid(HttpServletRequest request, Class<T> type) throws IOException {
        String contentType = request.getContentType();
        String mediaType = contentType == null
                ? ""
                : contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        if (!JSON_MEDIA_TYPE.equals(mediaType)) {
            throw new UnsupportedMediaTypeException(
                    "Непідтримуваний тип вмісту: очікується application/json");
        }

        T body;
        try {
            body = mapper.readValue(request.getInputStream(), type);
        } catch (JsonProcessingException e) {
            throw new BadRequestException("Некоректний формат JSON у тілі запиту");
        }

        if (body == null) {
            throw new BadRequestException("Тіло запиту порожнє");
        }

        Set<ConstraintViolation<T>> violations = validator.validate(body);
        if (!violations.isEmpty()) {
            List<ApiError.Violation> list = violations.stream()
                    .map(v -> new ApiError.Violation(v.getPropertyPath().toString(), v.getMessage()))
                    .toList();
            throw new ValidationFailedException(list);
        }
        return body;
    }

    public <T> void write(HttpServletResponse response, int status, T body) throws IOException {
        response.setStatus(status);
        response.setContentType(JSON_CONTENT_TYPE_HEADER);
        mapper.writeValue(response.getOutputStream(), body);
    }
}