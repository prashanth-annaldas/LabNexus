
package com.campus.lab_resource_platform.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(
        name = "invoice_items",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_invoice_item_usage_charge",
                        columnNames = "usage_charge_id"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvoiceItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usage_charge_id", nullable = false, unique = true)
    private UsageCharge usageCharge;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(name = "used_minutes", nullable = false)
    private Integer usedMinutes;

    @Column(name = "hourly_rate", nullable = false, precision = 12, scale = 2)
    private BigDecimal hourlyRate;

    @Column(name = "amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;
}
