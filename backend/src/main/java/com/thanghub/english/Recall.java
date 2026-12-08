package com.thanghub.english;

import java.util.Locale;
import java.util.regex.Pattern;

/** Whether what was typed is the word of the card. Forgiving about everything that is not the spelling. */
final class Recall {
    private static final Pattern ASIDE = Pattern.compile("\\([^)]*\\)");
    private static final Pattern SPACES = Pattern.compile("[\\s\\u00a0]+");
    private static final Pattern ENDING = Pattern.compile("[.!?,;:]+$");

    private Recall() {}

    static boolean matches(String word, String typed) {
        String answer = plain(typed);
        return !answer.isEmpty() && answer.equals(plain(word));
    }

    /** Lower case, one space, straight apostrophes, no closing punctuation, no "(v)" aside and no leading "to ". */
    private static String plain(String text) {
        String s = ASIDE.matcher(text).replaceAll(" ").replace('’', '\'').toLowerCase(Locale.ROOT);
        s = ENDING.matcher(SPACES.matcher(s).replaceAll(" ").trim()).replaceAll("").trim();
        return s.startsWith("to ") ? s.substring(3) : s;
    }
}
