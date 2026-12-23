package edu.sst.homerepairservicehub.dto;

import static edu.sst.homerepairservicehub.dto.CustomerProfilePatchRequest.NOT_BLANK;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** A null or missing field is left unchanged. A supplied field must be valid. */
public record RepairRequestPatchRequest(
        @Pattern(regexp = NOT_BLANK, message = "must not be blank") @Size(max = 200) String title,
        @Pattern(regexp = NOT_BLANK, message = "must not be blank") @Size(max = 2000) String description,
        List<@NotBlank @Size(max = 50) String> tags,
        Long ownerId) {
}
