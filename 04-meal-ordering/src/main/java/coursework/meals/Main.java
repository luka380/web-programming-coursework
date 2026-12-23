package coursework.meals;

import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.startup.Tomcat;

/** Starts the application in an embedded Tomcat server. */
public class Main {
    private static final int PORT = 8077;
    private static final String PASSWORD_VARIABLE = "MEAL_ADMIN_PASSWORD";

    public static void main(String[] args) throws LifecycleException {
        String adminPassword = System.getenv(PASSWORD_VARIABLE);
        if (adminPassword == null || adminPassword.isBlank()) {
            System.err.println("Set the " + PASSWORD_VARIABLE + " environment variable before starting. See README.md.");
            System.exit(1);
        }

        Tomcat tomcat = new Tomcat();
        tomcat.setBaseDir("target/tomcat");
        tomcat.setPort(PORT);
        tomcat.getConnector();

        Context context = tomcat.addContext("", null);
        Tomcat.addServlet(context, "router", new Router(adminPassword));
        context.addServletMappingDecoded("/", "router");

        tomcat.start();
        System.out.println("Meal ordering is running at http://localhost:" + PORT + "/");
        tomcat.getServer().await();
    }
}
