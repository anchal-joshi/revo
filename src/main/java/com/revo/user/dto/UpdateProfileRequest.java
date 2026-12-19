package com.revo.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(

        @NotBlank @Size(max = 120)
        String fullName,

        @NotBlank @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "must be a valid phone number")
        String phone,

        @NotBlank @Size(max = 100)
        String district,

        @NotBlank @Size(max = 120)
        String municipality,

        @Size(max = 500)
        String bio
) {
}