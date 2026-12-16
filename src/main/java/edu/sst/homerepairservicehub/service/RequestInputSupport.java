package edu.sst.homerepairservicehub.service;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Shared validation and normalization helpers for service-layer inputs.
 */
final class RequestInputSupport {

    private RequestInputSupport() {
    }

    static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, fieldName + " must not be blank");
        }
        return value.trim();
    }

    static Set<String> normalizeRequiredTags(List<String> rawTags) {
        if (rawTags == null || rawTags.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "tags must contain at least one tag");
        }
        Map<String, String> deduplicated = new LinkedHashMap<>();
        for (String rawTag : rawTags) {
            String trimmed = requireNonBlank(rawTag, "tag");
            deduplicated.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
        }
        return new LinkedHashSet<>(deduplicated.values());
    }
}
