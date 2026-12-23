package coursework.chat;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Masks blocked words, keeping only their first letter. Matching ignores case. */
class WordFilter {
    private final List<String> blockedWords;

    WordFilter(List<String> blockedWords) {
        this.blockedWords = blockedWords;
    }

    String mask(String message) {
        for (String word : blockedWords) {
            String masked = word.charAt(0) + "*".repeat(word.length() - 1);
            message = Pattern.compile(Pattern.quote(word), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
                    .matcher(message)
                    .replaceAll(Matcher.quoteReplacement(masked));
        }
        return message;
    }
}
