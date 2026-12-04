
package com.campus.lab_resource_platform.billing.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FinancialSummaryResponse {

    private Long institutionId;

    private Instant periodStart;

    private Instant periodEnd;

    // Invoices issued by this institution
    private BigDecimal totalIssuedAmount;
    private BigDecimal paidIssuedAmount;
    private BigDecimal outstandingIssuedAmount;
    private BigDecimal overdueIssuedAmount;

    // Invoices received by this institution
    private BigDecimal totalReceivedAmount;
    private BigDecimal paidReceivedAmount;
    private BigDecimal outstandingReceivedAmount;
    private BigDecimal overdueReceivedAmount;

    // Eligible charges not yet included in an invoice
    private BigDecimal pendingUninvoicedCharges;
}
