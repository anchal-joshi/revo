package com.revo.admin.dto;

import java.util.List;

public record AdminDashboardResponse(
        long totalUsers,
        long activeUsers,
        long suspendedUsers,
        long totalProducts,
        long availableProducts,
        long soldProducts,
        long pendingReports,
        List<RecentActivity> recentActivity
) {
}