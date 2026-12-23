package edu.sst.homerepairservicehub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** The full editable state. Tags are required, and [] clears them. */
public record RepairRequestReplaceRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 2000) String description,
        @NotNull List<@NotBlank @Size(max = 50) String> tags,
        @NotNull Long ownerId) {
}
