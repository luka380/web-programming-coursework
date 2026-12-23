package coursework.chat;

/** Values that the server and the client must agree on. */
final class ChatProtocol {
    static final int PORT = 12345;
    static final int MAX_USERNAME_LENGTH = 20;
    static final int MAX_MESSAGE_LENGTH = 500;

    // The client answers these three lines with a username.
    static final String USERNAME_PROMPT = "Enter your username:";
    static final String USERNAME_INVALID = "Use 1 to " + MAX_USERNAME_LENGTH
            + " letters, digits, dots, dashes or underscores. Please choose a different username:";
    static final String USERNAME_TAKEN = "Username is already taken. Please choose a different one:";

    static final String WELCOME_PREFIX = "Welcome, ";
    static final String CHAT_FULL = "The chat is full. You can join as soon as someone leaves.";
    static final String TRY_LATER = "Too many people are waiting. Please try again later.";
    static final String REGISTRATION_TIMEOUT = "No username was given in time.";
    static final String MESSAGE_TOO_LONG = "Your message was not sent. It can have at most "
            + MAX_MESSAGE_LENGTH + " characters.";
    static final String EXIT_COMMAND = "exit";

    private ChatProtocol() {
    }

    static boolean asksForUsername(String serverMessage) {
        return serverMessage.equals(USERNAME_PROMPT)
                || serverMessage.equals(USERNAME_INVALID)
                || serverMessage.equals(USERNAME_TAKEN);
    }
}
