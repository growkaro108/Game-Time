package com.gametime.Backend.config;

import com.gametime.Backend.service.ApiRequestMetrics;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class ApiMetricsInterceptor implements HandlerInterceptor {

    private static final String REQUEST_STARTED_NANOS = ApiMetricsInterceptor.class.getName() + ".startedAt";

    private final ApiRequestMetrics requestMetrics;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        request.setAttribute(REQUEST_STARTED_NANOS, System.nanoTime());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request,
                                HttpServletResponse response,
                                Object handler,
                                Exception exception) {
        Object startedAt = request.getAttribute(REQUEST_STARTED_NANOS);
        if (startedAt instanceof Long startNanos) {
            long durationMillis = (System.nanoTime() - startNanos) / 1_000_000;
            requestMetrics.record(durationMillis, response.getStatus());
        }
    }
}
