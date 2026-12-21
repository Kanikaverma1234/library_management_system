package com.librarymanagement.payment;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentReceiptRendererTest {

    @Test
    void rendersPrintableHtmlAndEscapesUserProvidedText() {
        PaymentReceiptResponse receipt = new PaymentReceiptResponse(
                "RCPT-0001", "<Library>", "LIB", "Address & Road", "Contact",
                "Reader", "CAND-1", UUID.randomUUID(), Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-02-01T00:00:00Z"), new BigDecimal("100.00"),
                new BigDecimal("50.00"), BigDecimal.ZERO, PaymentMethod.CASH, PaymentStatus.SUCCESS,
                null, null, "Staff", Instant.parse("2026-01-01T00:00:00Z"), List.of()
        );

        String html = PaymentReceiptRenderer.render(receipt);

        assertTrue(html.contains("<!doctype html>"));
        assertTrue(html.contains("&lt;Library&gt;"));
        assertTrue(html.contains("window.print()"));
        assertTrue(html.contains("@media print"));
    }
}
