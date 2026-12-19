package com.revo.report.controller;

import com.revo.common.api.ApiResponse;
import com.revo.report.dto.CreateReportRequest;
import com.revo.report.dto.ReportResponse;
import com.revo.report.service.ReportService;
import com.revo.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/products/{productId}/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ReportResponse>> create(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID productId,
            @Valid @RequestBody CreateReportRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Report submitted. Thank you for helping keep Revo safe.",
                reportService.create(principal.id(), productId, request)));
    }
}