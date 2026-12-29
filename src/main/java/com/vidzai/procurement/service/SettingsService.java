package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.ApprovalRuleSetting;
import com.vidzai.procurement.dto.ApprovalRuleUpdateRequest;
import com.vidzai.procurement.dto.SelectionWeights;
import com.vidzai.procurement.dto.SettingsResponse;
import com.vidzai.procurement.dto.SettingsUpdateRequest;
import com.vidzai.procurement.entity.AppSetting;
import com.vidzai.procurement.entity.ApprovalRule;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.AppSettingRepository;
import com.vidzai.procurement.repository.ApprovalRuleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Admin settings: supplier scoring weights, automatic escalation on/off, and the approval levels
 * (from which amount a level applies, e.g. Finance from ₹1,00,000, and each level's deadline in hours).
 * Reading the weights works for everyone (used by supplier selection); changing anything is Admin only.
 */
@Service
public class SettingsService {

    static final String WEIGHT_PRICE = "SELECTION_WEIGHT_PRICE";
    static final String WEIGHT_RATING = "SELECTION_WEIGHT_RATING";
    static final String WEIGHT_ONTIME = "SELECTION_WEIGHT_ONTIME";
    static final String WEIGHT_DELIVERY = "SELECTION_WEIGHT_DELIVERY";
    static final String ESCALATION_ENABLED = "ESCALATION_ENABLED";
    static final String REVIEW_RATING = "SUPPLIER_REVIEW_RATING";
    static final BigDecimal DEFAULT_REVIEW_RATING = new BigDecimal("2.5");

    private final AppSettingRepository settingRepository;
    private final ApprovalRuleRepository ruleRepository;
    private final UserAccessService userAccessService;
    private final AuditLogService auditLogService;

    public SettingsService(AppSettingRepository settingRepository,
                           ApprovalRuleRepository ruleRepository,
                           UserAccessService userAccessService,
                           AuditLogService auditLogService) {
        this.settingRepository = settingRepository;
        this.ruleRepository = ruleRepository;
        this.userAccessService = userAccessService;
        this.auditLogService = auditLogService;
    }

    // ---------- read (used by other services) ----------

    @Transactional(readOnly = true)
    public SelectionWeights weights() {
        return new SelectionWeights(
                intValue(WEIGHT_PRICE, SelectionWeights.DEFAULT.price()),
                intValue(WEIGHT_RATING, SelectionWeights.DEFAULT.rating()),
                intValue(WEIGHT_ONTIME, SelectionWeights.DEFAULT.onTime()),
                intValue(WEIGHT_DELIVERY, SelectionWeights.DEFAULT.delivery()));
    }

    @Transactional(readOnly = true)
    public boolean escalationEnabled() {
        return settingRepository.findById(ESCALATION_ENABLED)
                .map(setting -> Boolean.parseBoolean(setting.getValue()))
                .orElse(true);
    }

    /** Supplier rating (out of 5) below which Admin is asked to review the supplier. */
    @Transactional(readOnly = true)
    public BigDecimal reviewRating() {
        return settingRepository.findById(REVIEW_RATING)
                .map(setting -> {
                    try {
                        return new BigDecimal(setting.getValue().trim());
                    } catch (NumberFormatException ex) {
                        return DEFAULT_REVIEW_RATING;
                    }
                })
                .orElse(DEFAULT_REVIEW_RATING);
    }

    // ---------- Admin page ----------

    @Transactional(readOnly = true)
    public SettingsResponse get(Long userId) {
        userAccessService.requireAnyRole(userId, "ADMIN");
        return current();
    }

    @Transactional
    public SettingsResponse update(Long userId, SettingsUpdateRequest body) {
        userAccessService.requireAnyRole(userId, "ADMIN");
        int total = body.price() + body.rating() + body.onTime() + body.delivery();
        if (total != 100) {
            throw new BadRequestException("The four weights must add up to 100 (now " + total + ")");
        }
        if (body.reviewRating() != null
                && (body.reviewRating().compareTo(BigDecimal.ONE) < 0 || body.reviewRating().compareTo(new BigDecimal("5")) > 0)) {
            throw new BadRequestException("Review rating must be between 1 and 5");
        }
        save(WEIGHT_PRICE, String.valueOf(body.price()), userId);
        save(WEIGHT_RATING, String.valueOf(body.rating()), userId);
        save(WEIGHT_ONTIME, String.valueOf(body.onTime()), userId);
        save(WEIGHT_DELIVERY, String.valueOf(body.delivery()), userId);
        save(ESCALATION_ENABLED, String.valueOf(body.escalationEnabled()), userId);
        if (body.reviewRating() != null) {
            save(REVIEW_RATING, body.reviewRating().setScale(1, java.math.RoundingMode.HALF_UP).toPlainString(), userId);
        }
        auditLogService.log("SETTINGS", 0L, "UPDATE", userId,
                "Supplier weights " + body.price() + "/" + body.rating() + "/" + body.onTime() + "/" + body.delivery()
                        + ", escalation " + (body.escalationEnabled() ? "on" : "off"));
        return current();
    }

    @Transactional
    public SettingsResponse updateRule(Long userId, Long ruleId, ApprovalRuleUpdateRequest body) {
        userAccessService.requireAnyRole(userId, "ADMIN");
        ApprovalRule rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Approval level not found"));
        if (rule.getMaxAmount() != null && body.minAmount().compareTo(rule.getMaxAmount()) > 0) {
            throw new BadRequestException("The starting amount cannot be above the level's maximum");
        }
        // Manager and Procurement review every request; only the Finance level can be switched off
        if (!body.active() && rule.getApprovalLevel() < 3) {
            throw new BadRequestException("Levels 1 and 2 are always needed; only level 3 can be switched off");
        }
        if (rule.getApprovalLevel() < 3 && body.minAmount().compareTo(BigDecimal.ZERO) != 0) {
            throw new BadRequestException("Levels 1 and 2 apply to every amount");
        }

        String before = "from ₹" + rule.getMinAmount() + ", " + rule.getSlaHours() + " h, " + (rule.isActive() ? "on" : "off");
        rule.setMinAmount(body.minAmount());
        rule.setSlaHours(body.slaHours());
        rule.setActive(body.active());
        ruleRepository.save(rule);
        auditLogService.log("SETTINGS", rule.getId(), "APPROVAL_LEVEL_" + rule.getApprovalLevel(), userId,
                "Level " + rule.getApprovalLevel() + " changed: " + before + " → from ₹" + body.minAmount() + ", "
                        + body.slaHours() + " h, " + (body.active() ? "on" : "off"));
        return current();
    }

    // ---------- helpers ----------

    private SettingsResponse current() {
        return new SettingsResponse(weights(), escalationEnabled(), reviewRating(),
                ruleRepository.findAllByOrderByApprovalLevelAsc().stream().map(ApprovalRuleSetting::from).toList());
    }

    private int intValue(String key, int fallback) {
        return settingRepository.findById(key)
                .map(setting -> {
                    try {
                        return Integer.parseInt(setting.getValue().trim());
                    } catch (NumberFormatException ex) {
                        return fallback;
                    }
                })
                .orElse(fallback);
    }

    private void save(String key, String value, Long userId) {
        AppSetting setting = settingRepository.findById(key).orElseGet(() -> {
            AppSetting created = new AppSetting();
            created.setKey(key);
            return created;
        });
        setting.setValue(value);
        setting.setUpdatedBy(userId);
        settingRepository.save(setting);
    }
}
