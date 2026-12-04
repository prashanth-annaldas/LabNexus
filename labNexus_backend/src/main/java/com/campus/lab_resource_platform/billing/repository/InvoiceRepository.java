
package com.campus.lab_resource_platform.billing.repository;

import com.campus.lab_resource_platform.billing.entity.Invoice;
import com.campus.lab_resource_platform.billing.entity.InvoiceStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceRepository
        extends JpaRepository<Invoice, Long> {

    Optional<Invoice> findByInvoiceNumber(String invoiceNumber);

    Optional<Invoice>
    findByOwnerInstitutionIdAndPartnerInstitutionIdAndBillingYearAndBillingMonth(
            Long ownerInstitutionId,
            Long partnerInstitutionId,
            Integer billingYear,
            Integer billingMonth
    );

    List<Invoice> findByOwnerInstitutionIdOrderByCreatedAtDesc(
            Long ownerInstitutionId
    );

    List<Invoice> findByPartnerInstitutionIdOrderByCreatedAtDesc(
            Long partnerInstitutionId
    );

    List<Invoice> findByOwnerInstitutionIdAndStatusOrderByCreatedAtDesc(
            Long ownerInstitutionId,
            InvoiceStatus status
    );

    // Used by automatic overdue invoice detection
    List<Invoice> findByStatus(InvoiceStatus status);
}
