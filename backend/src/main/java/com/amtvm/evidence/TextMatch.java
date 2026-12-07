package com.amtvm.evidence;

import java.util.Locale;

/**
 * Tolerant text comparison.
 *
 * <p>OCR and human typing both introduce small differences ("Arun Kumaar" vs
 * "Arun Kumar"), so an exact string match would report false mismatches. The
 * scoring is deliberately conservative: a near match is worth only half of an
 * exact match.</p>
 */
public final class TextMatch {

    private TextMatch() {
    }

    /** Lower-case, strip punctuation, collapse whitespace. */
    public static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    /**
     * @return 1.0 exact, 0.8 one contains the other, 0.5 one edit apart,
     *         0.25 close, 0.0 otherwise
     */
    public static double similarity(String left, String right) {
        String a = normalize(left);
        String b = normalize(right);

        if (a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        if (a.equals(b)) {
            return 1.0;
        }
        if (a.contains(b) || b.contains(a)) {
            return 0.8;
        }

        int distance = levenshtein(a, b);
        int longest = Math.max(a.length(), b.length());
        double ratio = 1.0 - ((double) distance / longest);

        if (ratio >= 0.90) {
            return 0.5;
        }
        if (ratio >= 0.75) {
            return 0.25;
        }
        return 0.0;
    }

    static int levenshtein(String a, String b) {
        int[] previous = new int[b.length() + 1];
        int[] current = new int[b.length() + 1];

        for (int j = 0; j <= b.length(); j++) {
            previous[j] = j;
        }

        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(
                        Math.min(current[j - 1] + 1, previous[j] + 1),
                        previous[j - 1] + cost);
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[b.length()];
    }
}
