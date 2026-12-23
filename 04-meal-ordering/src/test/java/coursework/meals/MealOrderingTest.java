package coursework.meals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.startup.Tomcat;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Starts the real server. Every {@link Browser} has its own cookies, like a separate visitor. */
class MealOrderingTest {
    private static final String PASSWORD = "test-password-ž";

    private Tomcat tomcat;
    private String address;

    @BeforeEach
    void startServer() throws LifecycleException {
        tomcat = Main.start(0, PASSWORD);
        address = "http://localhost:" + tomcat.getConnector().getLocalPort();
    }

    @AfterEach
    void stopServer() throws LifecycleException {
        tomcat.stop();
        tomcat.destroy();
    }

    @Test
    void visitorOrdersOnce() throws Exception {
        Browser visitor = new Browser();
        assertTrue(visitor.get("/").body().contains("Choose a meal for every day"));
        Map<String, String> order = visitor.firstMealOfEveryDay();
        assertEquals(5, order.size());

        HttpResponse<String> saved = visitor.post("/order", order);

        assertEquals(302, saved.statusCode());
        assertTrue(visitor.get("/").body().contains("Your meals for the week are ordered"));
        assertEquals(new ObjectMapper().valueToTree(order).toString(), visitor.json("/data/order").toString());
        assertEquals(409, visitor.post("/order", order).statusCode());
    }

    @Test
    void refusesIncompleteAndUnknownMeals() throws Exception {
        Browser visitor = new Browser();
        Map<String, String> order = visitor.firstMealOfEveryDay();

        order.put("friday", "<script>");
        assertEquals(400, visitor.post("/order", order).statusCode());
        order.remove("friday");
        assertEquals(400, visitor.post("/order", order).statusCode());
        assertEquals(400, visitor.post("/order", Map.of()).statusCode());
        assertEquals("{}", visitor.json("/data/order").toString());
    }

    @Test
    void administratorSeesAndResetsOrders() throws Exception {
        Browser first = new Browser();
        Browser second = new Browser();
        Map<String, String> order = first.firstMealOfEveryDay();
        first.post("/order", order);
        second.post("/order", order);

        Browser admin = new Browser();
        assertTrue(admin.get("/admin").body().contains("Administrator login"));
        assertEquals(302, admin.login(PASSWORD).statusCode());
        assertTrue(admin.get("/admin").body().contains("Order summary"));
        JsonNode summary = admin.json("/admin/data/summary");
        order.forEach((day, meal) -> assertEquals(2, summary.get(day).get(meal).asInt()));

        assertEquals(302, admin.post("/admin/reset", Map.of()).statusCode());
        assertEquals("{}", admin.json("/admin/data/summary").get("monday").toString());
        assertEquals(302, first.post("/order", order).statusCode(), "Visitors can order again after a reset");

        admin.post("/admin/logout", Map.of());
        assertEquals(403, admin.get("/admin/data/summary").statusCode());
    }

    @Test
    void visitorsCannotUseAdministratorFunctions() throws Exception {
        Browser visitor = new Browser();
        visitor.post("/order", visitor.firstMealOfEveryDay());

        assertEquals(403, visitor.get("/admin/data/summary").statusCode());
        assertEquals(403, visitor.post("/admin/reset", Map.of()).statusCode());
        assertEquals(403, visitor.login("wrong").statusCode());
        assertEquals(403, visitor.post("/admin/login", Map.of()).statusCode());
        assertEquals(403, visitor.get("/admin/data/summary").statusCode());
        assertTrue(visitor.get("/").body().contains("Your meals for the week are ordered"));
    }

    @Test
    void passwordIsNotAcceptedInTheAddress() throws Exception {
        String password = URLEncoder.encode(PASSWORD, StandardCharsets.UTF_8);
        Browser visitor = new Browser();

        assertEquals(404, visitor.get("/admin/login?password=" + password).statusCode());
        assertEquals(400, visitor.post("/admin/login?password=" + password, Map.of()).statusCode());
        assertTrue(visitor.get("/admin?password=" + password).body().contains("Administrator login"));
    }

    @Test
    void refusesFormsFromOtherWebsites() throws Exception {
        Browser visitor = new Browser();
        Map<String, String> order = visitor.firstMealOfEveryDay();

        assertEquals(403, visitor.post("/order", order, "Origin", "https://example.com").statusCode());
        assertEquals(403, visitor.post("/order", order, "Origin", "null").statusCode());
        assertEquals(302, visitor.post("/order", order, "Origin", address).statusCode());
    }

    @Test
    void readingPagesDoesNotStartASession() throws Exception {
        for (String path : new String[] {"/", "/admin", "/data/menu", "/data/order", "/missing"}) {
            assertFalse(new Browser().get(path).headers().firstValue("Set-Cookie").isPresent(), path);
        }
    }

    @Test
    void answersUnknownPathsAndBusyPort() throws Exception {
        HttpResponse<String> missing = new Browser().get("/missing");
        assertEquals(404, missing.statusCode());
        assertTrue(missing.body().contains("There is no such page."));

        int port = tomcat.getConnector().getLocalPort();
        assertThrows(LifecycleException.class, () -> Main.start(port, PASSWORD));
    }

    private class Browser {
        private final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();

        HttpResponse<String> get(String path) throws IOException, InterruptedException {
            return send(HttpRequest.newBuilder(URI.create(address + path)).GET());
        }

        JsonNode json(String path) throws IOException, InterruptedException {
            return new ObjectMapper().readTree(get(path).body());
        }

        HttpResponse<String> post(String path, Map<String, String> form, String... headers)
                throws IOException, InterruptedException {
            String body = form.entrySet().stream()
                    .map(field -> field.getKey() + "=" + URLEncoder.encode(field.getValue(), StandardCharsets.UTF_8))
                    .collect(Collectors.joining("&"));
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(address + path))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body));
            if (headers.length > 0) {
                request.headers(headers);
            }
            return send(request);
        }

        HttpResponse<String> login(String password) throws IOException, InterruptedException {
            return post("/admin/login", Map.of("password", password));
        }

        Map<String, String> firstMealOfEveryDay() throws IOException, InterruptedException {
            Map<String, String> order = new LinkedHashMap<>();
            json("/data/menu").fields()
                    .forEachRemaining(day -> order.put(day.getKey(), day.getValue().get(0).asText()));
            return order;
        }

        private HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
