
package com.campus.lab_resource_platform.billing.repository;

import com.campus.lab_resource_platform.billing.entity.Chargeback;
import com.campus.lab_resource_platform.billing.entity.ChargebackStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChargebackRepository
        extends JpaRepository<Chargeback, Long> {

    boolean existsByUsageChargeId(Long usageChargeId);

    List<Chargeback> findByInstitutionIdOrderByCreatedAtDesc(
            Long institutionId
    );

    List<Chargeback> findByInstitutionIdAndStatusOrderByCreatedAtDesc(
            Long institutionId,
            ChargebackStatus status
    );

    List<Chargeback> findByInstitutionIdAndDepartmentIdOrderByCreatedAtDesc(
            Long institutionId,
            Long departmentId
    );
}
