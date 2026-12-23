# Socket Chat

A public chat room for the console, built directly on TCP sockets.

- Usernames are unique. The server asks again if a name is empty or taken.
- New users first receive the last 100 messages, which are kept in a ring buffer.
- Blocked words are masked, also inside longer words: `sta` becomes `s**`. The list is in `ChatServer`.
- Everyone sees when a user joins or leaves.
- The server handles up to 10 clients at once. Others wait until a place is free.

## Run

Start the server:

```bash
mvn -q compile exec:java
```

Start one or more clients in other terminals. Type `exit` to leave.

```bash
mvn -q compile exec:java -Dexec.mainClass=coursework.chat.ChatClient
```

Run the tests with `mvn test`.

## Settings

Nothing to fill in. The server uses port 12345, set in `ChatProtocol`.
