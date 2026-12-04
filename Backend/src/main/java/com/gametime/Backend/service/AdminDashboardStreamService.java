package com.gametime.Backend.service;

import com.gametime.Backend.response.AdminDashboardOverviewResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminDashboardStreamService {

    private final AdminDashboardService dashboardService;
    private final Set<SseEmitter> emitters = new CopyOnWriteArraySet<>();

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(0L);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(error -> emitters.remove(emitter));
        send(emitter);
        return emitter;
    }

    @Scheduled(fixedDelayString = "${admin.dashboard.stream-interval-ms:3000}")
    public void publishOverview() {
        if (emitters.isEmpty()) {
            return;
        }
        AdminDashboardOverviewResponse overview;
        try {
            overview = dashboardService.getOverview();
        } catch (RuntimeException error) {
            log.error("Failed to refresh the admin dashboard SSE snapshot", error);
            return;
        }
        for (SseEmitter emitter : emitters) {
            send(emitter, overview);
        }
    }

    private void send(SseEmitter emitter) {
        try {
            send(emitter, dashboardService.getOverview());
        } catch (RuntimeException error) {
            emitters.remove(emitter);
            emitter.completeWithError(error);
            throw error;
        }
    }

    private void send(SseEmitter emitter, AdminDashboardOverviewResponse overview) {
        try {
            emitter.send(SseEmitter.event().name("overview").data(overview));
        } catch (IOException error) {
            emitters.remove(emitter);
            emitter.completeWithError(error);
        }
    }
}
