# Raw HTTP Server

A small quotes website on an HTTP server written from scratch with `ServerSocket`. No web framework is used. Jackson handles only the JSON.

Two services run side by side and talk to each other over HTTP:

- **Quotes** (port 8088) serves the page and stores quotes in memory.
- **Quote of the day** (port 8089) picks a random saved quote and returns the same one for five requests before choosing again.

| Request | Service | Result |
| --- | --- | --- |
| `GET /quotes` | Quotes | The web page |
| `GET /quotesData` | Quotes | All quotes and the quote of the day, as JSON |
| `POST /save-quote` | Quotes | Saves `{"author": "...", "quote": "..."}` and redirects to the page |
| `GET /quotesInternal` | Quotes | All quotes, used by the other service |
| `GET /quote-of-the-day` | Quote of the day | One quote |

## Run

```bash
mvn -q compile exec:java
```

Type `start`, then open <http://localhost:8088/quotes>. The other commands are `stop` and `exit`.

Run the tests with `mvn test`.

## Settings

Nothing to fill in. The ports are set in `Main`.
