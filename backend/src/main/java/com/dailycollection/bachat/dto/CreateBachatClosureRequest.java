package com.dailycollection.bachat.dto;

import jakarta.validation.constraints.Size;

public record CreateBachatClosureRequest(
        @Size(max = 2000, message = "Remarks must not exceed 2000 characters")
        String remarks
) {
}
