
package com.campus.lab_resource_platform.billing.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvoiceItemResponse {

    private Long id;
    private Long usageChargeId;
    private Long bookingId;
    private Long equipmentId;
    private BigDecimal amount;
    private Instant createdAt;
}
