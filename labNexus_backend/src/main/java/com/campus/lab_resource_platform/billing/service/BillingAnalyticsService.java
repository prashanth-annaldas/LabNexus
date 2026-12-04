
package com.campus.lab_resource_platform.billing.service;

import com.campus.lab_resource_platform.billing.dto.DepartmentAllocationResponse;
import com.campus.lab_resource_platform.billing.dto.EquipmentCostAnalyticsResponse;
import com.campus.lab_resource_platform.billing.entity.ChargeType;
import com.campus.lab_resource_platform.billing.entity.Chargeback;
import com.campus.lab_resource_platform.billing.entity.ChargebackStatus;
import com.campus.lab_resource_platform.billing.entity.UsageCharge;
import com.campus.lab_resource_platform.billing.repository.ChargebackRepository;
import com.campus.lab_resource_platform.billing.repository.UsageChargeRepository;
import com.campus.lab_resource_platform.common.exception.ForbiddenException;
import com.campus.lab_resource_platform.common.exception.ResourceNotFoundException;
import com.campus.lab_resource_platform.department.entity.Department;
import com.campus.lab_resource_platform.department.repository.DepartmentRepository;
import com.campus.lab_resource_platform.equipment.entity.Equipment;
import com.campus.lab_resource_platform.equipment.repository.EquipmentRepository;
import com.campus.lab_resource_platform.maintenance.entity.WorkOrder;
import com.campus.lab_resource_platform.maintenance.entity.WorkOrderStatus;
import com.campus.lab_resource_platform.maintenance.repository.WorkOrderRepository;
import com.campus.lab_resource_platform.user.entity.User;
import com.campus.lab_resource_platform.user.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BillingAnalyticsService {

    private final UsageChargeRepository chargeRepository;
    private final EquipmentRepository equipmentRepository;
    private final DepartmentRepository departmentRepository;
    private final WorkOrderRepository workOrderRepository;
    private final UserRepository userRepository;
    private final ChargebackRepository chargebackRepository;

    public BillingAnalyticsService(
            UsageChargeRepository chargeRepository,
            EquipmentRepository equipmentRepository,
            DepartmentRepository departmentRepository,
            WorkOrderRepository workOrderRepository,
            UserRepository userRepository,
            ChargebackRepository chargebackRepository) {

        this.chargeRepository = chargeRepository;
        this.equipmentRepository = equipmentRepository;
        this.departmentRepository = departmentRepository;
        this.workOrderRepository = workOrderRepository;
        this.userRepository = userRepository;
        this.chargebackRepository = chargebackRepository;
    }

    // Returns approved chargeback amounts grouped by usage charge ID.
    private Map<Long, BigDecimal> getApprovedChargebackAmounts(
            Long institutionId,
            Instant startDate,
            Instant endDate) {

        List<Chargeback> approvedChargebacks =
                chargebackRepository
                        .findByInstitutionIdAndStatusOrderByCreatedAtDesc(
                                institutionId,
                                ChargebackStatus.APPROVED
                        );

        return approvedChargebacks.stream()
                .filter(cb -> cb.getUsageCharge() != null)
                .filter(cb -> cb.getUsageCharge().getCreatedAt() != null)
                .filter(cb -> {
                    Instant chargeDate = cb.getUsageCharge().getCreatedAt();

                    return !chargeDate.isBefore(startDate)
                            && !chargeDate.isAfter(endDate);
                })
                .collect(Collectors.toMap(
                        cb -> cb.getUsageCharge().getId(),
                        cb -> cb.getAmount() != null
                                ? cb.getAmount()
                                : BigDecimal.ZERO,
                        BigDecimal::add
                ));
    }

    // Calculates the remaining cost after approved chargebacks.
    private BigDecimal getNetCharge(
            UsageCharge charge,
            Map<Long, BigDecimal> approvedAmounts) {

        BigDecimal originalAmount = charge.getTotalCharge() != null
                ? charge.getTotalCharge()
                : BigDecimal.ZERO;

        BigDecimal approvedAmount = approvedAmounts.getOrDefault(
                charge.getId(),
                BigDecimal.ZERO
        );

        return originalAmount.subtract(approvedAmount)
                .max(BigDecimal.ZERO);
    }

    @Transactional(readOnly = true)
    public EquipmentCostAnalyticsResponse getEquipmentCostAnalytics(
            String period,
            String userEmail) {

        User user = getUserByEmail(userEmail);
        validateStaffAccess(user);

        Long instId = user.getInstitutionId() != null
                ? user.getInstitutionId()
                : user.getCollegeId();

        if (instId == null) {
            instId = 1L;
        }

        Instant startDate = resolvePeriodStartDate(period);
        Instant endDate = Instant.now();

        List<UsageCharge> charges =
                chargeRepository.findAllByInstitutionInPeriod(
                        instId,
                        startDate,
                        endDate
                );

        Map<Long, BigDecimal> approvedAmounts =
                getApprovedChargebackAmounts(instId, startDate, endDate);

        List<Equipment> equipmentList =
                equipmentRepository.findByInstitutionIdOrCollegeId(
                        instId,
                        instId
                );

        Map<Long, List<UsageCharge>> chargesByEquipment =
                charges.stream().collect(
                        Collectors.groupingBy(
                                c -> c.getEquipment().getId()
                        )
                );

        double grandTotalHours = 0.0;

        BigDecimal grandInternal = BigDecimal.ZERO;
        BigDecimal grandExternal = BigDecimal.ZERO;
        BigDecimal grandUnassigned = BigDecimal.ZERO;
        BigDecimal grandUsage = BigDecimal.ZERO;
        BigDecimal grandMaintenance = BigDecimal.ZERO;

        List<EquipmentCostAnalyticsResponse.EquipmentCostItemDto> items =
                new ArrayList<>();

        for (Equipment eq : equipmentList) {

            List<UsageCharge> eqCharges =
                    chargesByEquipment.getOrDefault(
                            eq.getId(),
                            Collections.emptyList()
                    );

            int totalMinutes = eqCharges.stream()
                    .mapToInt(UsageCharge::getUsedMinutes)
                    .sum();

            double hours = totalMinutes / 60.0;

            BigDecimal internalCost = BigDecimal.ZERO;
            BigDecimal externalCost = BigDecimal.ZERO;
            BigDecimal unassignedCost = BigDecimal.ZERO;
            BigDecimal totalUsageCost = BigDecimal.ZERO;

            for (UsageCharge c : eqCharges) {

                BigDecimal netAmount =
                        getNetCharge(c, approvedAmounts);

                totalUsageCost = totalUsageCost.add(netAmount);

                if (c.getChargeType() == ChargeType.INTERNAL) {
                    internalCost = internalCost.add(netAmount);

                } else if (c.getChargeType() == ChargeType.EXTERNAL) {
                    externalCost = externalCost.add(netAmount);

                } else if (c.getChargeType() == ChargeType.UNASSIGNED) {
                    unassignedCost = unassignedCost.add(netAmount);
                }
            }

            // Maintenance cost remains separate from usage costs.
            List<WorkOrder> completedWo =
                    workOrderRepository
                            .findByEquipmentIdAndStatusOrderByActualEndDateDesc(
                                    eq.getId(),
                                    WorkOrderStatus.COMPLETED
                            );

            BigDecimal maintCost = completedWo.stream()
                    .map(WorkOrder::getCost)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            grandTotalHours += hours;
            grandInternal = grandInternal.add(internalCost);
            grandExternal = grandExternal.add(externalCost);
            grandUnassigned = grandUnassigned.add(unassignedCost);
            grandUsage = grandUsage.add(totalUsageCost);
            grandMaintenance = grandMaintenance.add(maintCost);

            String deptName = null;

            if (eq.getDepartmentId() != null) {
                deptName = departmentRepository.findById(
                                eq.getDepartmentId()
                        ).map(Department::getName)
                        .orElse("Department " + eq.getDepartmentId());
            }

            items.add(
                    EquipmentCostAnalyticsResponse.EquipmentCostItemDto
                            .builder()
                            .equipmentId(eq.getId())
                            .equipmentName(eq.getName())
                            .assetTag(eq.getAssetTag())
                            .departmentId(eq.getDepartmentId())
                            .departmentName(deptName)
                            .usageHours(
                                    Math.round(hours * 10.0) / 10.0
                            )
                            .internalCost(internalCost)
                            .externalCost(externalCost)
                            .unassignedCost(unassignedCost)
                            .totalUsageCost(totalUsageCost)
                            .maintenanceCost(maintCost)
                            .build()
            );
        }

        return EquipmentCostAnalyticsResponse.builder()
                .period(period != null ? period : "LAST_30_DAYS")
                .institutionId(instId)
                .grandTotalUsageHours(
                        Math.round(grandTotalHours * 10.0) / 10.0
                )
                .grandTotalInternalCost(grandInternal)
                .grandTotalExternalCost(grandExternal)
                .grandTotalUnassignedCost(grandUnassigned)
                .grandTotalUsageCost(grandUsage)
                .grandTotalMaintenanceCost(grandMaintenance)
                .items(items)
                .build();
    }

    @Transactional(readOnly = true)
    public DepartmentAllocationResponse getDepartmentAllocationAnalytics(
            String period,
            Long departmentId,
            String userEmail) {

        User user = getUserByEmail(userEmail);
        validateStaffAccess(user);

        Long instId = user.getInstitutionId() != null
                ? user.getInstitutionId()
                : user.getCollegeId();

        if (instId == null) {
            instId = 1L;
        }

        Instant startDate = resolvePeriodStartDate(period);
        Instant endDate = Instant.now();

        List<UsageCharge> charges =
                chargeRepository.findAllByInstitutionInPeriod(
                        instId,
                        startDate,
                        endDate
                );

        Map<Long, BigDecimal> approvedAmounts =
                getApprovedChargebackAmounts(instId, startDate, endDate);

        List<Department> departments = departmentRepository.findAll();

        BigDecimal grandTotal = BigDecimal.ZERO;
        BigDecimal grandInternal = BigDecimal.ZERO;
        BigDecimal grandExternal = BigDecimal.ZERO;

        Map<Long, List<UsageCharge>> byDept = new HashMap<>();
        List<UsageCharge> unassignedList = new ArrayList<>();

        for (UsageCharge c : charges) {

            BigDecimal netAmount =
                    getNetCharge(c, approvedAmounts);

            grandTotal = grandTotal.add(netAmount);

            if (c.getChargeType() == ChargeType.INTERNAL) {
                grandInternal = grandInternal.add(netAmount);

            } else if (c.getChargeType() == ChargeType.EXTERNAL) {
                grandExternal = grandExternal.add(netAmount);
            }

            if (c.getDepartmentId() != null) {
                byDept.computeIfAbsent(
                        c.getDepartmentId(),
                        k -> new ArrayList<>()
                ).add(c);

            } else {
                unassignedList.add(c);
            }
        }

        List<DepartmentAllocationResponse.DepartmentAllocationItemDto>
                deptDtos = new ArrayList<>();

        for (Department d : departments) {

            if (departmentId != null
                    && !Objects.equals(d.getId(), departmentId)) {
                continue;
            }

            List<UsageCharge> dCharges =
                    byDept.getOrDefault(
                            d.getId(),
                            Collections.emptyList()
                    );

            BigDecimal dInternal = BigDecimal.ZERO;
            BigDecimal dExternal = BigDecimal.ZERO;
            BigDecimal dTotal = BigDecimal.ZERO;

            for (UsageCharge c : dCharges) {

                BigDecimal netAmount =
                        getNetCharge(c, approvedAmounts);

                dTotal = dTotal.add(netAmount);

                if (c.getChargeType() == ChargeType.INTERNAL) {
                    dInternal = dInternal.add(netAmount);

                } else if (c.getChargeType() == ChargeType.EXTERNAL) {
                    dExternal = dExternal.add(netAmount);
                }
            }

            double pct = grandTotal.compareTo(BigDecimal.ZERO) > 0
                    ? dTotal.multiply(BigDecimal.valueOf(100))
                    .divide(
                            grandTotal,
                            2,
                            RoundingMode.HALF_UP
                    ).doubleValue()
                    : 0.0;

            deptDtos.add(
                    DepartmentAllocationResponse
                            .DepartmentAllocationItemDto
                            .builder()
                            .departmentId(d.getId())
                            .departmentName(d.getName())
                            .internalCost(dInternal)
                            .externalCost(dExternal)
                            .totalCost(dTotal)
                            .percentageShare(pct)
                            .sessionsCount(dCharges.size())
                            .build()
            );
        }

        // Unallocated charges
        BigDecimal unallocInternal = BigDecimal.ZERO;
        BigDecimal unallocExternal = BigDecimal.ZERO;
        BigDecimal unallocTotal = BigDecimal.ZERO;

        for (UsageCharge c : unassignedList) {

            BigDecimal netAmount =
                    getNetCharge(c, approvedAmounts);

            unallocTotal = unallocTotal.add(netAmount);

            if (c.getChargeType() == ChargeType.INTERNAL) {
                unallocInternal = unallocInternal.add(netAmount);

            } else if (c.getChargeType() == ChargeType.EXTERNAL) {
                unallocExternal = unallocExternal.add(netAmount);
            }
        }

        double unallocPct = grandTotal.compareTo(BigDecimal.ZERO) > 0
                ? unallocTotal.multiply(BigDecimal.valueOf(100))
                .divide(
                        grandTotal,
                        2,
                        RoundingMode.HALF_UP
                ).doubleValue()
                : 0.0;

        DepartmentAllocationResponse.DepartmentAllocationItemDto
                unallocatedDto =
                DepartmentAllocationResponse
                        .DepartmentAllocationItemDto
                        .builder()
                        .departmentId(null)
                        .departmentName("Unallocated / General")
                        .internalCost(unallocInternal)
                        .externalCost(unallocExternal)
                        .totalCost(unallocTotal)
                        .percentageShare(unallocPct)
                        .sessionsCount(unassignedList.size())
                        .build();

        return DepartmentAllocationResponse.builder()
                .period(period != null ? period : "LAST_30_DAYS")
                .institutionId(instId)
                .grandTotalInternalCost(grandInternal)
                .grandTotalExternalCost(grandExternal)
                .grandTotalCost(grandTotal)
                .departments(deptDtos)
                .unallocated(unallocatedDto)
                .build();
    }

    private Instant resolvePeriodStartDate(String period) {

        if (period == null) {
            return Instant.now().minus(Duration.ofDays(30));
        }

        return switch (period.toUpperCase()) {
            case "LAST_7_DAYS", "7_DAYS" ->
                    Instant.now().minus(Duration.ofDays(7));

            case "LAST_30_DAYS", "30_DAYS", "MONTH" ->
                    Instant.now().minus(Duration.ofDays(30));

            case "LAST_90_DAYS", "90_DAYS", "QUARTER" ->
                    Instant.now().minus(Duration.ofDays(90));

            case "LAST_YEAR", "YEAR" ->
                    Instant.now().minus(Duration.ofDays(365));

            default ->
                    Instant.now().minus(Duration.ofDays(30));
        };
    }

    private void validateStaffAccess(User user) {

        if (user.getRole() != User.Role.INSTITUTION_ADMINISTRATOR
                && user.getRole() != User.Role.DEPARTMENT_HEAD
                && user.getRole() != User.Role.LAB_MANAGER) {

            throw new ForbiddenException(
                    "Only Institution Administrators, Department Heads, and Lab Managers can view billing analytics"
            );
        }
    }

    private User getUserByEmail(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(
                        () -> new ResourceNotFoundException(
                                "User not found with email: " + email
                        )
                );
    }
}
