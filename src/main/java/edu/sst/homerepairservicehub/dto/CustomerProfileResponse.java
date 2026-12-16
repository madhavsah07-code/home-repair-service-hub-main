package edu.sst.homerepairservicehub.dto;

import java.util.List;

/**
 * Response DTO representing a persisted customer profile.
 */
public record CustomerProfileResponse(
        Long id,
        String name,
        String email,
        String description,
        List<String> tags
) {
}
