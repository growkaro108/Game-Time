package com.gametime.Backend.controllers;

import com.gametime.Backend.config.SessionAuthorization;
import com.gametime.Backend.response.AdminDashboardOverviewResponse;
import com.gametime.Backend.service.AdminDashboardService;
import com.gametime.Backend.service.AdminDashboardStreamService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final AdminDashboardService dashboardService;
    private final AdminDashboardStreamService streamService;
    private final SessionAuthorization sessionAuthorization;

    @GetMapping("/overview")
    public AdminDashboardOverviewResponse overview(HttpSession session) {
        sessionAuthorization.requireAdmin(session);
        return dashboardService.getOverview();
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(HttpSession session) {
        sessionAuthorization.requireAdmin(session);
        return streamService.subscribe();
    }
}
