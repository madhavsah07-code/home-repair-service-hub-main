package edu.sst.homerepairservicehub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Request DTO for partial PATCH updates to a repair request.
 * Null fields (whether omitted or explicitly null in JSON) preserve existing values.
 */
public record RepairRequestPatchRequest(
        @Size(max = 160, message = "title must be at most 160 characters")
        String title,

        @Size(max = 2000, message = "description must be at most 2000 characters")
        String description,

        List<@NotBlank(message = "tag must not be blank") @Size(max = 60, message = "tag must be at most 60 characters") String> tags
) {
}
