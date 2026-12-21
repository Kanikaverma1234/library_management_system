package com.librarymanagement.notification;

import com.librarymanagement.candidate.CandidateRepository;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.security.LibraryAccessService;
import com.librarymanagement.subscription.CandidateSubscriptionRepository;
import com.librarymanagement.subscription.CandidateTrialRepository;
import com.librarymanagement.users.User;
import com.librarymanagement.users.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class NotificationServiceTest {

    private NotificationRepository notificationRepository;
    private NotificationPreferenceRepository preferenceRepository;
    private UserRepository userRepository;
    private LibraryAccessService accessService;
    private JdbcTemplate jdbcTemplate;
    private NotificationService service;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        notificationRepository = mock(NotificationRepository.class);
        preferenceRepository = mock(NotificationPreferenceRepository.class);
        userRepository = mock(UserRepository.class);
        accessService = mock(LibraryAccessService.class);
        jdbcTemplate = mock(JdbcTemplate.class);
        ObjectProvider<EmailNotificationSender> emailSenderProvider = mock(ObjectProvider.class);
        service = new NotificationService(
                notificationRepository,
                preferenceRepository,
                userRepository,
                mock(CandidateRepository.class),
                mock(CandidateSubscriptionRepository.class),
                mock(CandidateTrialRepository.class),
                mock(LibraryService.class),
                accessService,
                jdbcTemplate,
                emailSenderProvider,
                "Asia/Kolkata"
        );
    }

    @Test
    void createsDefaultInAppNotificationForTheSpecifiedUser() {
        UUID userId = UUID.randomUUID();
        UUID libraryId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.of(
                User.create(libraryId, "reader", "reader@example.test", "encoded", "Reader", null)
        ));
        when(preferenceRepository.findByUserIdAndType(userId, NotificationType.PAYMENT_RECEIVED))
                .thenReturn(Optional.empty());
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);

        service.notifyUser(
                userId, libraryId, NotificationType.PAYMENT_RECEIVED,
                "Payment received", "Your payment was recorded.", "payment:test"
        );

        verify(jdbcTemplate).update(
                contains("on conflict (deduplication_key) do nothing"),
                any(Object[].class)
        );
    }

    @Test
    void readsAndUpdatesOnlyTheAuthenticatedUsersNotifications() {
        UUID userId = UUID.randomUUID();
        UUID notificationId = UUID.randomUUID();
        when(accessService.currentUserId()).thenReturn(userId);

        service.markRead(notificationId);

        verify(notificationRepository).markRead(eq(notificationId), eq(userId), any());
    }

    @Test
    void recordsEmailAsFailedWhenDeliveryIsNotConfigured() {
        UUID userId = UUID.randomUUID();
        UUID libraryId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.of(
                User.create(libraryId, "reader", "reader@example.test", "encoded", "Reader", null)
        ));
        when(preferenceRepository.findByUserIdAndType(userId, NotificationType.PAYMENT_RECEIVED))
                .thenReturn(Optional.of(NotificationPreference.create(
                        userId, NotificationType.PAYMENT_RECEIVED, true, true
                )));
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);

        service.notifyUser(
                userId, libraryId, NotificationType.PAYMENT_RECEIVED,
                "Payment received", "Your payment was recorded.", "payment:email"
        );

        verify(jdbcTemplate).update(
                contains("set delivery_status = 'FAILED' where deduplication_key = ?"),
                any(Object[].class)
        );
    }
}
