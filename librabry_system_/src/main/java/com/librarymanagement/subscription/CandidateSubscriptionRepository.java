package com.librarymanagement.subscription;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CandidateSubscriptionRepository extends JpaRepository<CandidateSubscription, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from CandidateSubscription s where s.candidateId = :candidateId "
            + "and s.status in (com.librarymanagement.subscription.SubscriptionStatus.ACTIVE, "
            + "com.librarymanagement.subscription.SubscriptionStatus.GRACE)")
    Optional<CandidateSubscription> lockCurrent(@Param("candidateId") UUID candidateId);

    List<CandidateSubscription> findByCandidateIdOrderByStartsAtDesc(UUID candidateId);

    @Query("select s from CandidateSubscription s where s.candidateId = :candidateId "
            + "and s.status in (com.librarymanagement.subscription.SubscriptionStatus.ACTIVE, "
            + "com.librarymanagement.subscription.SubscriptionStatus.GRACE)")
    Optional<CandidateSubscription> findCurrent(@Param("candidateId") UUID candidateId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from CandidateSubscription s where s.id = :subscriptionId "
            + "and s.candidateId = :candidateId and s.libraryId = :libraryId")
    Optional<CandidateSubscription> lockByIdAndCandidateIdAndLibraryId(
            @Param("subscriptionId") UUID subscriptionId,
            @Param("candidateId") UUID candidateId,
            @Param("libraryId") UUID libraryId
    );

    @Query("select s from CandidateSubscription s where s.status = "
            + "com.librarymanagement.subscription.SubscriptionStatus.ACTIVE and s.expiresAt <= :now")
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<CandidateSubscription> findSubscriptionsToMoveToGrace(@Param("now") Instant now);

    @Query("select s from CandidateSubscription s where s.status = "
            + "com.librarymanagement.subscription.SubscriptionStatus.GRACE and s.expiresAt <= :graceEnd")
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<CandidateSubscription> findSubscriptionsPastGrace(@Param("graceEnd") Instant graceEnd);

    @Query("""
            select s from CandidateSubscription s
            where s.status in (
                com.librarymanagement.subscription.SubscriptionStatus.ACTIVE,
                com.librarymanagement.subscription.SubscriptionStatus.GRACE
            )
              and s.expiresAt >= :from and s.expiresAt < :to
            """)
    List<CandidateSubscription> findExpiringBetween(
            @Param("from") Instant from,
            @Param("to") Instant to
    );
}
