package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.JourneyResponse;
import com.vidzai.procurement.dto.JourneyResponse.Stage;
import com.vidzai.procurement.entity.ApprovalStep;
import com.vidzai.procurement.entity.Invoice;
import com.vidzai.procurement.entity.InvoiceStatus;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PoStatusHistory;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.entity.StepStatus;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.ApprovalStepRepository;
import com.vidzai.procurement.repository.InvoiceRepository;
import com.vidzai.procurement.repository.PoStatusHistoryRepository;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds the journey of one requisition for the timeline: created → submitted → each approval level →
 * approved → PO issued → supplier accepted → dispatched → delivered → closed → supplier paid.
 * Whoever can open the requisition can see its journey (same check as the requisition page).
 */
@Service
public class RequisitionJourneyService {

    static final String DONE = "DONE";
    static final String CURRENT = "CURRENT";
    static final String UPCOMING = "UPCOMING";
    static final String STOPPED = "STOPPED";
    static final String SKIPPED = "SKIPPED";

    private static final DateTimeFormatter DUE = DateTimeFormatter.ofPattern("dd MMM, HH:mm");

    /** Labels for steps that are still ahead. */
    private static final java.util.Map<String, String> PENDING_LABELS = java.util.Map.of(
            "SUBMITTED", "Submit for approval",
            "APPROVED", "Final approval",
            "PO", "Purchase order",
            "ACCEPTED", "Supplier acceptance",
            "DISPATCHED", "Dispatch",
            "DELIVERED", "Delivery",
            "CLOSED", "Closing the PO",
            "PAID", "Payment to supplier");

    private final RequisitionService requisitionService;
    private final PurchaseRequisitionRepository requisitionRepository;
    private final ApprovalStepRepository stepRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final PoStatusHistoryRepository historyRepository;
    private final InvoiceRepository invoiceRepository;
    private final com.vidzai.procurement.repository.GoodsReturnRepository returnRepository;

    public RequisitionJourneyService(RequisitionService requisitionService,
                                     PurchaseRequisitionRepository requisitionRepository,
                                     ApprovalStepRepository stepRepository,
                                     PurchaseOrderRepository purchaseOrderRepository,
                                     PoStatusHistoryRepository historyRepository,
                                     InvoiceRepository invoiceRepository,
                                     com.vidzai.procurement.repository.GoodsReturnRepository returnRepository) {
        this.returnRepository = returnRepository;
        this.requisitionService = requisitionService;
        this.requisitionRepository = requisitionRepository;
        this.stepRepository = stepRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.historyRepository = historyRepository;
        this.invoiceRepository = invoiceRepository;
    }

    @Transactional(readOnly = true)
    public JourneyResponse journey(Long userId, Long requisitionId) {
        requisitionService.getById(requisitionId, userId);          // 404 / 403 exactly like the PR page
        PurchaseRequisition pr = requisitionRepository.findById(requisitionId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found"));

        List<Stage> stages = new ArrayList<>();
        stages.add(new Stage("CREATED", "Request created", DONE, pr.getCreatedAt(),
                pr.getRequester() != null ? pr.getRequester().getFullName() : null, null));

        RequisitionStatus status = pr.getStatus();
        if (status == RequisitionStatus.DRAFT) {
            stages.add(new Stage("SUBMITTED", "Submitted for approval", UPCOMING, null, null, "Still a draft"));
            addUpcoming(stages, "APPROVAL", "Approvals", "Manager, Procurement, and Finance above the limit");
            addPoUpcoming(stages);
            return finish(pr, null, stages);
        }
        if (status == RequisitionStatus.CANCELLED && pr.getSubmittedAt() == null) {
            stages.add(new Stage("CANCELLED", "Cancelled", STOPPED, null, null, "Cancelled before submitting"));
            return finish(pr, null, stages);
        }

        stages.add(new Stage("SUBMITTED", "Submitted for approval", DONE, pr.getSubmittedAt(), null, null));

        // ---- approval levels ----
        boolean stopped = false;
        for (ApprovalStep step : stepRepository.findByRequisition_IdOrderByApprovalLevelAsc(pr.getId())) {
            String label = "Level " + step.getApprovalLevel() + " · " + roleLabel(step.getApproverRole().getName());
            String by = step.getActedBy() != null ? step.getActedBy().getFullName()
                    : step.getAssignedTo() != null ? step.getAssignedTo().getFullName() : null;
            StepStatus s = step.getStatus();
            switch (s) {
                case APPROVED -> stages.add(new Stage("L" + step.getApprovalLevel(), label, DONE, step.getActedAt(), by,
                        step.getComments()));
                case PENDING, ESCALATED -> {
                    String note = step.getDueAt() == null ? "Waiting for approval"
                            : (step.getDueAt().isBefore(LocalDateTime.now()) ? "Overdue since " : "Due ")
                            + step.getDueAt().format(DUE);
                    if (step.getEscalatedTo() != null) {
                        note += " · escalated to " + step.getEscalatedTo().getFullName();
                    }
                    stages.add(new Stage("L" + step.getApprovalLevel(), label, CURRENT, null, by, note));
                }
                case REJECTED, RETURNED -> {
                    stages.add(new Stage("L" + step.getApprovalLevel(), label + (s == StepStatus.REJECTED ? " — rejected" : " — returned"),
                            STOPPED, step.getActedAt(), by, step.getComments()));
                    stopped = true;
                }
                case SKIPPED -> stages.add(new Stage("L" + step.getApprovalLevel(), label, SKIPPED, null, null,
                        "Not needed for this amount"));
                default -> stages.add(new Stage("L" + step.getApprovalLevel(), label, UPCOMING, null, null, null));
            }
            if (stopped) {
                break;
            }
        }
        if (stopped) {
            return finish(pr, null, stages);
        }
        if (status == RequisitionStatus.CANCELLED) {
            stages.add(new Stage("CANCELLED", "Cancelled", STOPPED, null, null, "Cancelled by the requester"));
            return finish(pr, null, stages);
        }
        if (status == RequisitionStatus.REJECTED || status == RequisitionStatus.RETURNED) {
            stages.add(new Stage(status.name(), status == RequisitionStatus.REJECTED ? "Rejected" : "Returned for changes",
                    STOPPED, null, null, null));
            return finish(pr, null, stages);
        }

        // After the PO is made the request moves on to CONVERTED_TO_PO, which is still "approved"
        boolean approved = status == RequisitionStatus.APPROVED || status == RequisitionStatus.CONVERTED_TO_PO;
        stages.add(new Stage("APPROVED", "Fully approved", approved ? DONE : UPCOMING, null, null,
                approved ? "Budget committed" : null));
        if (!approved) {
            addPoUpcoming(stages);
            return finish(pr, null, stages);
        }

        // ---- purchase order ----
        List<PurchaseOrder> orders = purchaseOrderRepository.findByRequisition_IdOrderByCreatedAtDesc(pr.getId());
        PurchaseOrder po = orders.stream().filter(o -> o.getStatus() != PoStatus.CANCELLED).findFirst()
                .orElse(orders.isEmpty() ? null : orders.get(0));
        if (po == null) {
            addPoUpcoming(stages);
            return finish(pr, null, stages);
        }
        List<PoStatusHistory> history = historyRepository.findByPurchaseOrder_IdOrderByIdAsc(po.getId());

        stages.add(new Stage("PO", "PO " + po.getPoNumber() + " sent to supplier", DONE, po.getCreatedAt(),
                po.getSupplier() != null ? po.getSupplier().getLegalName() : null,
                po.isAutoGenerated() ? "Supplier chosen automatically" : null));
        if (po.getStatus() == PoStatus.CANCELLED) {
            PoStatusHistory cancelled = history.stream().filter(h -> "CANCELLED".equals(h.getToStatus()))
                    .findFirst().orElse(null);
            stages.add(new Stage("PO_CANCELLED", "PO cancelled", STOPPED,
                    cancelled != null ? cancelled.getChangedAt() : null, null,
                    cancelled != null ? cancelled.getRemarks() : null));
            return finish(pr, po, stages);
        }

        int rank = rank(po.getStatus());
        addPoStage(stages, "ACCEPTED", "Supplier accepted", rank >= rank(PoStatus.CONFIRMED), reached(history, "CONFIRMED"), null);
        addPoStage(stages, "DISPATCHED", "Dispatched", rank >= rank(PoStatus.DISPATCHED),
                po.getDispatchedAt() != null ? po.getDispatchedAt() : reached(history, "DISPATCHED"),
                po.getTrackingReference() != null ? "Tracking " + po.getTrackingReference() : null);
        addPoStage(stages, "DELIVERED", po.getStatus() == PoStatus.PARTIALLY_DELIVERED ? "Partly delivered" : "Delivered",
                rank >= rank(PoStatus.DELIVERED),
                po.getDeliveredAt() != null ? po.getDeliveredAt() : reached(history, "DELIVERED"), null);
        addPoStage(stages, "CLOSED", "PO closed", rank >= rank(PoStatus.CLOSED), reached(history, "CLOSED"),
                rank >= rank(PoStatus.CLOSED) ? "Budget consumed" : null);

        Invoice paid = invoiceRepository.findByPurchaseOrder_Id(po.getId()).stream()
                .filter(i -> i.getStatus() == InvoiceStatus.PAID).findFirst().orElse(null);
        stages.add(new Stage("PAID", "Supplier paid", paid != null ? DONE : UPCOMING,
                paid != null && paid.getPaidOn() != null ? paid.getPaidOn().atStartOfDay() : null, null,
                paid != null ? paid.getPaymentMethod() + " · " + paid.getPaymentReference() : null));
        return finish(pr, po, stages);
    }

    // ---------- helpers ----------

    /** Marks the first stage that is not finished as CURRENT and fills in the "now" label. */
    private JourneyResponse finish(PurchaseRequisition pr, PurchaseOrder po, List<Stage> stages) {
        // Steps not done yet read as something to do ("Supplier acceptance"), not as done ("Supplier accepted")
        for (int i = 0; i < stages.size(); i++) {
            Stage stage = stages.get(i);
            String pending = PENDING_LABELS.get(stage.key());
            if (pending != null && (UPCOMING.equals(stage.state()) || CURRENT.equals(stage.state()))
                    && !stage.label().startsWith("Partly")) {
                stages.set(i, new Stage(stage.key(), pending, stage.state(), stage.at(), stage.by(), stage.note()));
            }
        }
        String currentLabel = null;
        for (int i = 0; i < stages.size(); i++) {
            Stage stage = stages.get(i);
            if (STOPPED.equals(stage.state()) || CURRENT.equals(stage.state())) {
                currentLabel = stage.label();
                break;
            }
            if (UPCOMING.equals(stage.state())) {
                stages.set(i, new Stage(stage.key(), stage.label(), CURRENT, stage.at(), stage.by(), stage.note()));
                currentLabel = stage.label();
                break;
            }
        }
        if (currentLabel == null && !stages.isEmpty()) {
            currentLabel = "Completed";
        }
        return new JourneyResponse(pr.getId(), pr.getPrNumber(), po != null ? po.getId() : null,
                po != null ? po.getPoNumber() : null, currentLabel, stages, delivery(po));
    }

    /** The delivery receipt: only once something has been received on a PO that was not cancelled. */
    private JourneyResponse.Delivery delivery(PurchaseOrder po) {
        if (po == null || po.getStatus() == PoStatus.CANCELLED) {
            return null;
        }
        boolean anyReceived = po.getItems().stream()
                .anyMatch(i -> i.getReceivedQuantity() != null && i.getReceivedQuantity().signum() > 0);
        if (!anyReceived) {
            return null;
        }
        java.util.Map<Long, java.math.BigDecimal> returned = new java.util.HashMap<>();
        returnRepository.findByPurchaseOrder_IdOrderByCreatedAtDesc(po.getId()).stream()
                // a dispute closed without replacement or credit note means the goods stayed with us
                .filter(r -> !(r.getStatus() == com.vidzai.procurement.entity.ReturnStatus.CLOSED && r.getResolution() == null))
                .filter(r -> r.getStatus() != com.vidzai.procurement.entity.ReturnStatus.DISPUTED)
                .forEach(r -> returned.merge(r.getItem().getId(), r.getQuantity(), java.math.BigDecimal::add));
        List<JourneyResponse.Delivery.Item> items = po.getItems().stream()
                .map(i -> new JourneyResponse.Delivery.Item(i.getItemName(), i.getUnit(), i.getQuantity(),
                        i.getReceivedQuantity() == null ? java.math.BigDecimal.ZERO : i.getReceivedQuantity(),
                        returned.getOrDefault(i.getId(), java.math.BigDecimal.ZERO)))
                .toList();
        boolean complete = po.getStatus() == PoStatus.DELIVERED || po.getStatus() == PoStatus.CLOSED;
        return new JourneyResponse.Delivery(po.getPoNumber(),
                po.getSupplier() != null ? po.getSupplier().getLegalName() : null,
                po.getDeliveredAt(), complete, po.getDeliveryAddress(), po.getTrackingReference(), items);
    }

    private void addPoStage(List<Stage> stages, String key, String label, boolean done, LocalDateTime at, String note) {
        stages.add(new Stage(key, label, done ? DONE : UPCOMING, done ? at : null, null, done ? note : null));
    }

    private void addPoUpcoming(List<Stage> stages) {
        addUpcoming(stages, "PO", "Purchase order sent", null);
        addUpcoming(stages, "DELIVERED", "Delivered", null);
        addUpcoming(stages, "PAID", "Supplier paid", null);
    }

    private void addUpcoming(List<Stage> stages, String key, String label, String note) {
        stages.add(new Stage(key, label, UPCOMING, null, null, note));
    }

    /** When the PO first reached a status, from its history. */
    private LocalDateTime reached(List<PoStatusHistory> history, String status) {
        return history.stream().filter(h -> status.equals(h.getToStatus()))
                .map(PoStatusHistory::getChangedAt).findFirst().orElse(null);
    }

    private int rank(PoStatus status) {
        return switch (status) {
            case CREATED, SENT -> 0;
            case CONFIRMED, PROCESSING -> 1;
            case DISPATCHED, PARTIALLY_DELIVERED -> 2;
            case DELIVERED -> 3;
            case CLOSED -> 4;
            default -> -1;
        };
    }

    private String roleLabel(String role) {
        return switch (role) {
            case "MANAGER" -> "Manager";
            case "PROCUREMENT_OFFICER" -> "Procurement";
            case "FINANCE" -> "Finance";
            case "ADMIN" -> "Admin";
            default -> role;
        };
    }
}
