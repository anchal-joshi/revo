package com.revo.report.dto;

import jakarta.validation.constraints.Size;

public record ReviewReportRequest(
        @Size(max = 1000) String adminNote
) {
}