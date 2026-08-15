package com.ozanalpkaya.fulfillflow.integration;

import com.ozanalpkaya.fulfillflow.inventory.application.InventoryService;
import com.ozanalpkaya.fulfillflow.inventory.application.ReservationService;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryItem;
import com.ozanalpkaya.fulfillflow.inventory.domain.ReservationStatus;
import com.ozanalpkaya.fulfillflow.order.application.OrderService;
import com.ozanalpkaya.fulfillflow.order.domain.OrderStatus;
import com.ozanalpkaya.fulfillflow.payment.application.InitiatePaymentCommand;
import com.ozanalpkaya.fulfillflow.payment.application.PaymentService;
import com.ozanalpkaya.fulfillflow.payment.domain.Payment;
import com.ozanalpkaya.fulfillflow.payment.domain.PaymentMethod;
import com.ozanalpkaya.fulfillflow.payment.domain.PaymentStatus;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskBand;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskDecision;
import com.ozanalpkaya.fulfillflow.payment.domain.ReviewDecision;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskAssessment;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The payment workflow end to end, against a real database.
 *
 * <p>Runs with the default configuration, which means {@code fulfillflow.ai.enabled}
 * is false and {@code DisabledLlmClient} is the bean in play — <strong>no API key
 * is involved anywhere in this file</strong>, including the review-band tests.
 */
class PaymentApiIntegrationTest extends IntegrationTestBase {

    private static final String GOOD_TOKEN = "tok_ok_visa";
    private static final String DECLINE_TOKEN = "tok_decline_visa";

    @Autowired
    private RestTestClient restTestClient;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private PaymentTestFixtures fixtures;

    private Payment pay(UUID orderId, String methodToken) {
        return paymentService.initiate(new InitiatePaymentCommand(
                orderId,
                PaymentMethod.CARD,
                methodToken
        ));
    }

    private InventoryItem stockOf(UUID orderId) {
        return inventoryService
                .getByProductVariant(fixtures.variantOf(orderId))
                .getFirst();
    }

    private OrderStatus statusOf(UUID orderId) {
        return orderService.getById(orderId).getStatus();
    }

    // --- the happy path -----------------------------------------------------

    @Test
    void aSuccessfulPaymentConfirmsTheOrder() {
        UUID orderId = fixtures.reservedLowRiskOrder();

        Payment payment = pay(orderId, GOOD_TOKEN);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CAPTURED);
        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void aSuccessfulPaymentConsumesTheHeldStock() {
        UUID orderId = fixtures.reservedLowRiskOrder();

        InventoryItem before = stockOf(orderId);
        assertThat(before.getAvailableQuantity()).isEqualTo(9);
        assertThat(before.getReservedQuantity()).isEqualTo(1);

        pay(orderId, GOOD_TOKEN);

        InventoryItem after = stockOf(orderId);

        assertThat(after.getReservedQuantity())
                .as("the hold is consumed")
                .isZero();
        assertThat(after.getAvailableQuantity())
                .as("and the units do not come back to the pool")
                .isEqualTo(9);
        assertThat(reservationService.getAllForOrder(orderId).getFirst().getStatus())
                .isEqualTo(ReservationStatus.CONFIRMED);
    }

    @Test
    void aSuccessfulPaymentRecordsAnAuthorizationAndACaptureAttempt() {
        UUID orderId = fixtures.reservedLowRiskOrder();

        Payment payment = paymentService.getById(pay(orderId, GOOD_TOKEN).getId());

        assertThat(payment.getAttempts()).hasSize(2);
        assertThat(payment.getAuthorizedAt()).isNotNull();
        assertThat(payment.getCapturedAt()).isNotNull();
    }

    @Test
    void theApiReturnsTheCreatedPayment() {
        UUID orderId = fixtures.reservedLowRiskOrder();

        restTestClient.post()
                .uri("/api/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "orderId", orderId.toString(),
                        "method", "CARD",
                        "methodToken", GOOD_TOKEN
                ))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.status").isEqualTo("CAPTURED")
                .jsonPath("$.amount").isEqualTo(100.00)
                .jsonPath("$.reference").exists();
    }

    @Test
    void theMethodTokenIsNeverReturned() {
        UUID orderId = fixtures.reservedLowRiskOrder();
        Payment payment = pay(orderId, GOOD_TOKEN);

        restTestClient.get()
                .uri("/api/payments/{id}", payment.getId())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.methodToken").doesNotExist();
    }

    // --- duplicate payment --------------------------------------------------

    @Test
    void theSameOrderCannotBePaidTwice() {
        UUID orderId = fixtures.reservedLowRiskOrder();

        pay(orderId, GOOD_TOKEN);

        restTestClient.post()
                .uri("/api/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "orderId", orderId.toString(),
                        "method", "CARD",
                        "methodToken", GOOD_TOKEN
                ))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Payment already exists")
                .jsonPath("$.existingStatus").isEqualTo("CAPTURED");
    }

    @Test
    void anOrderThatHasNotReservedStockCannotBePaid() {
        UUID orderId = fixtures.unreservedLowRiskOrder();

        restTestClient.post()
                .uri("/api/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "orderId", orderId.toString(),
                        "method", "CARD",
                        "methodToken", GOOD_TOKEN
                ))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Order not payable")
                .jsonPath("$.currentStatus").isEqualTo("CREATED");
    }

    // --- the failure path ---------------------------------------------------

    @Test
    void aDeclinedPaymentFailsAndCancelsTheOrder() {
        UUID orderId = fixtures.reservedLowRiskOrder();

        Payment payment = pay(orderId, DECLINE_TOKEN);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(payment.getFailureReason()).contains("Authorization failed");
        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void aDeclinedPaymentReleasesTheInventoryReservation() {
        UUID orderId = fixtures.reservedLowRiskOrder();

        assertThat(stockOf(orderId).getReservedQuantity()).isEqualTo(1);

        pay(orderId, DECLINE_TOKEN);

        InventoryItem after = stockOf(orderId);

        assertThat(after.getReservedQuantity()).isZero();
        assertThat(after.getAvailableQuantity())
                .as("the units go back to the available pool")
                .isEqualTo(10);
        assertThat(reservationService.getAllForOrder(orderId).getFirst().getStatus())
                .isEqualTo(ReservationStatus.RELEASED);
    }

    @Test
    void aDeclinedPaymentRecordsTheProvidersAnswer() {
        UUID orderId = fixtures.reservedLowRiskOrder();

        Payment payment =
                paymentService.getById(pay(orderId, DECLINE_TOKEN).getId());

        assertThat(payment.getAttempts()).hasSize(1);
        assertThat(payment.getAttempts().getFirst().getProviderCode())
                .isEqualTo("card_declined");
    }

    @Test
    void aProviderTimeoutIsAFailureButNotADecline() {
        UUID orderId = fixtures.reservedLowRiskOrder();

        Payment payment =
                paymentService.getById(pay(orderId, "tok_timeout_visa").getId());

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(payment.getAttempts().getFirst().getOutcome().name())
                .isEqualTo("TIMEOUT");
        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.CANCELLED);
    }

    /**
     * A failed payment leaves the order cancelled, so the retry is a fresh
     * order rather than a second payment — but the failed payment itself must
     * not block that, which is what {@code blocksFurtherPayment} encodes.
     */
    @Test
    void aFailedPaymentIsKeptAsHistory() {
        UUID orderId = fixtures.reservedLowRiskOrder();

        pay(orderId, DECLINE_TOKEN);

        assertThat(paymentService.getByOrder(orderId))
                .hasSize(1)
                .allSatisfy(payment -> assertThat(payment.getStatus())
                        .isEqualTo(PaymentStatus.FAILED));
    }

    // --- the risk assessment ------------------------------------------------

    @Test
    void everyPaymentGetsAnAssessmentEvenWhenNothingFires() {
        UUID orderId = fixtures.reservedLowRiskOrder();

        Payment payment = pay(orderId, GOOD_TOKEN);

        RiskAssessment assessment =
                paymentService.getRiskAssessment(payment.getId()).orElseThrow();

        assertThat(assessment.getBand()).isEqualTo(RiskBand.LOW);
        assertThat(assessment.getDecision()).isEqualTo(RiskDecision.AUTO_APPROVE);
        assertThat(assessment.getFiredRules()).isEmpty();
        assertThat(assessment.isLlmInvoked())
                .as("a decided score is never sent to a model")
                .isFalse();
    }

    @Test
    void aHighScoreDeclinesThePaymentWithoutCallingTheProvider() {
        UUID orderId = fixtures.reservedHighRiskOrder();

        Payment payment = pay(orderId, GOOD_TOKEN);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(payment.getAttempts())
                .as("a payment declined on risk never reaches the provider")
                .isEmpty();
        assertThat(payment.getFailureReason())
                .contains("Declined by risk assessment");
        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.CANCELLED);

        RiskAssessment assessment =
                paymentService.getRiskAssessment(payment.getId()).orElseThrow();

        assertThat(assessment.getBand()).isEqualTo(RiskBand.HIGH);
        assertThat(assessment.isLlmInvoked()).isFalse();
    }

    @Test
    void theFiredRulesAreStoredWithTheirEvidence() {
        UUID orderId = fixtures.reservedHighRiskOrder();

        Payment payment = pay(orderId, GOOD_TOKEN);

        restTestClient.get()
                .uri("/api/payments/{id}/risk-assessment", payment.getId())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.band").isEqualTo("HIGH")
                .jsonPath("$.decision").isEqualTo("AUTO_DECLINE")
                .jsonPath("$.llmInvoked").isEqualTo(false)
                .jsonPath("$.firedRules.length()").isEqualTo(3)
                .jsonPath("$.firedRules[?(@.rule=='BILLING_SHIPPING_COUNTRY_MISMATCH')].detail")
                .exists();
    }

    /**
     * The one rule whose evidence comes from this module's own history rather
     * than from another module: declines are counted across every payment the
     * customer has made with the same instrument.
     */
    @Test
    void declinesOnOneInstrumentCarryIntoTheNextPaymentsScore() {
        UUID customerId = fixtures.createCustomer();
        String token = "tok_decline_repeat";

        pay(fixtures.reservedLowRiskOrderFor(customerId), token);
        pay(fixtures.reservedLowRiskOrderFor(customerId), token);

        Payment third = pay(fixtures.reservedLowRiskOrderFor(customerId), token);

        RiskAssessment assessment =
                paymentService.getRiskAssessment(third.getId()).orElseThrow();

        assertThat(assessment.getFiredRules())
                .extracting(rule -> rule.getRule().name())
                .contains("CONSECUTIVE_FAILED_ATTEMPTS");
        assertThat(assessment.getFiredRules())
                .filteredOn(rule -> rule.getRule().name()
                        .equals("CONSECUTIVE_FAILED_ATTEMPTS"))
                .singleElement()
                .satisfies(rule -> assertThat(rule.getDetail())
                        .contains("2 consecutive declines"));
    }

    @Test
    void aFirstPaymentWithACleanInstrumentIsNotPenalised() {
        UUID customerId = fixtures.createCustomer();

        Payment first = pay(
                fixtures.reservedLowRiskOrderFor(customerId),
                "tok_decline_fresh"
        );

        RiskAssessment assessment =
                paymentService.getRiskAssessment(first.getId()).orElseThrow();

        assertThat(assessment.getFiredRules())
                .as("there is no history to hold against it yet")
                .isEmpty();
    }

    // --- the review band ----------------------------------------------------

    @Test
    void aMidBandScoreHoldsThePaymentAndLeavesTheOrderAlone() {
        UUID orderId = fixtures.reservedMediumRiskOrder();

        Payment payment = pay(orderId, GOOD_TOKEN);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING_REVIEW);
        assertThat(payment.getAttempts())
                .as("nothing is charged until a reviewer says so")
                .isEmpty();
        assertThat(statusOf(orderId))
                .as("the order keeps its stock while it waits")
                .isEqualTo(OrderStatus.INVENTORY_RESERVED);
        assertThat(stockOf(orderId).getReservedQuantity()).isEqualTo(1);
    }

    @Test
    void aHeldPaymentIsRecordedAsNeedingAHumanNotAsDecided() {
        UUID orderId = fixtures.reservedMediumRiskOrder();

        Payment payment = pay(orderId, GOOD_TOKEN);

        RiskAssessment assessment =
                paymentService.getRiskAssessment(payment.getId()).orElseThrow();

        assertThat(assessment.getBand()).isEqualTo(RiskBand.MEDIUM);
        assertThat(assessment.getDecision())
                .isEqualTo(RiskDecision.MANUAL_REVIEW);
        assertThat(assessment.getLlmRecommendation())
                .as("no client is configured, so there is no recommendation")
                .isNull();
    }

    @Test
    void approvingAHeldPaymentTakesTheMoneyAndConfirmsTheOrder() {
        UUID orderId = fixtures.reservedMediumRiskOrder();
        Payment held = pay(orderId, GOOD_TOKEN);

        restTestClient.post()
                .uri("/api/payments/{id}/review", held.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("decision", "APPROVE", "reviewer", "ozan"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("CAPTURED");

        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(stockOf(orderId).getReservedQuantity()).isZero();
    }

    @Test
    void rejectingAHeldPaymentFailsItAndReleasesTheStock() {
        UUID orderId = fixtures.reservedMediumRiskOrder();
        Payment held = pay(orderId, GOOD_TOKEN);

        Payment rejected = paymentService.review(
                held.getId(),
                ReviewDecision.REJECT,
                "ozan"
        );

        assertThat(rejected.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(rejected.getFailureReason()).contains("Rejected in review");
        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.CANCELLED);
        assertThat(stockOf(orderId).getAvailableQuantity()).isEqualTo(10);
    }

    @Test
    void aPaymentThatIsNotHeldCannotBeReviewed() {
        UUID orderId = fixtures.reservedLowRiskOrder();
        Payment captured = pay(orderId, GOOD_TOKEN);

        restTestClient.post()
                .uri("/api/payments/{id}/review", captured.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("decision", "APPROVE", "reviewer", "ozan"))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Payment not under review")
                .jsonPath("$.currentStatus").isEqualTo("CAPTURED");
    }

    @Test
    void reviewingAnUnknownPaymentIsANotFound() {
        restTestClient.post()
                .uri("/api/payments/{id}/review", UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("decision", "APPROVE"))
                .exchange()
                .expectStatus().isNotFound();
    }
}
