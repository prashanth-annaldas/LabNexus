
package com.campus.lab_resource_platform.billing.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvoiceDetailResponse {

    private InvoiceResponse invoice;

    private List<InvoiceItemResponse> items;
}
