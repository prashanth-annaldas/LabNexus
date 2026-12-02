package com.campus.lab_resource_platform.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceItemResponse {

    private Long id;
    private Long usageChargeId;
    private String description;
    private Integer usedMinutes;
    private BigDecimal hourlyRate;
    private BigDecimal amount;
}
