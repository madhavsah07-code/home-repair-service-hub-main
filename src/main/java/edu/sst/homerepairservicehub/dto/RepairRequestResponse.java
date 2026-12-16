package edu.sst.homerepairservicehub.dto;

import java.util.List;

/**
 * Response DTO representing a persisted repair request listing.
 */
public record RepairRequestResponse(
        Long id,
        String title,
        String description,
        List<String> tags,
        Long customerId
) {
}
