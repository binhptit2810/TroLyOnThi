package com.cohortprep.trolyonthi.auth;

import com.cohortprep.trolyonthi.common.TooManyRequestsException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class AuthRateLimiter {

    private static final long WINDOW_MILLIS = 60_000L;

    private final RateLimitProperties properties;
    private final ConcurrentHashMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();

    public AuthRateLimiter(RateLimitProperties properties) {
        this.properties = properties;
    }

    public void checkLimit(HttpServletRequest request, String action) {
        checkLimit(request, action, properties.getAuthRequestsPerMinute());
    }

    public void checkLimit(HttpServletRequest request, String action, int maxRequestsPerMinute) {
        if (!properties.isEnabled() || maxRequestsPerMinute <= 0) {
            return;
        }
        consume(action + "::" + resolveClientIp(request), maxRequestsPerMinute);
    }

    public void adminFactor(HttpServletRequest request, String email) {
        consume("factor:ip:" + resolveClientIp(request), 20);
        consume("factor:email:" + com.cohortprep.trolyonthi.users.UserService.normalizeEmail(email), 6);
    }

    public void otp(HttpServletRequest request, String email, boolean send) {
        String action = send ? "otp-send:" : "otp-check:";
        consume(action + "ip:" + resolveClientIp(request), send ? 20 : 30);
        consume(action + "email:" + com.cohortprep.trolyonthi.users.UserService.normalizeEmail(email), send ? 3 : 6);
    }

    private void consume(String key, int maxRequestsPerMinute) {
        long now = Instant.now().toEpochMilli();
        long cutoff = now - WINDOW_MILLIS;

        Deque<Long> timestamps = buckets.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() < cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequestsPerMinute) {
                throw new TooManyRequestsException(
                        "RATE_LIMIT_EXCEEDED",
                        "Bạn đã thực hiện quá nhiều yêu cầu xác thực trong thời gian ngắn. Vui lòng thử lại sau 1 phút."
                );
            }
            timestamps.addLast(now);
        }

        if (buckets.size() > 5000) {
            pruneStaleBuckets(cutoff);
        }
    }

    public void reset() {
        buckets.clear();
    }

    private void pruneStaleBuckets(long cutoff) {
        buckets.entrySet().removeIf(entry -> {
            Deque<Long> q = entry.getValue();
            synchronized (q) {
                while (!q.isEmpty() && q.peekFirst() < cutoff) {
                    q.pollFirst();
                }
                return q.isEmpty();
            }
        });
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String remote = request.getRemoteAddr();
        return StringUtils.hasText(remote) ? remote : "unknown";
    }
}
