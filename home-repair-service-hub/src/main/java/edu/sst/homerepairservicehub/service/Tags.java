package edu.sst.homerepairservicehub.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class Tags {

    private Tags() {
    }

    /** Trims tags and drops repeats that differ only by case, keeping the first spelling. */
    static List<String> clean(List<String> tags) {
        if (tags == null) {
            return List.of();
        }
        Map<String, String> unique = new LinkedHashMap<>();
        for (String tag : tags) {
            String trimmed = tag.trim();
            unique.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
        }
        return List.copyOf(unique.values());
    }
}
