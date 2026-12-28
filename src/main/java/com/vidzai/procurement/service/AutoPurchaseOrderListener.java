package com.vidzai.procurement.service;

import com.vidzai.procurement.event.RequisitionApprovedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Runs the automatic PO after the final approval is saved (AFTER_COMMIT), so a problem here
 * can never undo the approval. Each piece of work gets its own new transaction.
 */
@Component
public class AutoPurchaseOrderListener {

    private static final Logger log = LoggerFactory.getLogger(AutoPurchaseOrderListener.class);

    private final AutoPurchaseOrderService autoPurchaseOrderService;
    private final TransactionTemplate newTransaction;

    public AutoPurchaseOrderListener(AutoPurchaseOrderService autoPurchaseOrderService,
                                     PlatformTransactionManager transactionManager) {
        this.autoPurchaseOrderService = autoPurchaseOrderService;
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onApproved(RequisitionApprovedEvent event) {
        try {
            newTransaction.executeWithoutResult(status ->
                    autoPurchaseOrderService.generateFor(event.requisitionId(), event.approverId()));
        } catch (RuntimeException ex) {
            log.error("Automatic PO failed for requisition {}", event.requisitionId(), ex);
            newTransaction.executeWithoutResult(status ->
                    autoPurchaseOrderService.reportFailure(event.requisitionId(), ex.getMessage()));
        }
    }
}