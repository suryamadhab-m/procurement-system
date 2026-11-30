package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.AuditLogResponse;
import com.vidzai.procurement.entity.AuditLog;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.repository.AuditLogRepository;
import com.vidzai.procurement.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Reads the audit log. Only ADMIN and FINANCE may look at it. */
@Service
public class AuditQueryService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final UserAccessService userAccessService;

    public AuditQueryService(AuditLogRepository auditLogRepository,
                             UserRepository userRepository,
                             UserAccessService userAccessService) {
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
        this.userAccessService = userAccessService;
    }

    /** History of one thing (e.g. REQUISITION 12), newest first. 403 unless ADMIN or FINANCE. */
    @Transactional(readOnly = true)
    public List<AuditLogResponse> history(String entityType, Long entityId, Long userId) {
        userAccessService.requireAnyRole(userId, "ADMIN", "FINANCE");

        List<AuditLog> rows = auditLogRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDesc(entityType.trim().toUpperCase(), entityId);

        Set<Long> actorIds = rows.stream().map(AuditLog::getPerformedBy)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> names = userRepository.findAllById(actorIds).stream()
                .collect(Collectors.toMap(User::getId, User::getFullName));

        return rows.stream()
                .map(a -> AuditLogResponse.from(a, names.get(a.getPerformedBy())))
                .toList();
    }
}