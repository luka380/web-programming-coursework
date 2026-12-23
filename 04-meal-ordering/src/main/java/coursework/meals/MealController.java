package coursework.meals;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Request handlers. {@link Router} finds them through their mapping annotations. */
class MealController {
    private static final List<String> DAYS = List.of("monday", "tuesday", "wednesday", "thursday", "friday");
    // Names of session attributes.
    private static final String VISITOR_ID = "visitorId";
    private static final String ADMIN = "admin";

    private final ObjectMapper mapper = new ObjectMapper();
    private final OrderBook orders = new OrderBook();
    private final Map<String, List<String>> menu = new LinkedHashMap<>();
    private final String orderPage = Resources.read("/pages/order.html");
    private final String confirmationPage = Resources.read("/pages/confirmation.html");
    private final String loginPage = Resources.read("/pages/login.html");
    private final String summaryPage = Resources.read("/pages/summary.html");
    private final String stylesheet = Resources.read("/pages/style.css");
    private final byte[] adminPassword;

    MealController(String adminPassword) {
        this.adminPassword = adminPassword.getBytes(StandardCharsets.UTF_8);
        DAYS.forEach(day -> menu.put(day, Resources.read("/menu/" + day + ".txt").lines().toList()));
    }

    @GetMapping("/")
    void landingPage(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Responses.html(response, orderOf(request).isEmpty() ? orderPage : confirmationPage);
    }

    @GetMapping("/style.css")
    void stylesheet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Responses.send(response, "text/css", stylesheet);
    }

    @GetMapping("/data/menu")
    void menu(HttpServletRequest request, HttpServletResponse response) throws IOException {
        sendJson(response, menu);
    }

    @GetMapping("/data/order")
    void order(HttpServletRequest request, HttpServletResponse response) throws IOException {
        sendJson(response, orderOf(request));
    }

    @PostMapping("/order")
    void saveOrder(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Map<String, String> order = new LinkedHashMap<>();
        for (String day : DAYS) {
            String meal = request.getParameter(day);
            if (meal == null || !menu.get(day).contains(meal)) {
                Responses.error(response, HttpServletResponse.SC_BAD_REQUEST, "Choose a meal from the menu for every day.");
                return;
            }
            order.put(day, meal);
        }
        if (!orders.place(visitorId(request.getSession()), order)) {
            Responses.error(response, HttpServletResponse.SC_CONFLICT, "You have already ordered.");
            return;
        }
        response.sendRedirect("/");
    }

    @GetMapping("/admin")
    void adminPage(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Responses.html(response, isAdmin(request) ? summaryPage : loginPage);
    }

    @PostMapping("/admin/login")
    void login(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // getParameter() also reads the address, but addresses are saved in browser history and logs.
        if (request.getQueryString() != null) {
            Responses.error(response, HttpServletResponse.SC_BAD_REQUEST, "Do not send the password in the address.");
            return;
        }
        String password = request.getParameter("password");
        if (password == null || !isAdminPassword(password)) {
            Responses.error(response, HttpServletResponse.SC_FORBIDDEN, "Wrong password.");
            return;
        }
        request.getSession().setAttribute(ADMIN, true);
        // A new session ID, so that an ID someone else knew before the login is of no use.
        request.changeSessionId();
        response.sendRedirect("/admin");
    }

    @PostMapping("/admin/logout")
    void logout(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.removeAttribute(ADMIN);
        }
        response.sendRedirect("/admin");
    }

    @GetMapping("/admin/data/summary")
    void summary(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (requireAdmin(request, response)) {
            sendJson(response, orders.countMeals(DAYS));
        }
    }

    @PostMapping("/admin/reset")
    void reset(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (requireAdmin(request, response)) {
            orders.clear();
            response.sendRedirect("/admin");
        }
    }

    private Map<String, String> orderOf(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? Map.of() : orders.orderOf(visitorId(session));
    }

    /** Synchronized, so that two requests at once cannot give the same session two different IDs. */
    private synchronized String visitorId(HttpSession session) {
        String id = (String) session.getAttribute(VISITOR_ID);
        if (id == null) {
            id = UUID.randomUUID().toString();
            session.setAttribute(VISITOR_ID, id);
        }
        return id;
    }

    private static boolean requireAdmin(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!isAdmin(request)) {
            Responses.error(response, HttpServletResponse.SC_FORBIDDEN, "Only the administrator can do this.");
            return false;
        }
        return true;
    }

    private static boolean isAdmin(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null && session.getAttribute(ADMIN) != null;
    }

    private boolean isAdminPassword(String password) {
        // Constant-time comparison, so response time does not reveal how much of a guess is correct.
        return MessageDigest.isEqual(password.getBytes(StandardCharsets.UTF_8), adminPassword);
    }

    private void sendJson(HttpServletResponse response, Object value) throws IOException {
        Responses.send(response, "application/json", mapper.writeValueAsString(value));
    }
}
