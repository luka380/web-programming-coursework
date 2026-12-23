package coursework.meals;

import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.connector.Connector;
import org.apache.catalina.startup.Tomcat;

/** Starts the application in an embedded Tomcat server. */
public class Main {
    private static final int PORT = 8077;
    private static final String PASSWORD_VARIABLE = "MEAL_ADMIN_PASSWORD";

    public static void main(String[] args) {
        String adminPassword = System.getenv(PASSWORD_VARIABLE);
        if (adminPassword == null || adminPassword.isBlank()) {
            fail("Set the " + PASSWORD_VARIABLE + " environment variable before starting. See README.md.");
        }
        try {
            Tomcat tomcat = start(PORT, adminPassword);
            System.out.println("Meal ordering is running at http://localhost:" + PORT + "/");
            tomcat.getServer().await();
        } catch (LifecycleException e) {
            fail("Could not start on port " + PORT + ". Is it already in use?");
        }
    }

    /** Starts the server for this computer only. Port 0 picks a free port. */
    static Tomcat start(int port, String adminPassword) throws LifecycleException {
        Tomcat tomcat = new Tomcat();
        tomcat.setBaseDir("target/tomcat");
        tomcat.setPort(port);
        Connector connector = tomcat.getConnector();
        connector.setProperty("address", "localhost");
        // Otherwise Tomcat keeps running without a connector when the port is in use.
        connector.setThrowOnFailure(true);

        Context context = tomcat.addContext("", null);
        Tomcat.addServlet(context, "router", new Router(adminPassword));
        context.addServletMappingDecoded("/", "router");
        tomcat.start();
        return tomcat;
    }

    private static void fail(String message) {
        System.err.println(message);
        System.exit(1);
    }
}
