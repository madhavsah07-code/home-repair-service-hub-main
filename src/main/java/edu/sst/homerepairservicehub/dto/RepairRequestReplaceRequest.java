package edu.sst.homerepairservicehub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Request DTO supplying the full editable state of a repair request for PUT replacement.
 * Ownership (customerId) remains immutable after creation.
 */
public record RepairRequestReplaceRequest(
        @NotBlank(message = "title must not be blank")
        @Size(max = 160, message = "title must be at most 160 characters")
        String title,

        @NotBlank(message = "description must not be blank")
        @Size(max = 2000, message = "description must be at most 2000 characters")
        String description,

        @NotEmpty(message = "tags must contain at least one tag")
        List<@NotBlank(message = "tag must not be blank") @Size(max = 60, message = "tag must be at most 60 characters") String> tags
) {
}
