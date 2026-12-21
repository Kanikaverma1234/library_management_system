package com.librarymanagement.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Page<Notification> findByUserIdAndChannelOrderByCreatedAtDesc(UUID userId, NotificationChannel channel,
                                                                   Pageable pageable);

    long countByUserIdAndChannelAndReadAtIsNull(UUID userId, NotificationChannel channel);

    @Modifying
    @Query("""
            update Notification n set n.readAt = :now
            where n.id = :id and n.userId = :userId
              and n.channel = com.librarymanagement.notification.NotificationChannel.IN_APP
              and n.readAt is null
            """)
    int markRead(@Param("id") UUID id, @Param("userId") UUID userId, @Param("now") Instant now);

    @Modifying
    @Query("""
            update Notification n set n.readAt = :now
            where n.userId = :userId
              and n.channel = com.librarymanagement.notification.NotificationChannel.IN_APP
              and n.readAt is null
            """)
    int markAllRead(@Param("userId") UUID userId, @Param("now") Instant now);

    List<Notification> findByUserIdOrderByType(UUID userId);
}
