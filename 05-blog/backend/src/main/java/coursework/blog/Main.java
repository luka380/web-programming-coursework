package coursework.blog;

import java.io.IOException;
import java.net.URI;
import java.sql.SQLException;
import org.glassfish.grizzly.http.server.CLStaticHttpHandler;
import org.glassfish.grizzly.http.server.HttpServer;
import org.glassfish.jersey.grizzly2.httpserver.GrizzlyHttpServerFactory;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.server.ServerProperties;

/** Serves the REST API under /api and the built frontend under /. */
public class Main {
    public static void main(String[] args) throws InterruptedException {
        Config config = loadConfigOrExit();
        try {
            start(config);
        } catch (SQLException e) {
            exit("Could not connect to the database: " + e.getMessage());
        } catch (IOException e) {
            exit("Could not start on port " + config.port() + ": " + e.getMessage());
        }
        System.out.println("Blog is running at http://localhost:" + config.port() + "/");
        if (Main.class.getResource("/web/index.html") == null) {
            System.out.println("Only the API is available, because the frontend is not built. See README.md.");
        }
        Thread.currentThread().join();
    }

    /** Checks the database connection, then starts the server for this computer only. */
    static HttpServer start(Config config) throws IOException, SQLException {
        Database database = new Database(config);
        database.connect().close();
        Tokens tokens = new Tokens(config.jwtSecret());

        ResourceConfig api = new ResourceConfig()
                .property(ServerProperties.WADL_FEATURE_DISABLE, true)
                .register(new BodyFilter())
                .register(new AuthFilter(tokens))
                .register(new Errors())
                .register(new AuthResource(new UserRepository(database), tokens))
                .register(new PostResource(new PostRepository(database)));

        URI address = URI.create("http://localhost:" + config.port() + "/api/");
        HttpServer server = GrizzlyHttpServerFactory.createHttpServer(address, api, false);
        server.getServerConfiguration()
                .addHttpHandler(new CLStaticHttpHandler(Main.class.getClassLoader(), "web/"), "/");
        server.getListeners().forEach(listener -> listener.registerAddOn(new IgnoreUpgrades()));
        server.start();
        return server;
    }

    static Config loadConfigOrExit() {
        try {
            return Config.from(System.getenv());
        } catch (IllegalStateException e) {
            exit(e.getMessage());
            throw e;
        }
    }

    private static void exit(String message) {
        System.err.println(message);
        System.exit(1);
    }
}
