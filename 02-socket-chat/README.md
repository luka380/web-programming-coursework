# Socket Chat

A public chat room for the console, built directly on TCP sockets.

- Usernames are unique, ignoring letter case. The server asks again if a name is taken, longer than 20 characters or contains anything but letters, digits, dots, dashes and underscores.
- New users first receive the last 100 messages, which are kept in a ring buffer.
- Blocked words are masked, also inside longer words: `sta` becomes `s**`. The list is in `ChatServer`.
- Everyone sees when a user joins or leaves, and all users see messages in the same order.
- A message can have up to 500 characters. Control characters are removed, so nobody can change how another user's terminal looks.
- The server handles up to 10 clients at once. Others are told to wait until a place is free. A client that gives no username within a minute loses its place.
- Every client has its own queue of outgoing messages. A client that stops reading is disconnected and never slows down the others.

## Run

Start the server:

```bash
mvn -q compile exec:java
```

Start one or more clients in other terminals. Type `exit` to leave.

```bash
mvn -q compile exec:java -Dexec.mainClass=coursework.chat.ChatClient
```

To join from another computer, add the address of the server, for example `-Dexec.args="192.168.1.20"`. Messages are not encrypted and there are no passwords, so use it only on a network you trust.

Run the tests with `mvn test`. They start a real server and connect to it over TCP.

## Settings

Nothing to fill in. The server uses port 12345, set in `ChatProtocol`.

| Setting | Where | Default |
| --- | --- | --- |
| Server address | First argument of the client | `localhost` |
