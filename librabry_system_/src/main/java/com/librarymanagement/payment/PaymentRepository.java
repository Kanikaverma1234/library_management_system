package com.librarymanagement.payment;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :paymentId")
    Optional<Payment> lockById(@Param("paymentId") UUID paymentId);

    @Query("""
            select p from Payment p
            where p.libraryId = :libraryId
              and (:candidateId is null or p.candidateId = :candidateId)
              and (:subscriptionId is null or p.subscriptionId = :subscriptionId)
              and (:method is null or p.paymentMethod = :method)
              and (:status is null or p.status = :status)
              and (:receiptNumber is null or lower(p.receiptNumber) like lower(concat('%', :receiptNumber, '%')))
              and (:fromInclusive is null or p.receivedAt >= :fromInclusive)
              and (:toExclusive is null or p.receivedAt < :toExclusive)
            """)
    Page<Payment> search(
            @Param("libraryId") UUID libraryId,
            @Param("candidateId") UUID candidateId,
            @Param("subscriptionId") UUID subscriptionId,
            @Param("method") PaymentMethod method,
            @Param("status") PaymentStatus status,
            @Param("receiptNumber") String receiptNumber,
            @Param("fromInclusive") Instant fromInclusive,
            @Param("toExclusive") Instant toExclusive,
            Pageable pageable
    );

    Optional<Payment> findByIdAndLibraryId(UUID id, UUID libraryId);
}
