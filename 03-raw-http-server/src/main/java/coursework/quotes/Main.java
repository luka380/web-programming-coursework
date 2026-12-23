package coursework.quotes;

import java.io.IOException;
import java.util.List;
import java.util.Scanner;

/** Controls both servers from the console. */
public class Main {
    private static final int QUOTES_PORT = 8088;
    private static final int QUOTE_OF_THE_DAY_PORT = 8089;

    public static void main(String[] args) throws IOException {
        List<HttpServer> servers = List.of(
                new HttpServer(QUOTES_PORT, new QuoteService(QUOTE_OF_THE_DAY_PORT)),
                new HttpServer(QUOTE_OF_THE_DAY_PORT, new QuoteOfTheDayService(QUOTES_PORT)));

        System.out.println("Commands: start, stop, exit");
        System.out.println("The page is at http://localhost:" + QUOTES_PORT + "/quotes once the servers are started");

        Scanner scanner = new Scanner(System.in);
        while (scanner.hasNextLine()) {
            switch (scanner.nextLine().strip()) {
                case "start" -> start(servers);
                case "stop" -> {
                    for (HttpServer server : servers) {
                        server.stop();
                    }
                }
                case "exit" -> {
                    stopRunning(servers);
                    return;
                }
                default -> System.out.println("Unknown command");
            }
        }
    }

    private static void start(List<HttpServer> servers) throws IOException {
        try {
            for (HttpServer server : servers) {
                server.start();
            }
        } catch (IOException e) {
            System.out.println(e.getMessage());
            stopRunning(servers);
        }
    }

    private static void stopRunning(List<HttpServer> servers) throws IOException {
        for (HttpServer server : servers) {
            if (server.isRunning()) {
                server.stop();
            }
        }
    }
}
