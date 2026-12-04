
package com.campus.lab_resource_platform.billing.dto;

import com.campus.lab_resource_platform.billing.entity.Chargeback;
import com.campus.lab_resource_platform.billing.entity.ChargebackStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChargebackResponse {

    private Long id;
    private Long usageChargeId;
    private Long institutionId;
    private Long departmentId;
    private BigDecimal amount;
    private String reason;
    private ChargebackStatus status;

    private Long requestedById;
    private String requestedByName;

    private Long reviewedById;
    private String reviewedByName;

    private Instant createdAt;
    private Instant updatedAt;

    public static ChargebackResponse fromEntity(Chargeback c) {

        return ChargebackResponse.builder()
                .id(c.getId())
                .usageChargeId(
                        c.getUsageCharge() != null
                                ? c.getUsageCharge().getId() : null)
                .institutionId(c.getInstitutionId())
                .departmentId(c.getDepartmentId())
                .amount(c.getAmount())
                .reason(c.getReason())
                .status(c.getStatus())
                .requestedById(
                        c.getRequestedBy() != null
                                ? c.getRequestedBy().getId() : null)
                .requestedByName(
                        c.getRequestedBy() != null
                                ? c.getRequestedBy().getFullName() : null)
                .reviewedById(
                        c.getReviewedBy() != null
                                ? c.getReviewedBy().getId() : null)
                .reviewedByName(
                        c.getReviewedBy() != null
                                ? c.getReviewedBy().getFullName() : null)
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build();
    }
}
