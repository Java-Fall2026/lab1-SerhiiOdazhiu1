package ua.hotel.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

public class JsonSupport {

    private final ObjectMapper mapper;
    private final Validator validator;

    public JsonSupport(ObjectMapper mapper, Validator validator) {
        this.mapper = mapper;
        this.validator = validator;
    }

    public <T> T readValid(HttpServletRequest request, Class<T> type) throws IOException {
        String contentType = request.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("application/json")) {
            throw new UnsupportedMediaTypeException(
                    "Content-Type must be application/json, got: " + contentType);
        }
        T body;
        try {
            body = mapper.readValue(request.getInputStream(), type);
        }  catch (com.fasterxml.jackson.core.JsonProcessingException e) {
        throw new BadRequestException("Malformed JSON body: " + e.getOriginalMessage());

        }
        if (body == null) {
            throw new BadRequestException("Request body is empty");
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
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        mapper.writeValue(response.getOutputStream(), body);
    }
}