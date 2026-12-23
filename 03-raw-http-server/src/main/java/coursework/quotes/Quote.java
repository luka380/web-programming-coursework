package coursework.quotes;

record Quote(String author, String quote) {
    static final int MAX_AUTHOR_LENGTH = 100;
    static final int MAX_QUOTE_LENGTH = 500;

    boolean isValid() {
        return isFilledIn(author, MAX_AUTHOR_LENGTH) && isFilledIn(quote, MAX_QUOTE_LENGTH);
    }

    private static boolean isFilledIn(String value, int maxLength) {
        return value != null && !value.isBlank() && value.length() <= maxLength;
    }
}
