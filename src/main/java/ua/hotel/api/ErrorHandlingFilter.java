package ua.hotel.api;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.hotel.util.DuplicateIdentityException;

import java.io.IOException;
import java.util.List;

public class ErrorHandlingFilter implements Filter {

    private static final Logger log = LoggerFactory.getLogger(ErrorHandlingFilter.class);

    private final JsonSupport json;

    public ErrorHandlingFilter(JsonSupport json) {
        this.json = json;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        try {
            if (!isKnownPath(req.getRequestURI(), req.getContextPath())) {
                throw new NotFoundException("No such resource: " + req.getRequestURI());
            }
            chain.doFilter(request, response);
        } catch (ValidationFailedException e) {
            writeError(req, resp, e.status(), e.error(), e.getMessage(), e.violations());
        } catch (ApiException e) {
            writeError(req, resp, e.status(), e.error(), e.getMessage(), List.of());
        } catch (DuplicateIdentityException e) {
            writeError(req, resp, 409, "Conflict", e.getMessage(), List.of());
        } catch (RuntimeException e) {
            log.error("Unexpected error on {} {}", req.getMethod(), req.getRequestURI(), e);
            writeError(req, resp, 500, "Internal Server Error",
                    "Внутрішня помилка сервера", List.of());
        }
    }

    private static boolean isKnownPath(String uri, String contextPath) {
        String path = uri.substring(contextPath.length());
        return path.equals("/api/rooms") || path.startsWith("/api/rooms/")
                || path.equals("/api/guests") || path.startsWith("/api/guests/");
    }

    private void writeError(HttpServletRequest req, HttpServletResponse resp, int status,
                            String error, String message, List<ApiError.Violation> violations)
            throws IOException {
        if (resp.isCommitted()) {
            return;
        }
        ApiError body = new ApiError(status, error, message, req.getRequestURI(), violations);
        json.write(resp, status, body);
    }
}