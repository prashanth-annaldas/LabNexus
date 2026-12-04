
package com.campus.lab_resource_platform.billing.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "invoice_number_counters")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvoiceNumberCounter {

    @Id
    @Column(name = "invoice_year")
    private Integer invoiceYear;

    @Column(name = "last_number", nullable = false)
    private Long lastNumber;

    @Version
    private Long version;

    @PrePersist
    protected void onCreate() {
        if (lastNumber == null) {
            lastNumber = 0L;
        }
    }
}
