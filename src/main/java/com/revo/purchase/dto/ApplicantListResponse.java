package com.revo.purchase.dto;

import com.revo.common.api.PageResponse;

import java.util.UUID;

public record ApplicantListResponse(
        UUID productId,
        long totalApplicants,
        PageResponse<ApplicantResponse> applicants
) {
}