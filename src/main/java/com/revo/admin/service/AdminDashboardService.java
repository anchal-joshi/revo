package com.revo.admin.service;

import com.revo.admin.dto.AdminDashboardResponse;
import com.revo.admin.dto.RecentActivity;
import com.revo.product.entity.ProductStatus;
import com.revo.product.repository.ProductRepository;
import com.revo.report.entity.ReportStatus;
import com.revo.report.repository.ReportRepository;
import com.revo.user.entity.UserStatus;
import com.revo.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class AdminDashboardService {

    private static final int RECENT_LIMIT = 10;

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final ReportRepository reportRepository;

    public AdminDashboardService(UserRepository userRepository,
                                 ProductRepository productRepository,
                                 ReportRepository reportRepository) {
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.reportRepository = reportRepository;
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse get() {
        List<RecentActivity> activity = new ArrayList<>();

        userRepository.findTop5ByOrderByCreatedAtDesc().forEach(u -> activity.add(new RecentActivity(
                "USER_REGISTERED", u.getFullName() + " joined Revo", u.getId(), u.getCreatedAt())));

        productRepository.findTop5ByOrderByCreatedAtDesc().forEach(p -> activity.add(new RecentActivity(
                "LISTING_CREATED", "\"" + p.getTitle() + "\" was listed", p.getId(), p.getCreatedAt())));

        reportRepository.findTop5ByOrderByCreatedAtDesc().forEach(r -> activity.add(new RecentActivity(
                "REPORT_SUBMITTED",
                "A report was filed on \"" + r.getProduct().getTitle() + "\" (" + r.getReason() + ")",
                r.getId(), r.getCreatedAt())));

        List<RecentActivity> recent = activity.stream()
                .sorted(Comparator.comparing(RecentActivity::occurredAt).reversed())
                .limit(RECENT_LIMIT)
                .toList();

        return new AdminDashboardResponse(
                userRepository.count(),
                userRepository.countByStatus(UserStatus.ACTIVE),
                userRepository.countByStatus(UserStatus.SUSPENDED),
                productRepository.count(),
                productRepository.countByStatus(ProductStatus.AVAILABLE),
                productRepository.countByStatus(ProductStatus.SOLD),
                reportRepository.countByStatus(ReportStatus.PENDING),
                recent);
    }
}