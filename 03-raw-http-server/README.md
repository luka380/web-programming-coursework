# Raw HTTP Server

A small quotes website on an HTTP server written from scratch with `ServerSocket`. No web framework is used. Jackson handles only the JSON.

![The quotes page with a quote of the day and three saved quotes](docs/quotes.png)

Two services run side by side and talk to each other over HTTP:

- **Quotes** (port 8088) serves the page and stores the newest 1,000 quotes in memory.
- **Quote of the day** (port 8089) picks a random saved quote and returns the same one for five requests before choosing again.

| Request | Service | Result |
| --- | --- | --- |
| `GET /quotes` | Quotes | The web page |
| `GET /quotesData` | Quotes | All quotes and the quote of the day, as JSON |
| `POST /save-quote` | Quotes | Saves `{"author": "...", "quote": "..."}` and redirects to the page. An author can have up to 100 characters and a quote up to 500. |
| `GET /quotesInternal` | Quotes | All quotes, used by the other service |
| `GET /quote-of-the-day` | Quote of the day | One quote, or status 404 if there are none |

The server supports what these pages need, not all of HTTP: one request per connection, bodies with a `Content-Length` of up to 64 KB, and no HTTPS. Anything else gets a matching error status, for example 400 for a malformed request, 408 for one that does not arrive within five seconds, 413 for a large body or 501 for a chunked one. Both services accept connections only from this computer.

## Run

```bash
mvn -q compile exec:java
```

Type `start`, then open <http://localhost:8088/quotes>. The other commands are `stop` and `exit`.

Run the tests with `mvn test`. They start both services and send them real requests, including malformed ones and 300 at once.

## Settings

Nothing to fill in. The ports are set in `Main`.
