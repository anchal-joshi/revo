package com.revo.report.controller;

import com.revo.common.api.ApiResponse;
import com.revo.common.api.PageResponse;
import com.revo.report.dto.ReportResponse;
import com.revo.report.dto.ReviewReportRequest;
import com.revo.report.entity.ReportStatus;
import com.revo.report.service.ReportService;
import com.revo.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/reports")
@PreAuthorize("hasRole('ADMIN')")
public class AdminReportController {

    private final ReportService reportService;

    public AdminReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<ReportResponse>>> list(
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success("Reports retrieved",
                reportService.list(status, page, size)));
    }

    @GetMapping("/{reportId}")
    public ResponseEntity<ApiResponse<ReportResponse>> get(@PathVariable UUID reportId) {
        return ResponseEntity.ok(ApiResponse.success("Report retrieved", reportService.get(reportId)));
    }

    @PatchMapping("/{reportId}/resolve")
    public ResponseEntity<ApiResponse<ReportResponse>> resolve(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID reportId,
            @Valid @RequestBody(required = false) ReviewReportRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Report resolved",
                reportService.resolve(principal.id(), reportId, noteOf(body))));
    }

    @PatchMapping("/{reportId}/dismiss")
    public ResponseEntity<ApiResponse<ReportResponse>> dismiss(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID reportId,
            @Valid @RequestBody(required = false) ReviewReportRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Report dismissed",
                reportService.dismiss(principal.id(), reportId, noteOf(body))));
    }

    private static String noteOf(ReviewReportRequest body) {
        return body == null ? null : body.adminNote();
    }
}