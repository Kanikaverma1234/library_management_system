package com.librarymanagement.notification;

import com.librarymanagement.candidate.Candidate;
import com.librarymanagement.candidate.CandidateRepository;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.common.response.PaginatedResponse;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.security.LibraryAccessService;
import com.librarymanagement.subscription.CandidateSubscription;
import com.librarymanagement.subscription.CandidateSubscriptionRepository;
import com.librarymanagement.subscription.CandidateTrial;
import com.librarymanagement.subscription.CandidateTrialRepository;
import com.librarymanagement.subscription.TrialStatus;
import com.librarymanagement.users.User;
import com.librarymanagement.users.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

@Service
public class NotificationService {

    private static final Logger logger = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final NotificationPreferenceRepository preferenceRepository;
    private final UserRepository userRepository;
    private final CandidateRepository candidateRepository;
    private final CandidateSubscriptionRepository subscriptionRepository;
    private final CandidateTrialRepository trialRepository;
    private final LibraryService libraryService;
    private final LibraryAccessService accessService;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectProvider<EmailNotificationSender> emailSenderProvider;
    private final ZoneId applicationZone;

    public NotificationService(
            NotificationRepository notificationRepository,
            NotificationPreferenceRepository preferenceRepository,
            UserRepository userRepository,
            CandidateRepository candidateRepository,
            CandidateSubscriptionRepository subscriptionRepository,
            CandidateTrialRepository trialRepository,
            LibraryService libraryService,
            LibraryAccessService accessService,
            JdbcTemplate jdbcTemplate,
            ObjectProvider<EmailNotificationSender> emailSenderProvider,
            @org.springframework.beans.factory.annotation.Value("${app.timezone:Asia/Kolkata}") String applicationZone
    ) {
        this.notificationRepository = notificationRepository;
        this.preferenceRepository = preferenceRepository;
        this.userRepository = userRepository;
        this.candidateRepository = candidateRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.trialRepository = trialRepository;
        this.libraryService = libraryService;
        this.accessService = accessService;
        this.jdbcTemplate = jdbcTemplate;
        this.emailSenderProvider = emailSenderProvider;
        this.applicationZone = ZoneId.of(applicationZone);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<NotificationResponse> myNotifications(Pageable pageable) {
        return myNotifications(NotificationChannel.IN_APP, pageable);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<NotificationResponse> myNotifications(
            NotificationChannel channel, Pageable pageable
    ) {
        UUID userId = accessService.currentUserId();
        Page<Notification> page = notificationRepository.findByUserIdAndChannelOrderByCreatedAtDesc(
                userId, channel, pageable
        );
        return new PaginatedResponse<>(
                page.getContent().stream().map(NotificationResponse::from).toList(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return notificationRepository.countByUserIdAndChannelAndReadAtIsNull(
                accessService.currentUserId(), NotificationChannel.IN_APP
        );
    }

    @Transactional
    public void markRead(UUID notificationId) {
        notificationRepository.markRead(notificationId, accessService.currentUserId(), Instant.now());
    }

    @Transactional
    public void markAllRead() {
        notificationRepository.markAllRead(accessService.currentUserId(), Instant.now());
    }

    @Transactional(readOnly = true)
    public List<NotificationPreferenceResponse> myPreferences() {
        UUID userId = accessService.currentUserId();
        return java.util.Arrays.stream(NotificationType.values())
                .map(type -> preferenceRepository.findByUserIdAndType(userId, type)
                        .map(NotificationPreferenceResponse::from)
                        .orElse(new NotificationPreferenceResponse(type, true, false, null)))
                .toList();
    }

    @Transactional
    public NotificationPreferenceResponse updatePreference(
            NotificationType type,
            NotificationPreferenceRequest request
    ) {
        UUID userId = accessService.currentUserId();
        requireUser(userId);
        jdbcTemplate.update(
                """
                        insert into notification_preferences
                            (user_id, type, in_app_enabled, email_enabled)
                        values (?, ?, ?, ?)
                        on conflict (user_id, type) do update
                        set in_app_enabled = excluded.in_app_enabled,
                            email_enabled = excluded.email_enabled,
                            updated_at = CURRENT_TIMESTAMP
                        """,
                userId, type.name(), request.inAppEnabled(), request.emailEnabled()
        );
        return preferenceRepository.findByUserIdAndType(userId, type)
                .map(NotificationPreferenceResponse::from)
                .orElseThrow(() -> new ApiException(
                        "Could not load the updated notification preference.", ErrorCode.INTERNAL_SERVER_ERROR
                ));
    }

    @Transactional
    public int publishAnnouncement(UUID libraryId, AnnouncementRequest request) {
        if (!accessService.canAccess(libraryId)) {
            throw new ApiException("You cannot access this library.", ErrorCode.FORBIDDEN);
        }
        libraryService.requireLibrary(libraryId);
        LinkedHashSet<UUID> recipients = new LinkedHashSet<>(candidateRepository.findActiveUserIdsByLibraryId(libraryId));
        recipients.addAll(userRepository.findIdsByLibraryId(libraryId));
        for (UUID recipientId : recipients) {
            createForUser(
                    recipientId, libraryId, NotificationType.GENERAL_ANNOUNCEMENT,
                    request.title().trim(), request.message().trim(), null
            );
        }
        return recipients.size();
    }

    @Transactional
    public void notifyUser(
            UUID userId,
            UUID libraryId,
            NotificationType type,
            String title,
            String message,
            String deduplicationKey
    ) {
        createForUser(userId, libraryId, type, title, message, deduplicationKey);
    }

    @Transactional
    public void notifyCandidate(
            UUID candidateId,
            NotificationType type,
            String title,
            String message,
            String deduplicationKey
    ) {
        Candidate candidate = candidateRepository.findById(candidateId)
                .orElseThrow(() -> new ApiException("Candidate not found.", ErrorCode.NOT_FOUND));
        createForUser(
                candidate.getUserId(), candidate.getLibraryId(), type, title, message, deduplicationKey
        );
    }

    @Transactional
    public void sendExpiryReminders() {
        LocalDate today = LocalDate.now(applicationZone);
        for (int daysAhead : List.of(3, 1, 0)) {
            LocalDate expiryDate = today.plusDays(daysAhead);
            Instant start = expiryDate.atStartOfDay(applicationZone).toInstant();
            Instant end = expiryDate.plusDays(1).atStartOfDay(applicationZone).toInstant();

            for (CandidateSubscription subscription : subscriptionRepository.findExpiringBetween(start, end)) {
                Candidate candidate = candidateRepository.findById(subscription.getCandidateId()).orElse(null);
                if (candidate == null) {
                    continue;
                }
                NotificationType type = daysAhead == 0
                        ? NotificationType.SUBSCRIPTION_EXPIRED
                        : NotificationType.SUBSCRIPTION_EXPIRING;
                createForUser(
                        candidate.getUserId(), subscription.getLibraryId(), type,
                        daysAhead == 0 ? "Subscription expires today" : "Subscription expiry reminder",
                        daysAhead == 0 ? "Your subscription expires today."
                                : "Your subscription expires in " + daysAhead + " day(s).",
                        "subscription:" + subscription.getId() + ":expiry:" + daysAhead
                );
            }

            if (daysAhead < 2) {
                for (CandidateTrial trial : trialRepository
                        .findByStatusAndExpiresAtGreaterThanEqualAndExpiresAtLessThan(
                                TrialStatus.ACTIVE, start, end
                        )) {
                    Candidate candidate = candidateRepository.findById(trial.getCandidateId()).orElse(null);
                    if (candidate == null) {
                        continue;
                    }
                    createForUser(
                            candidate.getUserId(), trial.getLibraryId(), NotificationType.TRIAL_ENDING,
                            "Free trial ending",
                            daysAhead == 0 ? "Your free trial expires today."
                                    : "Your free trial expires tomorrow.",
                            "trial:" + trial.getCandidateId() + ":expiry:" + daysAhead
                    );
                }
            }
        }
    }

    private void createForUser(
            UUID userId,
            UUID libraryId,
            NotificationType type,
            String title,
            String message,
            String deduplicationKey
    ) {
        User user = requireUser(userId);
        NotificationPreference preference = preferenceRepository.findByUserIdAndType(userId, type).orElse(null);
        boolean inAppEnabled = preference == null || preference.isInAppEnabled();
        boolean emailEnabled = preference != null && preference.isEmailEnabled();

        if (inAppEnabled) {
            insertNotification(
                    userId, libraryId, type, NotificationChannel.IN_APP, title, message,
                    NotificationDeliveryStatus.DELIVERED, keyed(deduplicationKey, "in-app")
            );
        }
        if (emailEnabled) {
            String emailKey = keyed(deduplicationKey, "email");
            int inserted = insertNotification(
                    userId, libraryId, type, NotificationChannel.EMAIL, title, message,
                    NotificationDeliveryStatus.PENDING, emailKey
            );
            if (inserted > 0) {
                sendEmailIfConfigured(user, userId, title, message, emailKey);
            }
        }
    }

    private int insertNotification(
            UUID userId,
            UUID libraryId,
            NotificationType type,
            NotificationChannel channel,
            String title,
            String message,
            NotificationDeliveryStatus status,
            String deduplicationKey
    ) {
        return jdbcTemplate.update(
                """
                        insert into notifications
                            (user_id, library_id, type, channel, title, message, delivery_status, deduplication_key)
                        values (?, ?, ?, ?, ?, ?, ?, ?)
                        on conflict (deduplication_key) do nothing
                        """,
                userId, libraryId, type.name(), channel.name(), title, message, status.name(), deduplicationKey
        );
    }

    private void sendEmailIfConfigured(
            User user, UUID userId, String title, String message, String deduplicationKey
    ) {
        EmailNotificationSender sender = emailSenderProvider.getIfAvailable();
        if (sender == null) {
            jdbcTemplate.update(
                    "update notifications set delivery_status = 'FAILED' where deduplication_key = ?",
                    deduplicationKey
            );
            logger.warn("Email notifications are not configured; delivery failed for user {}.", userId);
            return;
        }
        try {
            sender.send(user.getEmail(), title, message);
            jdbcTemplate.update(
                    "update notifications set delivery_status = 'DELIVERED' where deduplication_key = ?",
                    deduplicationKey
            );
        } catch (MailException | IllegalStateException ex) {
            jdbcTemplate.update(
                    "update notifications set delivery_status = 'FAILED' where deduplication_key = ?",
                    deduplicationKey
            );
            logger.error("Email notification delivery failed for user {} ({}).",
                    userId, ex.getClass().getSimpleName());
        }
    }

    private User requireUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ApiException("Notification recipient not found.", ErrorCode.NOT_FOUND));
    }

    private String keyed(String deduplicationKey, String channel) {
        return deduplicationKey == null ? null : deduplicationKey + ":" + channel;
    }
}
