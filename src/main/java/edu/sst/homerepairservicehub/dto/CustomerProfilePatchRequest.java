package edu.sst.homerepairservicehub.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Request DTO for partial PATCH updates to a customer profile.
 * Null fields (whether omitted or explicitly null in JSON) preserve existing values.
 */
public record CustomerProfilePatchRequest(
        @Size(max = 120, message = "name must be at most 120 characters")
        String name,

        @Email(message = "email must be a valid email address")
        @Size(max = 255, message = "email must be at most 255 characters")
        String email,

        @Size(max = 1000, message = "description must be at most 1000 characters")
        String description,

        List<@NotBlank(message = "tag must not be blank") @Size(max = 60, message = "tag must be at most 60 characters") String> tags
) {
}
