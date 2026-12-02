
package com.campus.lab_resource_platform.billing.repository;

import com.campus.lab_resource_platform.billing.entity.InvoiceNumberCounter;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceNumberCounterRepository
        extends JpaRepository<InvoiceNumberCounter, Integer>,
                InvoiceNumberCounterRepositoryCustom {
}
