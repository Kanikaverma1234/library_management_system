package com.librarymanagement.payment;

import com.librarymanagement.common.response.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Validated
@RestController
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/api/libraries/{libraryId}/candidates/{candidateId}/subscriptions/{subscriptionId}/payments")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<PaymentResponse> receive(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId,
            @PathVariable UUID subscriptionId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody PaymentRequest request
    ) {
        return ApiResponse.success("Payment recorded.",
                paymentService.receive(libraryId, candidateId, subscriptionId, idempotencyKey, request));
    }

    @PostMapping("/api/libraries/{libraryId}/payments/{paymentId}/refunds")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<PaymentRefundResponse> refund(
            @PathVariable UUID libraryId,
            @PathVariable UUID paymentId,
            @Valid @RequestBody RefundRequest request
    ) {
        return ApiResponse.success("Refund recorded.", paymentService.refund(libraryId, paymentId, request));
    }

    @GetMapping("/api/libraries/{libraryId}/payments")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT')")
    public ApiResponse<Page<PaymentResponse>> search(
            @PathVariable UUID libraryId,
            @RequestParam(required = false) UUID candidateId,
            @RequestParam(required = false) UUID subscriptionId,
            @RequestParam(required = false) PaymentMethod method,
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(required = false) String receiptNumber,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ApiResponse.success(paymentService.search(libraryId, candidateId, subscriptionId, method,
                status, receiptNumber, fromDate, toDate, page, size));
    }

    @GetMapping("/api/libraries/{libraryId}/candidates/{candidateId}/payments")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT')")
    public ApiResponse<Page<PaymentResponse>> candidateHistory(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ApiResponse.success(paymentService.candidateHistory(libraryId, candidateId, page, size));
    }

    @GetMapping("/api/libraries/{libraryId}/subscriptions/{subscriptionId}/payments")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT')")
    public ApiResponse<Page<PaymentResponse>> subscriptionHistory(
            @PathVariable UUID libraryId,
            @PathVariable UUID subscriptionId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ApiResponse.success(paymentService.subscriptionHistory(libraryId, subscriptionId, page, size));
    }

    @GetMapping("/api/candidates/me/payments")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<Page<PaymentResponse>> authenticatedCandidateHistory(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ApiResponse.success(paymentService.authenticatedCandidateHistory(page, size));
    }

    @GetMapping("/api/payments/{paymentId}/receipt")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT')")
    public ApiResponse<PaymentReceiptResponse> receipt(@PathVariable UUID paymentId) {
        return ApiResponse.success(paymentService.receipt(paymentId));
    }

    @GetMapping("/api/candidates/me/payments/{paymentId}/receipt")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<PaymentReceiptResponse> candidateReceipt(@PathVariable UUID paymentId) {
        return ApiResponse.success(paymentService.receiptForAuthenticatedCandidate(paymentId));
    }

    @GetMapping(value = "/api/payments/{paymentId}/receipt/print", produces = MediaType.TEXT_HTML_VALUE)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT')")
    public ResponseEntity<String> printableReceipt(@PathVariable UUID paymentId) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "html", java.nio.charset.StandardCharsets.UTF_8))
                .body(paymentService.receiptHtml(paymentId));
    }

    @GetMapping(value = "/api/candidates/me/payments/{paymentId}/receipt/print", produces = MediaType.TEXT_HTML_VALUE)
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<String> candidatePrintableReceipt(@PathVariable UUID paymentId) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "html", java.nio.charset.StandardCharsets.UTF_8))
                .body(paymentService.receiptHtmlForAuthenticatedCandidate(paymentId));
    }

    @GetMapping("/api/libraries/{libraryId}/payments/{paymentId}/refunds")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT')")
    public ApiResponse<List<PaymentRefundResponse>> refunds(
            @PathVariable UUID libraryId,
            @PathVariable UUID paymentId
    ) {
        return ApiResponse.success(paymentService.refunds(libraryId, paymentId));
    }

    @GetMapping("/api/libraries/{libraryId}/subscriptions/{subscriptionId}/financial-summary")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT')")
    public ApiResponse<SubscriptionFinancialResponse> financialSummary(
            @PathVariable UUID libraryId,
            @PathVariable UUID subscriptionId
    ) {
        return ApiResponse.success(paymentService.financialSummary(libraryId, subscriptionId));
    }

    @GetMapping("/api/candidates/me/subscriptions/financial-summary")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<SubscriptionFinancialResponse> candidateFinancialSummary() {
        return ApiResponse.success(paymentService.financialSummaryForAuthenticatedCandidate());
    }
}
