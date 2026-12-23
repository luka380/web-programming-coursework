package coursework.meals;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/** Writes complete responses. */
final class Responses {
    private static final String ERROR_PAGE = Resources.read("/pages/error.html");

    private Responses() {
    }

    static void html(HttpServletResponse response, String page) throws IOException {
        send(response, "text/html", page);
    }

    /** Sends an error page. The message is not escaped, so it must never contain user input. */
    static void error(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        html(response, ERROR_PAGE.replace("{{message}}", message));
    }

    static void send(HttpServletResponse response, String contentType, String body) throws IOException {
        response.setContentType(contentType);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().print(body);
    }
}
