package coursework.quotes;

import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;

/** Finds the handler for a request by its path and method. */
class Router implements HttpHandler {
    private final Map<String, Map<String, HttpHandler>> routes = new TreeMap<>();

    Router add(String method, String path, HttpHandler handler) {
        routes.computeIfAbsent(path, key -> new TreeMap<>()).put(method, handler);
        return this;
    }

    @Override
    public HttpResponse handle(HttpRequest request) throws IOException {
        Map<String, HttpHandler> methods = routes.get(request.path());
        if (methods == null) {
            return HttpResponse.error(404, "Page not found");
        }
        HttpHandler handler = methods.get(request.method());
        if (handler == null) {
            HttpResponse response = HttpResponse.error(405, "Method not allowed");
            response.setHeader("Allow", String.join(", ", methods.keySet()));
            return response;
        }
        return handler.handle(request);
    }
}
