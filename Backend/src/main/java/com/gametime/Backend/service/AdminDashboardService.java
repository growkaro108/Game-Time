package com.gametime.Backend.service;

import com.gametime.Backend.entity.Tournament;
import com.gametime.Backend.entity.Tournament.TournamentStatus;
import com.gametime.Backend.entity.User;
import com.gametime.Backend.entity.User.UserRole;
import com.gametime.Backend.entity.User.UserStatus;
import com.gametime.Backend.entity.WalletTopUpRequest;
import com.gametime.Backend.entity.WalletTopUpRequest.TopUpStatus;
import com.gametime.Backend.repository.TournamentRepository;
import com.gametime.Backend.repository.UserRepository;
import com.gametime.Backend.repository.WalletTopUpRequestRepository;
import com.gametime.Backend.response.AdminDashboardOverviewResponse;
import com.gametime.Backend.response.AdminDashboardOverviewResponse.ActivityItem;
import com.gametime.Backend.response.AdminDashboardOverviewResponse.DailyMetric;
import com.gametime.Backend.response.AdminDashboardOverviewResponse.HealthItem;
import com.gametime.Backend.response.TournamentResponse;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.management.ManagementFactory;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminDashboardService {

    private static final int SERIES_DAYS = 90;
    private static final DateTimeFormatter DATE_LABEL = DateTimeFormatter.ofPattern("MMM d", Locale.US);

    private final UserRepository userRepository;
    private final TournamentRepository tournamentRepository;
    private final WalletTopUpRequestRepository topUpRepository;
    private final HikariDataSource dataSource;
    private final ApiRequestMetrics apiRequestMetrics;

    @Transactional(readOnly = true)
    public AdminDashboardOverviewResponse getOverview() {
        List<User> users = userRepository.findAll().stream()
                .filter(user -> user.getRole() == UserRole.USER)
                .toList();
        List<Tournament> tournaments = tournamentRepository.findAll();
        List<WalletTopUpRequest> pendingTopUps =
                topUpRepository.findByStatusOrderByCreatedAtAsc(TopUpStatus.PENDING);

        LocalDate firstDate = LocalDate.now().minusDays(SERIES_DAYS - 1);
        LocalDateTime firstDateTime = firstDate.atStartOfDay();
        List<WalletTopUpRequest> approvedTopUps =
                topUpRepository.findByStatusAndReviewedAtGreaterThanEqual(TopUpStatus.APPROVED, firstDateTime);

        Map<LocalDate, Long> signupsByDate = new HashMap<>();
        users.stream()
                .map(User::getCreatedAt)
                .filter(createdAt -> createdAt != null && !createdAt.toLocalDate().isBefore(firstDate))
                .forEach(createdAt -> signupsByDate.merge(createdAt.toLocalDate(), 1L, Long::sum));

        Map<LocalDate, BigDecimal> topUpsByDate = new HashMap<>();
        approvedTopUps.stream()
                .filter(topUp -> topUp.getReviewedAt() != null)
                .forEach(topUp -> topUpsByDate.merge(
                        topUp.getReviewedAt().toLocalDate(),
                        topUp.getAmountInr(),
                        BigDecimal::add));

        List<DailyMetric> series = new ArrayList<>(SERIES_DAYS);
        for (int day = 0; day < SERIES_DAYS; day++) {
            LocalDate date = firstDate.plusDays(day);
            series.add(new DailyMetric(
                    date,
                    date.format(DATE_LABEL),
                    signupsByDate.getOrDefault(date, 0L),
                    topUpsByDate.getOrDefault(date, BigDecimal.ZERO)));
        }

        List<ActivityItem> activity = new ArrayList<>();
        users.stream()
                .filter(user -> user.getCreatedAt() != null)
                .forEach(user -> activity.add(new ActivityItem(
                        "User account created: " + user.getName(), user.getCreatedAt())));
        tournaments.stream()
                .filter(tournament -> tournament.getCreatedAt() != null)
                .forEach(tournament -> activity.add(new ActivityItem(
                        "Tournament created: " + tournament.getTitle(), tournament.getCreatedAt())));
        topUpRepository.findTop10ByOrderByCreatedAtDesc().stream()
                .filter(topUp -> topUp.getCreatedAt() != null)
                .forEach(topUp -> activity.add(new ActivityItem(
                        "Wallet top-up submitted by " + topUp.getUser().getName(), topUp.getCreatedAt())));
        activity.sort(Comparator.comparing(ActivityItem::occurredAt).reversed());
        if (activity.size() > 8) {
            activity.subList(8, activity.size()).clear();
        }

        BigDecimal pendingAmount = pendingTopUps.stream()
                .map(WalletTopUpRequest::getAmountInr)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalTournamentRevenue = tournaments.stream()
                .map(Tournament::getRevenue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        HikariPoolMXBean connectionPool = dataSource.getHikariPoolMXBean();
        int activeConnections = connectionPool.getActiveConnections();
        int idleConnections = connectionPool.getIdleConnections();
        int maxConnections = dataSource.getMaximumPoolSize();
        double poolLoadPercent = (double) activeConnections * 100 / maxConnections;
        ApiRequestMetrics.Snapshot apiMetrics = apiRequestMetrics.snapshot();
        double errorRate = apiMetrics.serverErrorRatePercent();
        List<HealthItem> health = List.of(
                new HealthItem("Database", "Connected", "ok"),
                new HealthItem("DB pool load", String.format(Locale.ROOT, "%.0f%%", poolLoadPercent),
                        poolLoadPercent >= 80 ? "warn" : "ok"),
                new HealthItem("DB connections (active/idle/max)",
                        activeConnections + " / " + idleConnections + " / " + maxConnections,
                        activeConnections >= maxConnections ? "warn" : "ok"),
                new HealthItem("API latency (5m avg)",
                        apiMetrics.requestCount() == 0 ? "No requests"
                                : String.format(Locale.ROOT, "%.0f ms", apiMetrics.averageLatencyMillis()),
                        apiMetrics.averageLatencyMillis() >= 1000 ? "warn" : "ok"),
                new HealthItem("API error rate (5xx)",
                        String.format(Locale.ROOT, "%.1f%% (%d/%d)", errorRate,
                                apiMetrics.serverErrorCount(), apiMetrics.requestCount()),
                        errorRate >= 5 ? "warn" : "ok"),
                new HealthItem("API requests / min (5m)",
                        String.format(Locale.ROOT, "%.1f/min", apiMetrics.requestsPerMinute()), "ok"),
                new HealthItem("Backend uptime", formatUptime(ManagementFactory.getRuntimeMXBean().getUptime()), "ok"));
        List<TournamentResponse> topRevenueTournaments = tournaments.stream()
                .sorted(Comparator.comparing(Tournament::getRevenue).reversed())
                .limit(4)
                .map(TournamentResponse::from)
                .toList();

        return new AdminDashboardOverviewResponse(
                users.size(),
                users.stream().filter(user -> user.getStatus() == UserStatus.ACTIVE).count(),
                tournaments.stream().filter(tournament -> tournament.getStatus() == TournamentStatus.LIVE).count(),
                pendingTopUps.size(),
                pendingAmount,
                totalTournamentRevenue,
                series,
                activity,
                health,
                topRevenueTournaments);
    }

    private String formatUptime(long uptimeMillis) {
        long totalMinutes = uptimeMillis / 60_000;
        long days = totalMinutes / (24 * 60);
        long hours = (totalMinutes % (24 * 60)) / 60;
        long minutes = totalMinutes % 60;
        return String.format(Locale.ROOT, "%dd %dh %dm", days, hours, minutes);
    }
}
