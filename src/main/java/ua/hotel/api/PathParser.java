package ua.hotel.api;

public final class PathParser {

    private PathParser() {
    }

    /**
     * Returns the identity segment after /api/{entity}/, or null if the path has no identity.
     */
    public static String identityFrom(String pathInfo) {
        if (pathInfo == null || pathInfo.isEmpty() || pathInfo.equals("/")) {
            return null;
        }
        String rest = pathInfo.startsWith("/") ? pathInfo.substring(1) : pathInfo;
        if (rest.isEmpty()) {
            return null;
        }
        if (rest.contains("/")) {
            throw new NotFoundException("Path has too many segments: " + pathInfo);
        }
        return rest;
    }
}