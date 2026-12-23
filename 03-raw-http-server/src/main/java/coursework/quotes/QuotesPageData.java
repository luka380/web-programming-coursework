package coursework.quotes;

import java.util.List;

/** Everything the quotes page needs, returned as one JSON object. */
record QuotesPageData(String quoteOfTheDay, List<Quote> quotes) {
}
