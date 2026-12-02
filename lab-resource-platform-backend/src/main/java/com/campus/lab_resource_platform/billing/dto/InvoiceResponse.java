package com.campus.lab_resource_platform.billing.dto;

import com.campus.lab_resource_platform.billing.entity.InvoiceStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceResponse {

    private Long id;
    private String invoiceNumber;

    private Long ownerInstitutionId;
    private Long partnerInstitutionId;

    private Integer billingYear;
    private Integer billingMonth;

    private BigDecimal subtotal;
    private BigDecimal totalAmount;

    private InvoiceStatus status;

    private LocalDate invoiceDate;
    private LocalDate dueDate;
    private Instant paidAt;

    private List<InvoiceItemResponse> items;
}
