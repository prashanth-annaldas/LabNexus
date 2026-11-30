package com.campus.lab_resource_platform.billing.repository;

import com.campus.lab_resource_platform.billing.entity.ChargeType;
import com.campus.lab_resource_platform.billing.entity.UsageCharge;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.campus.lab_resource_platform.billing.entity.InvoiceChargeStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface UsageChargeRepository extends JpaRepository<UsageCharge, Long> {

    Optional<UsageCharge> findByBookingId(Long bookingId);

    boolean existsByBookingId(Long bookingId);

    Page<UsageCharge> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    @Query("""
        SELECT c FROM UsageCharge c
        WHERE c.institutionId = :institutionId
          AND (:chargeType IS NULL OR c.chargeType = :chargeType)
          AND (:departmentId IS NULL OR c.departmentId = :departmentId)
          AND (:equipmentId IS NULL OR c.equipment.id = :equipmentId)
          AND (:startDate IS NULL OR c.createdAt >= :startDate)
          AND (:endDate IS NULL OR c.createdAt <= :endDate)
        ORDER BY c.createdAt DESC
    """)
    Page<UsageCharge> findByInstitutionWithFilters(
            @Param("institutionId") Long institutionId,
            @Param("chargeType") ChargeType chargeType,
            @Param("departmentId") Long departmentId,
            @Param("equipmentId") Long equipmentId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate,
            Pageable pageable
    );

    @Query("""
        SELECT c FROM UsageCharge c
        WHERE c.institutionId = :institutionId
          AND (:startDate IS NULL OR c.createdAt >= :startDate)
          AND (:endDate IS NULL OR c.createdAt <= :endDate)
        ORDER BY c.createdAt DESC
    """)
    List<UsageCharge> findAllByInstitutionInPeriod(
            @Param("institutionId") Long institutionId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT c FROM UsageCharge c
        WHERE c.departmentId = :departmentId
          AND c.createdAt >= :startDate
          AND c.createdAt <= :endDate
    """)
    List<UsageCharge> findByDepartmentInPeriod(
            @Param("departmentId") Long departmentId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );
           @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT c FROM UsageCharge c
        WHERE c.institutionId = :institutionId
          AND c.chargeType = :chargeType
          AND c.invoiceStatus = :invoiceStatus
          AND c.departmentId IS NOT NULL
          AND c.createdAt >= :periodStart
          AND c.createdAt <= :periodEnd
        ORDER BY c.id ASC
    """)
    List<UsageCharge> findEligibleChargesForInvoice(
            @Param("institutionId") Long institutionId,
            @Param("chargeType") ChargeType chargeType,
            @Param("invoiceStatus") InvoiceChargeStatus invoiceStatus,
            @Param("periodStart") Instant periodStart,
            @Param("periodEnd") Instant periodEnd
    );


    @Query("""
        SELECT COALESCE(SUM(c.totalCharge), 0)
        FROM UsageCharge c
        WHERE c.institutionId = :institutionId
          AND c.invoiceStatus = :invoiceStatus
          AND c.chargeType IN :chargeTypes
          AND c.departmentId IS NOT NULL
          AND c.createdAt >= :periodStart
          AND c.createdAt <= :periodEnd
    """)
    java.math.BigDecimal sumPendingUninvoicedCharges(
            @Param("institutionId") Long institutionId,
            @Param("invoiceStatus") InvoiceChargeStatus invoiceStatus,
            @Param("chargeTypes") List<ChargeType> chargeTypes,
            @Param("periodStart") Instant periodStart,
            @Param("periodEnd") Instant periodEnd
    );

}
