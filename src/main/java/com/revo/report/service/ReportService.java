package com.revo.report.service;

import com.revo.common.api.PageResponse;
import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.ConflictException;
import com.revo.common.exception.ResourceNotFoundException;
import com.revo.common.exception.UnauthorizedException;
import com.revo.notification.entity.NotificationType;
import com.revo.notification.service.NotificationService;
import com.revo.product.entity.Product;
import com.revo.product.entity.ProductStatus;
import com.revo.product.repository.ProductRepository;
import com.revo.report.dto.CreateReportRequest;
import com.revo.report.dto.ReportResponse;
import com.revo.report.entity.Report;
import com.revo.report.entity.ReportReason;
import com.revo.report.entity.ReportStatus;
import com.revo.report.repository.ReportRepository;
import com.revo.user.entity.User;
import com.revo.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ReportService {

    private static final int MAX_PAGE_SIZE = 100;

    private static final Sort NEWEST_FIRST =
            Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.ASC, "id"));

    private final ReportRepository reportRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public ReportService(ReportRepository reportRepository,
                         ProductRepository productRepository,
                         UserRepository userRepository,
                         NotificationService notificationService) {
        this.reportRepository = reportRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    // ---------- Users ----------

    @Transactional
    public ReportResponse create(UUID reporterId, UUID productId, CreateReportRequest request) {
        Product product = productRepository.findWithDetailsById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        // Removed listings are hidden from the public, so they look like they don't exist
        if (product.getStatus() == ProductStatus.REMOVED) {
            throw new ResourceNotFoundException("Product not found");
        }
        if (product.isOwnedBy(reporterId)) {
            throw new ConflictException("You cannot report your own listing");
        }

        String description = blankToNull(request.description());
        if (request.reason() == ReportReason.OTHER && description == null) {
            throw new BadRequestException("description is required when the reason is OTHER");
        }

        if (reportRepository.existsByReporter_IdAndProduct_IdAndStatus(
                reporterId, productId, ReportStatus.PENDING)) {
            throw new ConflictException("You already have a pending report for this listing");
        }

        User reporter = userRepository.findById(reporterId)
                .orElseThrow(() -> new UnauthorizedException("Authentication is required"));

        Report saved = reportRepository.save(new Report(reporter, product, request.reason(), description));
        return toResponse(saved);
    }

    // ---------- Admin ----------

    @Transactional(readOnly = true)
    public PageResponse<ReportResponse> list(ReportStatus status, int page, int size) {
        if (page < 0) {
            throw new BadRequestException("page must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        Pageable pageable = PageRequest.of(page, size, NEWEST_FIRST);
        Page<Report> result = (status == null)
                ? reportRepository.findAll(pageable)
                : reportRepository.findByStatus(status, pageable);
        return PageResponse.from(result, ReportService::toResponse);
    }

    @Transactional(readOnly = true)
    public ReportResponse get(UUID reportId) {
        return toResponse(reportRepository.findWithDetailsById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found")));
    }

    @Transactional
    public ReportResponse resolve(UUID adminId, UUID reportId, String adminNote) {
        Report report = loadPendingLocked(reportId);
        report.resolve(loadAdmin(adminId), blankToNull(adminNote));

        notificationService.create(
                report.getReporter(),
                NotificationType.REPORT_STATUS_UPDATED,
                "Your report on \"" + report.getProduct().getTitle() + "\" was reviewed and action was taken.",
                report.getProduct(),
                null);
        return toResponse(report);
    }

    @Transactional
    public ReportResponse dismiss(UUID adminId, UUID reportId, String adminNote) {
        Report report = loadPendingLocked(reportId);
        report.dismiss(loadAdmin(adminId), blankToNull(adminNote));

        notificationService.create(
                report.getReporter(),
                NotificationType.REPORT_STATUS_UPDATED,
                "Your report on \"" + report.getProduct().getTitle() + "\" was reviewed and closed without action.",
                report.getProduct(),
                null);
        return toResponse(report);
    }

    // ---------- Helpers ----------

    /** Locks the report row first, so two admins can't review the same report at once. */
    private Report loadPendingLocked(UUID reportId) {
        reportRepository.findByIdForUpdate(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found"));
        Report report = reportRepository.findWithDetailsById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found"));
        if (report.getStatus() != ReportStatus.PENDING) {
            throw new ConflictException("This report has already been reviewed");
        }
        return report;
    }

    private User loadAdmin(UUID adminId) {
        return userRepository.findById(adminId)
                .orElseThrow(() -> new UnauthorizedException("Authentication is required"));
    }

    private static ReportResponse toResponse(Report r) {
        Product p = r.getProduct();
        User reviewer = r.getReviewedBy();
        return new ReportResponse(
                r.getId(),
                r.getReason(),
                r.getDescription(),
                r.getStatus(),
                new ReportResponse.ProductSummary(
                        p.getId(), p.getTitle(), p.getStatus(),
                        p.getSeller().getId(), p.getSeller().getFullName()),
                new ReportResponse.UserSummary(r.getReporter().getId(), r.getReporter().getFullName()),
                reviewer == null ? null : new ReportResponse.UserSummary(reviewer.getId(), reviewer.getFullName()),
                r.getReviewedAt(),
                r.getAdminNote(),
                r.getCreatedAt(),
                r.getUpdatedAt());
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}