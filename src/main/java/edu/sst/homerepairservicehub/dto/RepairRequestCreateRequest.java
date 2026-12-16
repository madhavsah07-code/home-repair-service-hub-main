package edu.sst.homerepairservicehub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Request DTO for creating a new repair request under an existing customer profile.
 */
public record RepairRequestCreateRequest(
        @NotBlank(message = "title must not be blank")
        @Size(max = 160, message = "title must be at most 160 characters")
        String title,

        @NotBlank(message = "description must not be blank")
        @Size(max = 2000, message = "description must be at most 2000 characters")
        String description,

        @NotEmpty(message = "tags must contain at least one tag")
        List<@NotBlank(message = "tag must not be blank") @Size(max = 60, message = "tag must be at most 60 characters") String> tags,

        @NotNull(message = "customerId must not be null")
        @Positive(message = "customerId must be positive")
        Long customerId
) {
}
