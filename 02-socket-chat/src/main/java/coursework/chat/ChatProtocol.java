package coursework.chat;

/** Values that the server and the client must agree on. */
final class ChatProtocol {
    static final int PORT = 12345;
    static final String USERNAME_PROMPT = "Enter your username:";
    static final String USERNAME_REJECTED = "Username is empty or already taken. Please choose a different one:";
    static final String WELCOME_PREFIX = "Welcome, ";
    static final String EXIT_COMMAND = "exit";

    private ChatProtocol() {
    }
}
