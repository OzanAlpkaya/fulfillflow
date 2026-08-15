package com.ozanalpkaya.fulfillflow.payment.risk;

import com.ozanalpkaya.fulfillflow.customer.application.CustomerService;
import com.ozanalpkaya.fulfillflow.customer.application.CustomerSummary;
import com.ozanalpkaya.fulfillflow.customer.exception.CustomerNotFoundException;
import com.ozanalpkaya.fulfillflow.order.application.OrderService;
import com.ozanalpkaya.fulfillflow.order.application.OrderSummary;
import com.ozanalpkaya.fulfillflow.payment.domain.Payment;
import com.ozanalpkaya.fulfillflow.payment.domain.PaymentAttempt;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskAssessment;
import com.ozanalpkaya.fulfillflow.payment.persistence.PaymentAttemptRepository;
import com.ozanalpkaya.fulfillflow.payment.persistence.RiskAssessmentRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gathers the evidence, scores it, and writes the result down.
 *
 * <p>The split is deliberate: this class does the I/O and {@link RiskScorer}
 * does the thinking. Everything the score depends on is fetched here through
 * other modules' <em>application services</em> — the payment module never
 * touches the customer or order repositories.
 *
 * <p>The assessment is persisted before any LLM call is considered, so a
 * complete heuristic record exists whether or not a model is ever reached.
 */
@Service
public class RiskAssessmentService {

    private final RiskScorer scorer;
    private final RiskAdvisor advisor;
    private final RiskProperties properties;
    private final RiskAssessmentRepository riskAssessmentRepository;
    private final PaymentAttemptRepository paymentAttemptRepository;
    private final CustomerService customerService;
    private final OrderService orderService;

    public RiskAssessmentService(
            RiskScorer scorer,
            RiskAdvisor advisor,
            RiskProperties properties,
            RiskAssessmentRepository riskAssessmentRepository,
            PaymentAttemptRepository paymentAttemptRepository,
            CustomerService customerService,
            OrderService orderService
    ) {
        this.scorer = scorer;
        this.advisor = advisor;
        this.properties = properties;
        this.riskAssessmentRepository = riskAssessmentRepository;
        this.paymentAttemptRepository = paymentAttemptRepository;
        this.customerService = customerService;
        this.orderService = orderService;
    }

    /**
     * Scores the payment and records the result.
     *
     * <p>Deliberately <strong>not</strong> transactional. The advisor may call
     * an external model, and holding a database transaction open across a
     * network call to a third party is exactly the thing that turns a slow
     * dependency into a connection-pool outage. The assessment is assembled in
     * memory and written in one {@code save}, which cascades its rules.
     */
    public RiskAssessment assess(Payment payment, OrderSummary order) {
        RiskContext context = gatherContext(payment, order);
        RiskScore score = scorer.score(context);

        RiskAssessment assessment = RiskAssessment.create(
                payment.getId(),
                score.score(),
                score.band()
        );

        score.firedRules().forEach(fired -> assessment.addFiredRule(
                fired.rule(),
                fired.weight(),
                fired.detail()
        ));

        // Returns empty unless the score was ambiguous and a client exists;
        // either way it can only write the assessment's advisory fields.
        advisor.advise(score, context, payment.getCurrency())
                .ifPresent(advice -> advice.applyTo(assessment));

        return riskAssessmentRepository.save(assessment);
    }

    @Transactional(readOnly = true)
    public Optional<RiskAssessment> findForPayment(UUID paymentId) {
        return riskAssessmentRepository.findByPaymentId(paymentId);
    }

    private RiskContext gatherContext(Payment payment, OrderSummary order) {
        CustomerSummary customer = customerService
                .findSummaryById(payment.getCustomerId())
                .orElseThrow(() ->
                        new CustomerNotFoundException(payment.getCustomerId())
                );

        OffsetDateTime now = OffsetDateTime.now();

        return new RiskContext(
                order.totalAmount(),
                order.billingCountry(),
                order.shippingCountry(),
                Duration.between(customer.createdAt(), now),
                orderService.countOrdersForCustomerSince(
                        payment.getCustomerId(),
                        now.minus(properties.getVelocityWindow())
                ),
                countConsecutiveDeclines(payment)
        );
    }

    /**
     * Declines at the <em>front</em> of the instrument's history, newest first.
     *
     * <p>Counting only the unbroken run is what makes this a signal: a customer
     * whose card was declined twice last month and has succeeded since is not
     * the same as one being declined right now. Timeouts and provider errors
     * break the run without counting — they say nothing about the customer.
     */
    private int countConsecutiveDeclines(Payment payment) {
        List<PaymentAttempt> recent = paymentAttemptRepository
                .findTop10ByCustomerIdAndMethodTokenOrderByCreatedAtDesc(
                        payment.getCustomerId(),
                        payment.getMethodToken()
                );

        int declines = 0;

        for (PaymentAttempt attempt : recent) {
            if (!attempt.getOutcome().declinedByProvider()) {
                break;
            }

            declines++;
        }

        return declines;
    }
}
