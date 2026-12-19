package com.revo.auth.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record RegisterRequest(

        @NotBlank @Size(max = 120)
        String fullName,

        @NotBlank @Email @Size(max = 255)
        String email,

        @NotBlank @Size(min = 8, max = 72, message = "must be between 8 and 72 characters")
        String password,

        @NotBlank @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "must be a valid phone number")
        String phone,

        @NotBlank @Size(max = 100)
        String district,

        @NotBlank @Size(max = 120)
        String municipality,

        @Size(max = 500)
        String bio,

        @Size(max = 20)
        List<UUID> interestCategoryIds,

        @Size(max = 10)
        List<@NotBlank @Size(max = 100) String> customInterests
) {

    @JsonIgnore
    @AssertTrue(message = "at least one interest is required")
    public boolean isAtLeastOneInterest() {
        return (interestCategoryIds != null && !interestCategoryIds.isEmpty())
                || (customInterests != null && !customInterests.isEmpty());
    }
}