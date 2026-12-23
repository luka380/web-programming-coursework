package coursework.blog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.glassfish.grizzly.http.server.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/** Runs the real server against a temporary PostgreSQL database in Docker. */
@Timeout(20)
class BlogApiTest {
    private static final String PASSWORD = "correct horse";
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine")
            .withCopyFileToContainer(MountableFile.forHostPath("../database/schema.sql"),
                    "/docker-entrypoint-initdb.d/schema.sql");
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    private static Config config;
    private static Database database;
    private static HttpServer server;

    @BeforeAll
    static void startServer() throws IOException, SQLException {
        POSTGRES.start();
        config = new Config(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword(),
                "x".repeat(32), freePort());
        database = new Database(config);
        server = Main.start(config);
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.shutdownNow();
        }
        POSTGRES.stop();
    }

    @BeforeEach
    void createUsers() throws SQLException {
        execute("TRUNCATE users, posts, comments RESTART IDENTITY");
        UserRepository users = new UserRepository(database);
        assertTrue(users.create("ana", Passwords.hash(PASSWORD)));
        assertTrue(users.create("bob", Passwords.hash(PASSWORD)));
        assertFalse(users.create("ana", Passwords.hash("another password")));
    }

    @Test
    void refusesWrongCredentials() throws Exception {
        for (String body : List.of(
                "{\"username\": \"ana\", \"password\": \"wrong\"}",
                "{\"username\": \"nobody\", \"password\": \"correct horse\"}",
                "{\"username\": \"ana\\u0000\", \"password\": \"correct horse\"}")) {
            HttpResponse<String> response = post("/login", null, body);
            assertEquals(401, response.statusCode());
            assertEquals("Invalid credentials", message(response));
        }
        for (String body : List.of("", "{", "null", "{\"username\": \"ana\"}", "{\"username\": {}}")) {
            HttpResponse<String> response = post("/login", null, body);
            assertEquals(400, response.statusCode(), body);
            assertFalse(message(response).isBlank());
        }
    }

    @Test
    void requiresLogin() throws Exception {
        assertEquals(401, get("/posts", null).statusCode());
        assertEquals(401, get("/posts/1", null).statusCode());
        assertEquals(401, get("/posts", "not-a-token").statusCode());
        assertEquals(401, get("/posts", new Tokens("y".repeat(32)).create("ana")).statusCode());
        assertEquals(401, post("/posts", null, "{\"title\": \"a\", \"content\": \"b\"}").statusCode());
        assertEquals(401, post("/posts/1/comments", null, "{\"content\": \"b\"}").statusCode());
    }

    @Test
    void usersWritePostsAndComments() throws Exception {
        String ana = login("ana");
        String bob = login("bob");
        assertEquals("[]", get("/posts", ana).body());

        // The author always comes from the token, whatever the request says.
        JsonObject first = object(post("/posts", ana,
                "{\"title\": \"Prvi članak\", \"content\": \"<b>Zdravo</b>\", \"author\": \"bob\", \"id\": 50}"));
        post("/posts", bob, "{\"title\": \"Second\", \"content\": \"Text\"}");
        JsonObject comment = object(post("/posts/1/comments", bob, "{\"content\": \"Nice\", \"author\": \"ana\"}"));

        assertEquals(1, first.getInt("id"));
        assertEquals("ana", first.getString("author"));
        assertEquals("bob", comment.getString("author"));
        Duration age = Duration.between(Instant.parse(first.getString("date")), Instant.now());
        assertTrue(age.abs().compareTo(Duration.ofMinutes(1)) < 0);

        JsonArray posts = Json.createReader(new StringReader(get("/posts", ana).body())).readArray();
        assertEquals("Second", posts.getJsonObject(0).getString("title"));
        assertEquals("Prvi članak", posts.getJsonObject(1).getString("title"));
        assertEquals("Nice", posts.getJsonObject(1).getJsonArray("comments").getJsonObject(0).getString("content"));
        assertEquals(posts.getJsonObject(1), object(get("/posts/1", ana)));
    }

    @Test
    void refusesInvalidPostsAndComments() throws Exception {
        String token = login("ana");
        post("/posts", token, "{\"title\": \"a\", \"content\": \"b\"}");

        for (String body : List.of("", "null", "{", "{\"title\": \" \", \"content\": \"b\"}", "{\"title\": \"a\"}",
                "{\"title\": \"a\\u0000\", \"content\": \"b\"}",
                "{\"title\": \"" + "a".repeat(101) + "\", \"content\": \"b\"}",
                "{\"title\": \"a\", \"content\": \"" + "b".repeat(5_001) + "\"}")) {
            assertEquals(400, post("/posts", token, body).statusCode(), body);
        }
        for (String body : List.of("", "{\"content\": \" \"}", "{\"content\": \"" + "c".repeat(501) + "\"}")) {
            assertEquals(400, post("/posts/1/comments", token, body).statusCode(), body);
        }
        HttpRequest.Builder chunked = request("/posts", token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.fromPublisher(HttpRequest.BodyPublishers.ofString("{}")));
        assertEquals(411, send(chunked).statusCode());
        assertEquals(413, post("/posts", token, " ".repeat(65_537)).statusCode());
        assertEquals(1, Json.createReader(new StringReader(get("/posts", token).body())).readArray().size());
    }

    @Test
    void errorsAreAlwaysJson() throws Exception {
        String token = login("ana");

        assertEquals("Post not found", message(get("/posts/9", token)));
        assertEquals("Post not found", message(post("/posts/9/comments", token, "{\"content\": \"c\"}")));
        assertEquals("Not Found", message(get("/posts/abc", token)));
        assertEquals("Not Found", message(get("/missing", token)));
        HttpResponse<String> response = send(request("/posts/1", token).DELETE());
        assertEquals(405, response.statusCode());
        assertEquals("Method Not Allowed", message(response));
    }

    @Test
    void keepsConnectionOpenWhenClientOffersHttp2() throws IOException {
        // The JSON ends too early, so a server that does not respect Content-Length would wait for the rest.
        String body = "{";
        String request = "POST /api/login HTTP/1.1\r\nHost: localhost\r\nContent-Type: application/json\r\n"
                + "Connection: Upgrade, HTTP2-Settings\r\nUpgrade: h2c\r\nHTTP2-Settings: AAEAAEAAAAIAAAAB\r\n"
                + "Content-Length: ";
        try (Socket socket = new Socket("localhost", config.port())) {
            socket.setSoTimeout(5_000);
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

            // Unknown credentials get a response that leaves the connection open.
            String credentials = "{\"username\": \"nobody\", \"password\": \"wrong\"}";
            for (int i = 0; i < 2; i++) {
                send(socket, request + credentials.length() + "\r\n\r\n" + credentials);
                assertEquals("HTTP/1.1 401 Unauthorized", readResponse(in).getFirst());
            }
            send(socket, request + body.length() + "\r\n\r\n" + body);
            List<String> last = readResponse(in);
            assertEquals("HTTP/1.1 400 Bad Request", last.getFirst());
            // A server that closes the connection has to say so, or the client could use it again.
            assertTrue(last.contains("Connection: close"));
        }
    }

    @Test
    void deletedUserCannotPost() throws Exception {
        String token = login("ana");
        execute("DELETE FROM users WHERE username = 'ana'");

        assertEquals(401, post("/posts", token, "{\"title\": \"a\", \"content\": \"b\"}").statusCode());
    }

    @Test
    void doesNotStartWithoutTheDatabase() {
        Config wrong = new Config(config.databaseUrl(), config.databaseUser(), "wrong", config.jwtSecret(), 0);

        assertThrows(SQLException.class, () -> Main.start(wrong));
    }

    private static String login(String username) throws Exception {
        HttpResponse<String> response =
                post("/login", null, "{\"username\": \"" + username + "\", \"password\": \"" + PASSWORD + "\"}");
        assertEquals(200, response.statusCode());
        return object(response).getString("token");
    }

    private static HttpResponse<String> get(String path, String token) throws Exception {
        return send(request(path, token));
    }

    private static HttpResponse<String> post(String path, String token, String body) throws Exception {
        return send(request(path, token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)));
    }

    private static HttpRequest.Builder request(String path, String token) {
        HttpRequest.Builder request =
                HttpRequest.newBuilder(URI.create("http://localhost:" + config.port() + "/api" + path));
        return token == null ? request : request.header("Authorization", "Bearer " + token);
    }

    private static HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void send(Socket socket, String request) throws IOException {
        socket.getOutputStream().write(request.getBytes(StandardCharsets.UTF_8));
    }

    /** Returns the status line and headers, and skips the body. */
    private static List<String> readResponse(BufferedReader in) throws IOException {
        List<String> head = new ArrayList<>();
        int length = 0;
        String line;
        while ((line = in.readLine()) != null && !line.isEmpty()) {
            head.add(line);
            if (line.startsWith("Content-Length: ")) {
                length = Integer.parseInt(line.substring("Content-Length: ".length()));
            }
        }
        assertFalse(head.isEmpty(), "The server closed the connection without an answer");
        assertEquals(length, in.read(new char[length], 0, length));
        return head;
    }

    private static JsonObject object(HttpResponse<String> response) {
        return Json.createReader(new StringReader(response.body())).readObject();
    }

    private static String message(HttpResponse<String> response) {
        return object(response).getString("message");
    }

    private static void execute(String sql) throws SQLException {
        try (Connection connection = database.connect(); Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
