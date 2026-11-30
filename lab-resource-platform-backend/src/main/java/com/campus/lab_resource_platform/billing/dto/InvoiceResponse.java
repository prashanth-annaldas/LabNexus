
package com.campus.lab_resource_platform.billing.dto;

import com.campus.lab_resource_platform.billing.entity.InvoiceStatus;
import com.campus.lab_resource_platform.billing.entity.InvoiceType;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvoiceResponse {

    private Long id;
    private String invoiceNumber;
    private InvoiceType invoiceType;

    private Long issuerInstitutionId;
    private Long billedInstitutionId;
    private Long billedDepartmentId;

    private Instant periodStart;
    private Instant periodEnd;

    private BigDecimal subtotal;
    private BigDecimal taxPercentage;
    private BigDecimal taxAmount;
    private BigDecimal total;

    private LocalDate dueDate;
    private InvoiceStatus status;

    private Instant issuedAt;
    private Instant paidAt;
    private Instant cancelledAt;
    private Instant createdAt;

    private boolean overdue;
}
