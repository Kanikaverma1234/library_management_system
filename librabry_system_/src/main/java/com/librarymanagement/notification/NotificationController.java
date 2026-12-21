package com.librarymanagement.notification;

import com.librarymanagement.common.response.ApiResponse;
import com.librarymanagement.common.response.PaginatedResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/api/notifications/me")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PaginatedResponse<NotificationResponse>> myNotifications(
            @RequestParam(defaultValue = "IN_APP") NotificationChannel channel,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0), Math.clamp(size, 1, 100),
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
        return ApiResponse.success(notificationService.myNotifications(channel, pageable));
    }

    @GetMapping("/api/notifications/me/unread-count")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Long> unreadCount() {
        return ApiResponse.success(notificationService.unreadCount());
    }

    @PatchMapping("/api/notifications/me/{notificationId}/read")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Void> markRead(@PathVariable UUID notificationId) {
        notificationService.markRead(notificationId);
        return ApiResponse.success("Notification marked as read.");
    }

    @PatchMapping("/api/notifications/me/read-all")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Void> markAllRead() {
        notificationService.markAllRead();
        return ApiResponse.success("Notifications marked as read.");
    }

    @GetMapping("/api/notifications/me/preferences")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<NotificationPreferenceResponse>> myPreferences() {
        return ApiResponse.success(notificationService.myPreferences());
    }

    @PutMapping("/api/notifications/me/preferences/{type}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<NotificationPreferenceResponse> updatePreference(
            @PathVariable NotificationType type,
            @Valid @RequestBody NotificationPreferenceRequest request
    ) {
        return ApiResponse.success(
                "Notification preference updated.",
                notificationService.updatePreference(type, request)
        );
    }

    @PostMapping("/api/libraries/{libraryId}/announcements")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<Integer> announce(
            @PathVariable UUID libraryId,
            @Valid @RequestBody AnnouncementRequest request
    ) {
        return ApiResponse.success(
                "Library announcement published.",
                notificationService.publishAnnouncement(libraryId, request)
        );
    }
}
