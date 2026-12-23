package edu.sst.homerepairservicehub.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** A null or missing field is left unchanged. A supplied field must be valid. */
public record CustomerProfilePatchRequest(
        @Pattern(regexp = NOT_BLANK, message = "must not be blank") @Size(max = 120) String name,
        @Email @Size(min = 1, max = 254) String email,
        @Pattern(regexp = NOT_BLANK, message = "must not be blank") @Size(max = 2000) String description,
        List<@NotBlank @Size(max = 50) String> tags) {

    /** Same rule as @NotBlank, but allows null. */
    static final String NOT_BLANK = "(?s).*[^\\x00-\\x20].*";
}
