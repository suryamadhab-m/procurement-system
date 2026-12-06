package com.vidzai.procurement.service;

import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PoStatusHistory;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.repository.PoStatusHistoryRepository;
import com.vidzai.procurement.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Saves one row in po_status_history for every PO status change.
 * These rows build the PO timeline.
 * Used by Surya (PO creation) and Shahiti (send, confirm, receive, close, cancel).
 * Do NOT change the method signature - other modules call it.
 */
@Service
public class PoHistoryService {

    private final PoStatusHistoryRepository historyRepository;
    private final UserRepository userRepository;

    public PoHistoryService(PoStatusHistoryRepository historyRepository, UserRepository userRepository) {
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
    }

    /**
     * Example: record(po, PoStatus.SENT, PoStatus.CONFIRMED, 3L, "Supplier confirmed by email").
     * "from" is null for the first row, when the PO is CREATED.
     */
    @Transactional
    public void record(PurchaseOrder po, PoStatus from, PoStatus to, Long userId, String remarks) {
        PoStatusHistory row = new PoStatusHistory();
        row.setPurchaseOrder(po);
        row.setFromStatus(from == null ? null : from.name());
        row.setToStatus(to.name());
        if (userId != null) {
            row.setChangedBy(userRepository.getReferenceById(userId));
        }
        row.setRemarks(remarks != null && remarks.length() > 500 ? remarks.substring(0, 500) : remarks);
        historyRepository.save(row);
    }
}