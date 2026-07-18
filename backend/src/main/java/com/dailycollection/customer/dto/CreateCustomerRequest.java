package com.dailycollection.customer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCustomerRequest(
    @NotBlank(message = "Full name is required.")
    @Size(max = 160, message = "Full name must not exceed 160 characters.")
    String fullName,

    @NotBlank(message = "Shop name is required.")
    @Size(max = 160, message = "Shop name must not exceed 160 characters.")
    String shopName,

    @NotBlank(message = "Owner name is required.")
    @Size(max = 160, message = "Owner name must not exceed 160 characters.")
    String ownerName,

    @NotBlank(message = "Mobile number is required.")
    @Pattern(regexp = "^[6-9][0-9]{9}$", message = "Mobile number must be a valid 10-digit Indian mobile number.")
    String mobile,

    @Pattern(regexp = "^$|^[6-9][0-9]{9}$", message = "Alternate mobile must be a valid 10-digit Indian mobile number.")
    String alternateMobile,

    @NotBlank(message = "Address is required.")
    @Size(max = 500, message = "Address must not exceed 500 characters.")
    String address,

    @Pattern(regexp = "^$|^[0-9]{12}$", message = "Aadhaar number must contain exactly 12 digits.")
    String aadhaarNumber,

    @Pattern(
        regexp = "^$|(?i)^[A-Z]{5}[0-9]{4}[A-Z]$",
        message = "PAN number must use the format ABCDE1234F."
    )
    String panNumber,

    @Size(max = 500, message = "Photo URL must not exceed 500 characters.")
    String photoUrl,

    @Size(max = 2000, message = "Notes must not exceed 2000 characters.")
    String notes
) {
}
