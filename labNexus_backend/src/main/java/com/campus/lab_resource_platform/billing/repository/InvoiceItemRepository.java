
package com.campus.lab_resource_platform.billing.repository;

import com.campus.lab_resource_platform.billing.entity.InvoiceItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InvoiceItemRepository extends JpaRepository<InvoiceItem, Long> {

    List<InvoiceItem> findByInvoiceId(Long invoiceId);

    boolean existsByUsageChargeId(Long usageChargeId);

    List<InvoiceItem> findByInvoiceIdOrderByIdAsc(Long invoiceId);
}
