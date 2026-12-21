package com.librarymanagement.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface PaymentRefundRepository extends JpaRepository<PaymentRefund, UUID> {

    @Query("select coalesce(sum(r.amount), 0) from PaymentRefund r where r.paymentId = :paymentId")
    BigDecimal totalRefunded(@Param("paymentId") UUID paymentId);

    List<PaymentRefund> findByPaymentIdOrderByProcessedAtDesc(UUID paymentId);
}
