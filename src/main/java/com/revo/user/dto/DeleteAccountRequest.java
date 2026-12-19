package com.revo.user.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DeleteAccountRequest(
        @NotNull @AssertTrue(message = "must be true") Boolean confirmation,
        @NotBlank @Size(max = 128) String password
) {
}