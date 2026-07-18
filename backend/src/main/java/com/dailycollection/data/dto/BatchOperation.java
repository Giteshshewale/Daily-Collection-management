package com.dailycollection.data.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;

public record BatchOperation(
    @NotBlank String type,
    @NotBlank String collectionName,
    @NotBlank String documentId,
    JsonNode data,
    boolean merge
) {
}
