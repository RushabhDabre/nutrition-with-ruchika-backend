package com.dietitian.service.consultationservice;

import com.dietitian.models.consultationmodels.ConsultationPlanPayment;
import com.dietitian.models.consultationmodels.PaymentLinkStatus;
import com.dietitian.repository.consultationrepository.ConsultationPlanPaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class PaymentLinkReconciliationScheduler {

    private static final Logger log = LoggerFactory.getLogger(PaymentLinkReconciliationScheduler.class);

    private final ConsultationPlanPaymentRepository repository;
    private final ConsultationPlanService service;

    @Value("${app.payment-link.reconciliation-lookback-ms:600000}")
    private long reconciliationLookbackMs;

    @Value("${app.payment-link.creation-recovery-ms:180000}")
    private long creationRecoveryMs;

    @Value("${app.payment-link.reconciliation-batch-size:20}")
    private int batchSize;

    public PaymentLinkReconciliationScheduler(
            ConsultationPlanPaymentRepository repository,
            ConsultationPlanService service) {
        this.repository = repository;
        this.service = service;
    }

    @Scheduled(fixedDelayString = "${app.payment-link.reconciliation-delay-ms:300000}")
    public void reconcileOpenPaymentLinks() {
        LocalDateTime cutoff = LocalDateTime.now().minusNanos(reconciliationLookbackMs * 1_000_000L);
        LocalDateTime creationCutoff = LocalDateTime.now().minusNanos(creationRecoveryMs * 1_000_000L);

        List<ConsultationPlanPayment> openLinks = new ArrayList<>();
        openLinks.addAll(repository.findByStatusAndRazorpayPaymentLinkIdIsNotNullAndLastReconciledAtIsNullOrderByCreatedAtAsc(
                PaymentLinkStatus.CREATED, PageRequest.of(0, batchSize)));
        openLinks.addAll(repository.findByStatusAndRazorpayPaymentLinkIdIsNotNullAndLastReconciledAtBeforeOrderByCreatedAtAsc(
                PaymentLinkStatus.CREATED, cutoff, PageRequest.of(0, batchSize)));

        Map<java.util.UUID, ConsultationPlanPayment> uniqueOpenLinks = new LinkedHashMap<>();
        for (ConsultationPlanPayment payment : openLinks) {
            uniqueOpenLinks.putIfAbsent(payment.getId(), payment);
        }

        for (ConsultationPlanPayment payment : uniqueOpenLinks.values()) {
            try {
                service.reconcilePaymentLink(payment.getId());
            } catch (Exception ex) {
                log.warn("Payment link reconciliation failed paymentId={} linkId={}",
                        payment.getId(), payment.getRazorpayPaymentLinkId(), ex);
            }
        }

        List<ConsultationPlanPayment> creatingLinks = repository.findByStatusAndCreatedAtBeforeOrderByCreatedAtAsc(
                PaymentLinkStatus.CREATING, creationCutoff, PageRequest.of(0, batchSize));
        for (ConsultationPlanPayment payment : creatingLinks) {
            try {
                service.reconcileCreatingPaymentLink(payment.getId());
            } catch (Exception ex) {
                log.warn("CREATING payment link recovery failed paymentId={} referenceId={}",
                        payment.getId(), payment.getBookingPlanKey(), ex);
            }
        }
    }
}
