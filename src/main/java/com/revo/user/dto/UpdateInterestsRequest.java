package com.revo.user.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;

import java.util.List;
import java.util.UUID;

public record UpdateInterestsRequest(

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