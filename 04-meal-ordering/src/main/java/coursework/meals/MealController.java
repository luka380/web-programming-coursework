package coursework.meals;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Request handlers. {@link Router} finds them through their mapping annotations. */
class MealController {
    private static final List<String> DAYS = List.of("ponedeljak", "utorak", "sreda", "cetvrtak", "petak");

    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<String, List<String>> menu = new LinkedHashMap<>();
    private final String orderPage = Resources.read("/pages/order.html");
    private final String confirmationPage = Resources.read("/pages/confirmation.html");
    private final String summaryPage = Resources.read("/pages/summary.html");
    private final byte[] adminPassword;
    private final Collection<Visitor> visitors;

    MealController(String adminPassword, Collection<Visitor> visitors) {
        this.adminPassword = adminPassword.getBytes(StandardCharsets.UTF_8);
        this.visitors = visitors;
        DAYS.forEach(day -> menu.put(day, Resources.read("/menu/" + day + ".txt").lines().toList()));
    }

    @GetMapping("/")
    void landingPage(HttpServletRequest request, HttpServletResponse response, Visitor visitor) throws IOException {
        sendHtml(response, visitor.hasOrdered() ? confirmationPage : orderPage);
    }

    @GetMapping("/odabrana-jela")
    void summaryPage(HttpServletRequest request, HttpServletResponse response, Visitor visitor) throws IOException {
        String password = request.getParameter("lozinka");
        if (password == null || !isAdminPassword(password)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        visitor.grantAdmin();
        sendHtml(response, summaryPage);
    }

    @GetMapping("/data/availableFood")
    void availableFood(HttpServletRequest request, HttpServletResponse response, Visitor visitor) throws IOException {
        sendJson(response, menu);
    }

    @GetMapping("/data/chosenFood")
    void chosenFood(HttpServletRequest request, HttpServletResponse response, Visitor visitor) throws IOException {
        sendJson(response, visitor.order());
    }

    @GetMapping("/data/analytics")
    void analytics(HttpServletRequest request, HttpServletResponse response, Visitor visitor) throws IOException {
        if (!visitor.isAdmin()) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        sendJson(response, countOrders());
    }

    @PostMapping("/data/save")
    void saveOrder(HttpServletRequest request, HttpServletResponse response, Visitor visitor) throws IOException {
        if (visitor.hasOrdered()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        Map<String, String> order = new LinkedHashMap<>();
        for (String day : DAYS) {
            String meal = request.getParameter(day);
            if (meal == null || !menu.get(day).contains(meal)) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }
            order.put(day, meal);
        }
        visitor.placeOrder(order);
        response.sendRedirect("/");
    }

    @PostMapping("/data/reset")
    void reset(HttpServletRequest request, HttpServletResponse response, Visitor visitor) {
        if (!visitor.isAdmin()) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        visitors.forEach(Visitor::clearOrder);
    }

    /** Counts how many times each meal was ordered. Every day is present, even without orders. */
    private Map<String, Map<String, Integer>> countOrders() {
        Map<String, Map<String, Integer>> counts = new LinkedHashMap<>();
        DAYS.forEach(day -> counts.put(day, new TreeMap<>()));
        for (Visitor visitor : visitors) {
            visitor.order().forEach((day, meal) -> counts.get(day).merge(meal, 1, Integer::sum));
        }
        return counts;
    }

    private boolean isAdminPassword(String password) {
        // Constant-time comparison, so response time does not reveal how much of a guess is correct.
        return MessageDigest.isEqual(password.getBytes(StandardCharsets.UTF_8), adminPassword);
    }

    private void sendJson(HttpServletResponse response, Object value) throws IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().print(mapper.writeValueAsString(value));
    }

    private static void sendHtml(HttpServletResponse response, String page) throws IOException {
        response.setContentType("text/html;charset=UTF-8");
        response.getWriter().print(page);
    }
}
