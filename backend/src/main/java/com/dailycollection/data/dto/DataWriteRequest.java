package com.dailycollection.data.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotNull;

public record DataWriteRequest(@NotNull JsonNode data, boolean merge) {
}
