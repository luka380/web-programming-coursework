package coursework.quotes;

record Quote(String author, String quote) {
    boolean isComplete() {
        return author != null && !author.isBlank() && quote != null && !quote.isBlank();
    }
}
