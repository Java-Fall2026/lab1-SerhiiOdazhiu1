package ua.hotel.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Validator;
import org.eclipse.jetty.ee10.servlet.FilterHolder;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.ee10.servlet.ServletHolder;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import ua.hotel.util.GuestRepository;
import ua.hotel.util.RoomRepository;

import java.util.EnumSet;

public class ApiServer {

    private final int requestedPort;
    private final RoomRepository rooms;
    private final GuestRepository guests;
    private final JsonSupport json;
    private Server server;
    private int actualPort = -1;

    public ApiServer(int port, RoomRepository rooms, GuestRepository guests,
                     ObjectMapper mapper, Validator validator) {
        this.requestedPort = port;
        this.rooms = rooms;
        this.guests = guests;
        this.json = new JsonSupport(mapper, validator);
    }

    public void start() throws Exception {
        server = new Server();
        ServerConnector connector = new ServerConnector(server);
        connector.setPort(requestedPort);
        server.addConnector(connector);

        ServletContextHandler context = new ServletContextHandler();
        context.setContextPath("/");

        FilterHolder logging = new FilterHolder(new LoggingFilter());
        FilterHolder errors = new FilterHolder(new ErrorHandlingFilter(json));
        context.addFilter(logging, "/*", EnumSet.of(DispatcherType.REQUEST));
        context.addFilter(errors, "/*", EnumSet.of(DispatcherType.REQUEST));

        context.addServlet(new ServletHolder(new RoomServlet(rooms, json)), "/api/rooms/*");
        context.addServlet(new ServletHolder(new GuestServlet(guests, json)), "/api/guests/*");
        context.addServlet(new ServletHolder(new FallbackNotFoundServlet()), "/");

        server.setHandler(context);
        server.start();
        actualPort = connector.getLocalPort();
    }

    public void stop() throws Exception {
        if (server != null) {
            server.stop();
        }
    }

    public int port() {
        return actualPort;
    }

    private static final class FallbackNotFoundServlet extends HttpServlet {
        @Override
        protected void service(HttpServletRequest req, HttpServletResponse resp) {
            throw new NotFoundException("Ресурс не знайдено: " + req.getRequestURI());
        }
    }
}