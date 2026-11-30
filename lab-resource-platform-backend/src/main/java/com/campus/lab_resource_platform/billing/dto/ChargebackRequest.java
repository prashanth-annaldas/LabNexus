
package com.campus.lab_resource_platform.billing.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ChargebackRequest {

    @NotNull(message = "Usage charge ID is required")
    @Positive(message = "Usage charge ID must be positive")
    private Long usageChargeId;

    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    private String reason;
}
