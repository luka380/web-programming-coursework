package coursework.blog;

import java.io.IOException;
import java.net.URI;
import org.glassfish.grizzly.http.server.CLStaticHttpHandler;
import org.glassfish.grizzly.http.server.HttpServer;
import org.glassfish.jersey.grizzly2.httpserver.GrizzlyHttpServerFactory;
import org.glassfish.jersey.server.ResourceConfig;

/** Serves the REST API under /api and the built frontend under /. */
public class Main {
    public static void main(String[] args) throws IOException, InterruptedException {
        Config config = loadConfigOrExit();
        Database database = new Database(config);
        Tokens tokens = new Tokens(config.jwtSecret());

        ResourceConfig api = new ResourceConfig()
                .register(new AuthFilter(tokens))
                .register(new Errors())
                .register(new AuthResource(new UserRepository(database), tokens))
                .register(new PostResource(new PostRepository(database)));

        String address = "http://localhost:" + config.port() + "/";
        HttpServer server = GrizzlyHttpServerFactory.createHttpServer(URI.create(address + "api/"), api, false);
        server.getServerConfiguration()
                .addHttpHandler(new CLStaticHttpHandler(Main.class.getClassLoader(), "web/"), "/");
        server.start();

        System.out.println("Blog is running at " + address);
        Thread.currentThread().join();
    }

    static Config loadConfigOrExit() {
        try {
            return Config.from(System.getenv());
        } catch (IllegalStateException e) {
            System.err.println(e.getMessage());
            System.exit(1);
            throw e;
        }
    }
}
