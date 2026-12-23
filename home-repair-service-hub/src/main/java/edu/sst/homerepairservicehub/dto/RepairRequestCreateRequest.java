package edu.sst.homerepairservicehub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Tags may be left out when creating a request. The owner is the requesting customer. */
public record RepairRequestCreateRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 2000) String description,
        List<@NotBlank @Size(max = 50) String> tags,
        @NotNull Long ownerId) {
}
