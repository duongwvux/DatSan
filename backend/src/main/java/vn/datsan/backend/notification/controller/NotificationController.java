package vn.datsan.backend.notification.controller;

import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.web.PageParams;
import vn.datsan.backend.notification.dto.MarkNotificationRequest;
import vn.datsan.backend.notification.dto.NotificationPageResponse;
import vn.datsan.backend.notification.dto.NotificationResponse;
import vn.datsan.backend.notification.service.NotificationService;

/** Thông báo của chính người đang đăng nhập (chuông thông báo). */
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt");

    private final NotificationService notifications;

    @GetMapping
    public NotificationPageResponse list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort
    ) {
        Sort order = PageParams.sort(sort, Set.of("createdAt"), NEWEST_FIRST);

        return notifications.list(userId(jwt), PageParams.of(page, size, order));
    }

    @PatchMapping("/{notificationId}")
    public NotificationResponse markRead(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID notificationId,
            @Valid @RequestBody MarkNotificationRequest request
    ) {
        return notifications.markRead(userId(jwt), notificationId);
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
