
package com.campus.lab_resource_platform.billing.dto;

import com.campus.lab_resource_platform.billing.entity.InvoiceType;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvoiceGenerationRequest {

    @NotNull(message = "Invoice type is required")
    private InvoiceType invoiceType;

    @NotNull(message = "Period start is required")
    private Instant periodStart;

    @NotNull(message = "Period end is required")
    private Instant periodEnd;
}
