package com.campus.lab_resource_platform.dashboard.service;

import com.campus.lab_resource_platform.billing.entity.DepartmentBudget;
import com.campus.lab_resource_platform.billing.repository.DepartmentBudgetRepository;
import com.campus.lab_resource_platform.booking.entity.Booking;
import com.campus.lab_resource_platform.booking.entity.BookingStatus;
import com.campus.lab_resource_platform.booking.repository.BookingRepository;
import com.campus.lab_resource_platform.college.entity.College;
import com.campus.lab_resource_platform.college.repository.CollegeRepository;
import com.campus.lab_resource_platform.common.exception.ForbiddenException;
import com.campus.lab_resource_platform.dashboard.dto.InstitutionAdminDashboardResponse;
import com.campus.lab_resource_platform.department.entity.Department;
import com.campus.lab_resource_platform.department.repository.DepartmentRepository;
import com.campus.lab_resource_platform.equipment.entity.Equipment;
import com.campus.lab_resource_platform.equipment.repository.EquipmentRepository;
import com.campus.lab_resource_platform.institution.service.InstitutionService;
import com.campus.lab_resource_platform.maintenance.entity.WorkOrder;
import com.campus.lab_resource_platform.maintenance.entity.WorkOrderStatus;
import com.campus.lab_resource_platform.maintenance.repository.WorkOrderRepository;
import com.campus.lab_resource_platform.billing.entity.UsageCharge;
import com.campus.lab_resource_platform.billing.repository.UsageChargeRepository;
import com.campus.lab_resource_platform.user.entity.User;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class InstitutionAdminDashboardService {

    private static final ZoneId PLATFORM_ZONE = ZoneId.of("Asia/Kolkata");
    private static final double STANDARD_MONTHLY_OP_HOURS = 240.0;

    private final EquipmentRepository equipmentRepository;
    private final BookingRepository bookingRepository;
    private final DepartmentRepository departmentRepository;
    private final CollegeRepository collegeRepository;
    private final WorkOrderRepository workOrderRepository;
    private final DepartmentBudgetRepository budgetRepository;
    private final UsageChargeRepository usageChargeRepository;
    private final InstitutionService institutionService;

    public InstitutionAdminDashboardService(
            EquipmentRepository equipmentRepository,
            BookingRepository bookingRepository,
            DepartmentRepository departmentRepository,
            CollegeRepository collegeRepository,
            WorkOrderRepository workOrderRepository,
            DepartmentBudgetRepository budgetRepository,
            UsageChargeRepository usageChargeRepository,
            InstitutionService institutionService) {
        this.equipmentRepository = equipmentRepository;
        this.bookingRepository = bookingRepository;
        this.departmentRepository = departmentRepository;
        this.collegeRepository = collegeRepository;
        this.workOrderRepository = workOrderRepository;
        this.budgetRepository = budgetRepository;
        this.usageChargeRepository = usageChargeRepository;
        this.institutionService = institutionService;
    }

    @Transactional(readOnly = true)
    public InstitutionAdminDashboardResponse getInstitutionDashboard(User currentUser, Long requestedInstId) {
        validateAdminAccess(currentUser);

        Long instId = requestedInstId != null ? requestedInstId
                : (currentUser.getInstitutionId() != null ? currentUser.getInstitutionId() : currentUser.getCollegeId());
        if (instId == null) {
            instId = 1L;
        }

        String institutionName = institutionService.getInstitutionName(instId);
        Instant now = Instant.now();
        Instant thirtyDaysAgo = now.minus(Duration.ofDays(30));

        // 1. Fetch all equipment in institution
        List<Equipment> allEquipment = equipmentRepository.findByInstitutionIdOrCollegeId(instId, instId);
        long totalEquipment = allEquipment.size();

        // 2. Fetch departments
        List<Department> departments = departmentRepository.findByCollegeIdOrInstitutionId(instId, instId);
        if (departments.isEmpty()) {
            departments = departmentRepository.findAll();
        }
        Map<Long, String> deptNameMap = departments.stream()
                .collect(Collectors.toMap(Department::getId, Department::getName, (a, b) -> a));

        // Group equipment by department
        Map<Long, List<Equipment>> equipmentByDept = allEquipment.stream()
                .filter(e -> e.getDepartmentId() != null)
                .collect(Collectors.groupingBy(Equipment::getDepartmentId));

        Map<String, Long> distribution = new LinkedHashMap<>();
        for (Department d : departments) {
            long count = equipmentByDept.getOrDefault(d.getId(), Collections.emptyList()).size();
            distribution.put(d.getName(), count);
        }

        // 3. Fetch all bookings for the institution in the past 30 days
        Set<Long> allEqIds = allEquipment.stream().map(Equipment::getId).collect(Collectors.toSet());
        List<Booking> allBookings = bookingRepository.findBookingsInDateRangeForEquipments(allEqIds, thirtyDaysAgo, now);

        // Group bookings by equipment
        Map<Long, List<Booking>> bookingsByEq = allBookings.stream()
                .filter(b -> b.getEquipment() != null)
                .collect(Collectors.groupingBy(b -> b.getEquipment().getId()));

        // Group bookings by department
        Map<Long, List<Booking>> bookingsByDept = allBookings.stream()
                .filter(b -> b.getEquipment() != null && b.getEquipment().getDepartmentId() != null)
                .collect(Collectors.groupingBy(b -> b.getEquipment().getDepartmentId()));

        // 4. Cross-Department Utilization Comparison
        List<InstitutionAdminDashboardResponse.DepartmentUtilizationSummaryDto> crossDeptUtil = new ArrayList<>();
        double instSumUsedHours = 0.0;
        double instSumAvailHours = 0.0;

        for (Department d : departments) {
            List<Equipment> dEqList = equipmentByDept.getOrDefault(d.getId(), Collections.emptyList());
            double dUsedHours = 0.0;
            double dAvailHours = dEqList.size() * STANDARD_MONTHLY_OP_HOURS;

            for (Equipment eq : dEqList) {
                List<Booking> eqBookings = bookingsByEq.getOrDefault(eq.getId(), Collections.emptyList());
                for (Booking b : eqBookings) {
                    if (b.getStatus() == BookingStatus.COMPLETED || b.getStatus() == BookingStatus.IN_USE || b.getStatus() == BookingStatus.CONFIRMED) {
                        if (b.getStartTime() != null && b.getEndTime() != null) {
                            dUsedHours += Math.max(0, Duration.between(b.getStartTime(), b.getEndTime()).toMinutes()) / 60.0;
                        }
                    }
                }
            }

            double dUtilRate = dAvailHours > 0 ? (dUsedHours / dAvailHours) * 100.0 : 0.0;
            dUtilRate = Math.min(100.0, Math.round(dUtilRate * 10.0) / 10.0);

            instSumUsedHours += dUsedHours;
            instSumAvailHours += dAvailHours;

            crossDeptUtil.add(InstitutionAdminDashboardResponse.DepartmentUtilizationSummaryDto.builder()
                    .departmentId(d.getId())
                    .departmentName(d.getName())
                    .equipmentCount(dEqList.size())
                    .utilizationRate(dUtilRate)
                    .totalHours(Math.round(dUsedHours * 10.0) / 10.0)
                    .build());
        }

        double overallInstUtilRate = instSumAvailHours > 0 ? (instSumUsedHours / instSumAvailHours) * 100.0 : 0.0;
        overallInstUtilRate = Math.min(100.0, Math.round(overallInstUtilRate * 10.0) / 10.0);

        // 5. Department Booking Comparison & No-Show
        List<InstitutionAdminDashboardResponse.DepartmentBookingSummaryDto> deptBookingsSummary = new ArrayList<>();
        long instTotalCompleted = 0;
        long instTotalNoShow = 0;
        long instTotalInUse = 0;

        for (Department d : departments) {
            List<Booking> dBookings = bookingsByDept.getOrDefault(d.getId(), Collections.emptyList());
            long dCompleted = 0;
            long dNoShow = 0;
            for (Booking b : dBookings) {
                if (b.getStatus() == BookingStatus.COMPLETED) dCompleted++;
                else if (b.getStatus() == BookingStatus.NO_SHOW) dNoShow++;
                else if (b.getStatus() == BookingStatus.IN_USE) instTotalInUse++;
            }
            instTotalCompleted += dCompleted;
            instTotalNoShow += dNoShow;

            long dDenom = dCompleted + dNoShow;
            double dNoShowRate = dDenom > 0 ? ((double) dNoShow / dDenom) * 100.0 : 0.0;

            deptBookingsSummary.add(InstitutionAdminDashboardResponse.DepartmentBookingSummaryDto.builder()
                    .departmentId(d.getId())
                    .departmentName(d.getName())
                    .totalBookings(dBookings.size())
                    .completedBookings(dCompleted)
                    .noShowBookings(dNoShow)
                    .noShowRate(Math.round(dNoShowRate * 10.0) / 10.0)
                    .build());
        }

        long instNoShowDenom = instTotalCompleted + instTotalNoShow + instTotalInUse;
        double overallNoShowRate = instNoShowDenom > 0 ? ((double) instTotalNoShow / instNoShowDenom) * 100.0 : 0.0;
        overallNoShowRate = Math.round(overallNoShowRate * 10.0) / 10.0;

        // 6. Maintenance and Downtime Across Institution
        List<WorkOrder> completedWorkOrders = workOrderRepository.findByInstitutionWithFilters(
                instId, WorkOrderStatus.COMPLETED, null, null, null, Pageable.unpaged()).getContent();

        long totalDowntimeMins = 0;
        BigDecimal totalMaintCost = BigDecimal.ZERO;
        Map<Long, BigDecimal> maintenanceCostByEquipment = new HashMap<>();

        for (WorkOrder wo : completedWorkOrders) {
            if (wo.getActualStartDate() != null && wo.getActualEndDate() != null) {
                totalDowntimeMins += Math.max(0, Duration.between(wo.getActualStartDate(), wo.getActualEndDate()).toMinutes());
            }
            if (wo.getCost() != null) {
                totalMaintCost = totalMaintCost.add(wo.getCost());
                if (wo.getEquipment() != null) {
                    Long eqId = wo.getEquipment().getId();
                    maintenanceCostByEquipment.put(eqId, maintenanceCostByEquipment.getOrDefault(eqId, BigDecimal.ZERO).add(wo.getCost()));
                }
            }
        }

        // 7. Sharing Volume
        List<Booking> sharingBookings = allBookings.stream()
                .filter(b -> b.isExternal() || b.getSharingAgreementId() != null)
                .collect(Collectors.toList());

        double totalSharedHours = sharingBookings.stream()
                .mapToDouble(b -> Duration.between(b.getStartTime(), b.getEndTime()).toMinutes() / 60.0)
                .sum();

        // 8. Financials: Asset Value, Cost per Utilization Hour, Department Budgets
        BigDecimal totalAssetValue = allEquipment.stream()
                .map(e -> e.getPurchaseCost() != null ? e.getPurchaseCost() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal costPerUtilHour = BigDecimal.ZERO;
        if (instSumUsedHours > 0) {
            costPerUtilHour = totalMaintCost.divide(BigDecimal.valueOf(instSumUsedHours), 2, RoundingMode.HALF_UP);
        }

        List<DepartmentBudget> budgets = budgetRepository.findByInstitutionWithFilters(instId, null, null);
        List<UsageCharge> allCharges = usageChargeRepository.findAllByInstitutionInPeriod(instId, thirtyDaysAgo, now);
        Map<Long, BigDecimal> chargesByDept = allCharges.stream()
                .filter(c -> c.getDepartmentId() != null && c.getTotalCharge() != null)
                .collect(Collectors.groupingBy(
                        UsageCharge::getDepartmentId,
                        Collectors.reducing(BigDecimal.ZERO, UsageCharge::getTotalCharge, BigDecimal::add)
                ));

        List<InstitutionAdminDashboardResponse.DepartmentBudgetSummaryDto> budgetSummaries = budgets.stream()
                .map(b -> {
                    BigDecimal alloc = b.getAllocatedAmount() != null ? b.getAllocatedAmount() : BigDecimal.ZERO;
                    Long dId = b.getDepartment() != null ? b.getDepartment().getId() : null;
                    BigDecimal spent = chargesByDept.getOrDefault(dId, BigDecimal.ZERO);
                    BigDecimal remaining = alloc.subtract(spent);
                    double spentPct = alloc.compareTo(BigDecimal.ZERO) > 0
                            ? spent.divide(alloc, 4, RoundingMode.HALF_UP).doubleValue() * 100.0 : 0.0;
                    return InstitutionAdminDashboardResponse.DepartmentBudgetSummaryDto.builder()
                            .departmentId(dId)
                            .departmentName(b.getDepartment() != null ? b.getDepartment().getName() : "General")
                            .allocatedBudget(alloc)
                            .spentBudget(spent)
                            .remainingBudget(remaining)
                            .spentPercentage(Math.round(spentPct * 10.0) / 10.0)
                            .build();
                })
                .collect(Collectors.toList());

        // 9. Equipment Lifecycle and ROI Metrics
        LocalDate today = LocalDate.now(PLATFORM_ZONE);
        List<InstitutionAdminDashboardResponse.EquipmentLifecycleRoiDto> lifecycleList = new ArrayList<>();

        for (Equipment eq : allEquipment) {
            BigDecimal pCost = eq.getPurchaseCost() != null ? eq.getPurchaseCost() : BigDecimal.ZERO;
            BigDecimal mCost = maintenanceCostByEquipment.getOrDefault(eq.getId(), BigDecimal.ZERO);

            double ageYears = 1.0;
            if (eq.getPurchaseDate() != null) {
                long days = Period.between(eq.getPurchaseDate(), today).getDays()
                        + (long) Period.between(eq.getPurchaseDate(), today).getMonths() * 30
                        + (long) Period.between(eq.getPurchaseDate(), today).getYears() * 365;
                ageYears = Math.max(0.1, days / 365.25);
            }

            List<Booking> eqBookings = bookingsByEq.getOrDefault(eq.getId(), Collections.emptyList());
            double totalHours = eqBookings.stream()
                    .filter(b -> b.getStatus() == BookingStatus.COMPLETED || b.getStatus() == BookingStatus.IN_USE || b.getStatus() == BookingStatus.CONFIRMED)
                    .mapToDouble(b -> Duration.between(b.getStartTime(), b.getEndTime()).toMinutes() / 60.0)
                    .sum();

            BigDecimal rev = eqBookings.stream()
                    .map(b -> b.getActualFee() != null ? b.getActualFee() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            double maintRatio = pCost.compareTo(BigDecimal.ZERO) > 0
                    ? mCost.divide(pCost, 4, RoundingMode.HALF_UP).doubleValue() * 100.0 : 0.0;

            BigDecimal effectivePerHour = BigDecimal.ZERO;
            if (totalHours > 0) {
                effectivePerHour = pCost.add(mCost).divide(BigDecimal.valueOf(totalHours), 2, RoundingMode.HALF_UP);
            }

            String lifecycleStatus;
            if (maintRatio > 50.0) {
                lifecycleStatus = "HIGH_MAINTENANCE";
            } else if (ageYears >= 7.0) {
                lifecycleStatus = "END_OF_LIFE";
            } else if (totalHours == 0.0) {
                lifecycleStatus = "UNDERUTILIZED";
            } else {
                lifecycleStatus = "OPTIMAL";
            }

            lifecycleList.add(InstitutionAdminDashboardResponse.EquipmentLifecycleRoiDto.builder()
                    .equipmentId(eq.getId())
                    .equipmentName(eq.getName())
                    .assetTag(eq.getAssetTag())
                    .category(resolveCategory(eq))
                    .departmentName(deptNameMap.getOrDefault(eq.getDepartmentId(), "Lab"))
                    .purchaseDate(eq.getPurchaseDate())
                    .ageYears(Math.round(ageYears * 10.0) / 10.0)
                    .purchaseCost(pCost)
                    .totalMaintenanceCost(mCost)
                    .totalUtilizationHours(Math.round(totalHours * 10.0) / 10.0)
                    .revenueGenerated(rev)
                    .maintenanceToPurchaseRatioPercent(Math.round(maintRatio * 10.0) / 10.0)
                    .effectiveCostPerHour(effectivePerHour)
                    .lifecycleStatus(lifecycleStatus)
                    .build());
        }

        List<InstitutionAdminDashboardResponse.EquipmentLifecycleRoiDto> underutilized = lifecycleList.stream()
                .filter(e -> "UNDERUTILIZED".equals(e.getLifecycleStatus()))
                .collect(Collectors.toList());

        return InstitutionAdminDashboardResponse.builder()
                .institutionId(instId)
                .institutionName(institutionName)
                .totalEquipment(totalEquipment)
                .totalDepartments(departments.size())
                .overallInstitutionUtilizationRate(overallInstUtilRate)
                .departmentEquipmentDistribution(distribution)
                .crossDepartmentUtilization(crossDeptUtil)
                .underutilizedEquipment(underutilized)
                .totalBookings(allBookings.size())
                .departmentBookingComparison(deptBookingsSummary)
                .overallNoShowRate(overallNoShowRate)
                .totalMaintenanceDowntimeMinutes(totalDowntimeMins)
                .totalMaintenanceDowntimeHours(Math.round((totalDowntimeMins / 60.0) * 10.0) / 10.0)
                .totalInterDepartmentSharingVolume(sharingBookings.size())
                .totalSharedHours(Math.round(totalSharedHours * 10.0) / 10.0)
                .totalAssetValue(totalAssetValue)
                .totalMaintenanceExpenditure(totalMaintCost)
                .costPerUtilizationHour(costPerUtilHour)
                .departmentBudgetUtilization(budgetSummaries)
                .equipmentLifecycleAndRoi(lifecycleList)
                .build();
    }

    private String resolveCategory(Equipment eq) {
        if (eq.getCategory() != null && eq.getCategory().getName() != null) {
            return eq.getCategory().getName();
        }
        if (eq.getLegacyCategory() != null && !eq.getLegacyCategory().isBlank()) {
            return eq.getLegacyCategory();
        }
        return "General";
    }

    private void validateAdminAccess(User user) {
        if (user == null) {
            throw new ForbiddenException("Authentication required to access institution dashboard");
        }
        User.Role r = user.getRole();
        if (r != User.Role.INSTITUTION_ADMINISTRATOR && r != User.Role.SYSTEM_ADMINISTRATOR) {
            throw new ForbiddenException("Access denied. Institutional analytics dashboard is reserved for Institution and System Administrators.");
        }
    }
}
