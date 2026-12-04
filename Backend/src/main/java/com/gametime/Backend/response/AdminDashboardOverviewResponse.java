package com.gametime.Backend.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record AdminDashboardOverviewResponse(
        long totalUsers,
        long activeUsers,
        long liveTournaments,
        long pendingTopUps,
        BigDecimal pendingTopUpAmountInr,
        BigDecimal tournamentRevenueInr,
        List<DailyMetric> series,
        List<ActivityItem> activity,
        List<HealthItem> health,
        List<TournamentResponse> topRevenueTournaments
) {
    public record DailyMetric(
            LocalDate date,
            String label,
            long signups,
            BigDecimal approvedTopUpsInr
    ) {}

    public record ActivityItem(String description, LocalDateTime occurredAt) {}

    public record HealthItem(String label, String value, String status) {}
}
