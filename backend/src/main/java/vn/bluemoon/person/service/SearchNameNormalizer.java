package vn.bluemoon.person.service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public class SearchNameNormalizer {

    private static final Pattern DIACRITICS_PATTERN = Pattern.compile("\\p{M}+");

    public static String normalize(String input) {
        if (input == null) {
            return null;
        }

        // 1. Trim and convert all characters to lowercase using Locale.ROOT
        String result = input.trim().toLowerCase(Locale.ROOT);

        // 2. Change 'đ' to 'd' (because Java's NFD filter doesn't automatically separate 'đ')
        result = result.replace('đ', 'd');

        // 3. Normalize Unicode NFD and remove Vietnamese accents (\p{M})
        result = Normalizer.normalize(result, Normalizer.Form.NFD);
        result = DIACRITICS_PATTERN.matcher(result).replaceAll("");

        // 4. Combine multiple consecutive spaces into a single space
        result = result.replaceAll("\\s+", " ");

        return result;
    }
}