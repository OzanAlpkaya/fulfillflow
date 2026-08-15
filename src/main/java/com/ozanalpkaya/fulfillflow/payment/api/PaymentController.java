package com.ozanalpkaya.fulfillflow.payment.api;

import com.ozanalpkaya.fulfillflow.payment.application.InitiatePaymentCommand;
import com.ozanalpkaya.fulfillflow.payment.application.PaymentService;
import com.ozanalpkaya.fulfillflow.payment.domain.Payment;
import com.ozanalpkaya.fulfillflow.payment.exception.PaymentNotFoundException;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> initiate(
            @Valid @RequestBody InitiatePaymentRequest request
    ) {
        Payment payment = paymentService.initiate(new InitiatePaymentCommand(
                request.orderId(),
                request.method(),
                request.methodToken()
        ));

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(PaymentResponse.from(payment));
    }

    @GetMapping("/{paymentId}")
    public PaymentResponse getById(@PathVariable UUID paymentId) {
        return PaymentResponse.from(paymentService.getById(paymentId));
    }

    @GetMapping
    public List<PaymentResponse> getByOrder(@RequestParam UUID orderId) {
        return paymentService.getByOrder(orderId)
                .stream()
                .map(PaymentResponse::from)
                .toList();
    }

    @GetMapping("/{paymentId}/risk-assessment")
    public RiskAssessmentResponse getRiskAssessment(
            @PathVariable UUID paymentId
    ) {
        return paymentService.getRiskAssessment(paymentId)
                .map(RiskAssessmentResponse::from)
                .orElseThrow(() -> new PaymentNotFoundException(paymentId));
    }

    /**
     * Releases a payment the risk assessment held back.
     *
     * <p>Open until Sprint 15 adds authentication and the support-agent role
     * that should own it.
     */
    @PostMapping("/{paymentId}/review")
    public PaymentResponse review(
            @PathVariable UUID paymentId,
            @Valid @RequestBody ReviewPaymentRequest request
    ) {
        Payment payment = paymentService.review(
                paymentId,
                request.decision(),
                request.reviewerOrAnonymous()
        );

        return PaymentResponse.from(payment);
    }
}
