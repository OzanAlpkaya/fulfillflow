package com.ozanalpkaya.fulfillflow.payment.application;

import com.ozanalpkaya.fulfillflow.inventory.application.ReservationService;
import com.ozanalpkaya.fulfillflow.order.application.OrderService;
import com.ozanalpkaya.fulfillflow.order.application.OrderSummary;
import com.ozanalpkaya.fulfillflow.order.domain.OrderStatus;
import com.ozanalpkaya.fulfillflow.order.exception.OrderNotFoundException;
import com.ozanalpkaya.fulfillflow.payment.domain.Payment;
import com.ozanalpkaya.fulfillflow.payment.domain.PaymentStatus;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskAssessment;
import com.ozanalpkaya.fulfillflow.payment.domain.ReviewDecision;
import com.ozanalpkaya.fulfillflow.payment.exception.OrderNotPayableException;
import com.ozanalpkaya.fulfillflow.payment.exception.PaymentAlreadyExistsException;
import com.ozanalpkaya.fulfillflow.payment.exception.PaymentNotFoundException;
import com.ozanalpkaya.fulfillflow.payment.exception.PaymentNotUnderReviewException;
import com.ozanalpkaya.fulfillflow.payment.persistence.PaymentRepository;
import com.ozanalpkaya.fulfillflow.payment.provider.AuthorizationRequest;
import com.ozanalpkaya.fulfillflow.payment.provider.AuthorizationResult;
import com.ozanalpkaya.fulfillflow.payment.provider.PaymentProvider;
import com.ozanalpkaya.fulfillflow.payment.risk.RiskAssessmentService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Public entry point for the payment module.
 *
 * <p>Sequences the flow ROADMAP describes: assess the risk, then either take the
 * money, hold the payment for a human, or decline it. Other modules are reached
 * only through their application services.
 *
 * <p>Deliberately <strong>not</strong> transactional. Two calls to an external
 * provider happen in the middle of this flow, and a transaction spanning them
 * would hold a database connection open for the length of a third party's
 * outage. Every database write goes through {@link PaymentStateWriter},
 * {@link OrderService} or {@link ReservationService}, each of which commits on
 * its own — the same shape as {@code OrderService.reserveInventory}.
 */
@Service
public class PaymentService {

    /**
     * The statuses that mean an order already has a payment worth keeping. Must
     * stay in step with {@code PaymentStatus.blocksFurtherPayment()} and with
     * the partial unique index that enforces it under concurrency.
     */
    private static final List<PaymentStatus> BLOCKING_STATUSES =
            Arrays.stream(PaymentStatus.values())
                    .filter(PaymentStatus::blocksFurtherPayment)
                    .toList();

    private static final Logger log =
            LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository paymentRepository;
    private final PaymentStateWriter paymentStateWriter;
    private final PaymentProvider paymentProvider;
    private final RiskAssessmentService riskAssessmentService;
    private final OrderService orderService;
    private final ReservationService reservationService;

    public PaymentService(
            PaymentRepository paymentRepository,
            PaymentStateWriter paymentStateWriter,
            PaymentProvider paymentProvider,
            RiskAssessmentService riskAssessmentService,
            OrderService orderService,
            ReservationService reservationService
    ) {
        this.paymentRepository = paymentRepository;
        this.paymentStateWriter = paymentStateWriter;
        this.paymentProvider = paymentProvider;
        this.riskAssessmentService = riskAssessmentService;
        this.orderService = orderService;
        this.reservationService = reservationService;
    }

    /**
     * Starts and, unless the risk assessment intervenes, finishes a payment.
     *
     * @throws OrderNotPayableException      if the order has not reserved stock
     * @throws PaymentAlreadyExistsException if the order already has an open or
     *                                       settled payment
     */
    public Payment initiate(InitiatePaymentCommand command) {
        OrderSummary order = loadOrder(command.orderId());

        // Checked before payability on purpose. A paid order is no longer in
        // INVENTORY_RESERVED, so the other order would report "not payable" —
        // true, but it hides the actual reason, which is that it was paid.
        requireNoOpenPayment(order.id());
        requirePayable(order);

        Payment payment = paymentStateWriter.createPending(
                order.id(),
                order.customerId(),
                command.method(),
                command.methodToken(),
                order.totalAmount(),
                order.currency()
        );

        RiskAssessment assessment = riskAssessmentService.assess(payment, order);

        log.info(
                "Payment {} scored {} ({}) — {}",
                payment.getReference(),
                assessment.getScore(),
                assessment.getBand(),
                assessment.getDecision()
        );

        return switch (assessment.getDecision()) {
            case AUTO_APPROVE -> settle(payment, order);

            // The LLM may have an opinion recorded against the assessment; it
            // does not get to act on it. Only review() moves this payment.
            case MANUAL_REVIEW -> paymentStateWriter.hold(payment.getId());

            case AUTO_DECLINE -> failAndUnwind(
                    payment,
                    "Declined by risk assessment (score %s)"
                            .formatted(assessment.getScore()),
                    null
            );
        };
    }

    /**
     * Applies a reviewer's decision to a held payment. This is the only path out
     * of {@code PENDING_REVIEW} — which is what makes "the LLM's recommendation
     * never auto-approves or auto-declines" structural rather than a convention.
     *
     * @throws PaymentNotUnderReviewException if the payment is not held
     */
    public Payment review(UUID paymentId, ReviewDecision decision, String reviewer) {
        Payment payment = getById(paymentId);

        if (!payment.getStatus().awaitsReview()) {
            throw new PaymentNotUnderReviewException(
                    paymentId,
                    payment.getStatus()
            );
        }

        log.info(
                "Payment {} {} by {}",
                payment.getReference(),
                decision,
                reviewer
        );

        if (decision == ReviewDecision.REJECT) {
            return failAndUnwind(
                    payment,
                    "Rejected in review by " + reviewer,
                    null
            );
        }

        OrderSummary order = loadOrder(payment.getOrderId());

        requirePayable(order);

        return settle(payment, order);
    }

    /**
     * Authorizes, then captures, then hands the order and its stock on.
     *
     * <p>The reservation is confirmed only after the money is captured: stock
     * leaves the warehouse because a payment succeeded, never in the hope that
     * one will.
     */
    private Payment settle(Payment payment, OrderSummary order) {
        AuthorizationRequest request = new AuthorizationRequest(
                payment.getReference(),
                order.id(),
                payment.getMethod(),
                payment.getMethodToken(),
                payment.getAmount(),
                payment.getCurrency()
        );

        AuthorizationResult authorization = paymentProvider.authorize(request);

        if (!authorization.successful()) {
            return failAndUnwind(
                    payment,
                    "Authorization failed: " + authorization.message(),
                    authorization
            );
        }

        paymentStateWriter.authorize(payment.getId(), authorization);

        AuthorizationResult capture = paymentProvider.capture(
                request,
                authorization.providerReference()
        );

        if (!capture.successful()) {
            return failAndUnwind(
                    payment,
                    "Capture failed: " + capture.message(),
                    capture
            );
        }

        Payment captured = paymentStateWriter.capture(payment.getId(), capture);

        // Consumes the held stock rather than returning it to the pool.
        reservationService.confirmForOrder(order.id());
        orderService.transitionTo(order.id(), OrderStatus.CONFIRMED);

        return captured;
    }

    /**
     * The failure path from ROADMAP's flow: the payment fails, the order is
     * marked {@code PAYMENT_FAILED} and then cancelled, and cancelling is what
     * releases the reservation — so a failed payment never leaves stock held.
     *
     * <p>Two order transitions rather than one so the reason survives: the
     * cancellation on its own would not say that a payment was what failed.
     */
    private Payment failAndUnwind(
            Payment payment,
            String reason,
            AuthorizationResult result
    ) {
        Payment failed = paymentStateWriter.fail(
                payment.getId(),
                reason,
                result
        );

        orderService.transitionTo(
                payment.getOrderId(),
                OrderStatus.PAYMENT_FAILED
        );
        orderService.cancel(payment.getOrderId(), reason);

        return failed;
    }

    private OrderSummary loadOrder(UUID orderId) {
        return orderService.findSummaryById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    private void requirePayable(OrderSummary order) {
        if (order.status() != OrderStatus.INVENTORY_RESERVED) {
            throw new OrderNotPayableException(order.id(), order.status());
        }
    }

    private void requireNoOpenPayment(UUID orderId) {
        paymentRepository
                .findFirstByOrderIdAndStatusIn(orderId, BLOCKING_STATUSES)
                .ifPresent(existing -> {
                    throw new PaymentAlreadyExistsException(
                            orderId,
                            existing.getId(),
                            existing.getStatus()
                    );
                });
    }

    @Transactional(readOnly = true)
    public Payment getById(UUID paymentId) {
        return paymentRepository.findWithAttemptsById(paymentId)
                .orElseThrow(() -> new PaymentNotFoundException(paymentId));
    }

    @Transactional(readOnly = true)
    public List<Payment> getByOrder(UUID orderId) {
        return paymentRepository.findAllByOrderIdOrderByCreatedAtDesc(orderId);
    }

    @Transactional(readOnly = true)
    public Optional<RiskAssessment> getRiskAssessment(UUID paymentId) {
        return riskAssessmentService.findForPayment(paymentId);
    }
}
