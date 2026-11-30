
package com.campus.lab_resource_platform.billing.repository;

import com.campus.lab_resource_platform.billing.entity.InvoiceItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InvoiceItemRepository extends JpaRepository<InvoiceItem, Long> {

    List<InvoiceItem> findByInvoiceId(Long invoiceId);

    boolean existsByUsageChargeId(Long usageChargeId);

    List<InvoiceItem> findByUsageChargeIdIn(List<Long> usageChargeIds);

    long countByInvoiceId(Long invoiceId);
}
