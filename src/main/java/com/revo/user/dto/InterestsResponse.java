package com.revo.user.dto;

import java.util.List;

public record InterestsResponse(List<InterestCategoryResponse> interests, List<String> customInterests) {
}