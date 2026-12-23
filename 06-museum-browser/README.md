# Museum Browser

Browses the collection of the Metropolitan Museum of Art through its [public API](https://metmuseum.github.io/). Written in plain JavaScript, with Bootstrap for styling.

![Search results for sunflowers, shown as cards with a picture, title and link](docs/search.jpg)

- Pick a department or search the whole collection.
- Results are shown ten per page. Items without a public record are left out, so a page can have fewer. The page number is part of the address, so going back from an item returns to the same page.
- Each item has its own page with a large image.
- API text is added to the page as plain text, never as HTML.
- The API sometimes refuses a request when it is busy. A failed request is repeated once, and if it fails again the page says so.

## Run

Open `index.html` in a browser. There is nothing to install or build, but an internet connection is needed.

## Tests

The tests run the pages against a simulated API. They need Node.js:

```bash
npm ci
npm test
```

## Settings

Nothing to fill in. The API does not need a key.
