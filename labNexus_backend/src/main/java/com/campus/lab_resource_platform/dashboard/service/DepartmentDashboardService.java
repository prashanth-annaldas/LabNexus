package com.campus.lab_resource_platform.dashboard.service;

import com.campus.lab_resource_platform.booking.entity.Booking;
import com.campus.lab_resource_platform.booking.entity.BookingStatus;
import com.campus.lab_resource_platform.booking.repository.BookingRepository;
import com.campus.lab_resource_platform.booking.repository.WaitlistRepository;
import com.campus.lab_resource_platform.college.entity.College;
import com.campus.lab_resource_platform.college.repository.CollegeRepository;
import com.campus.lab_resource_platform.common.exception.ForbiddenException;
import com.campus.lab_resource_platform.common.exception.ResourceNotFoundException;
import com.campus.lab_resource_platform.dashboard.dto.DepartmentDashboardResponse;
import com.campus.lab_resource_platform.department.entity.Department;
import com.campus.lab_resource_platform.department.repository.DepartmentRepository;
import com.campus.lab_resource_platform.equipment.entity.Equipment;
import com.campus.lab_resource_platform.equipment.entity.EquipmentStatus;
import com.campus.lab_resource_platform.equipment.repository.EquipmentRepository;
import com.campus.lab_resource_platform.maintenance.entity.MaintenanceRequest;
import com.campus.lab_resource_platform.maintenance.entity.MaintenanceRequestStatus;
import com.campus.lab_resource_platform.maintenance.entity.WorkOrder;
import com.campus.lab_resource_platform.maintenance.entity.WorkOrderStatus;
import com.campus.lab_resource_platform.maintenance.repository.MaintenanceRequestRepository;
import com.campus.lab_resource_platform.maintenance.repository.WorkOrderRepository;
import com.campus.lab_resource_platform.sharing.entity.AgreementStatus;
import com.campus.lab_resource_platform.sharing.entity.SharingAgreement;
import com.campus.lab_resource_platform.sharing.repository.SharingAgreementRepository;
import com.campus.lab_resource_platform.user.entity.User;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DepartmentDashboardService {

    private static final ZoneId PLATFORM_ZONE = ZoneId.of("Asia/Kolkata");
    private static final double STANDARD_MONTHLY_OP_HOURS = 240.0; // 8 hours * 30 days

    private final EquipmentRepository equipmentRepository;
    private final BookingRepository bookingRepository;
    private final WaitlistRepository waitlistRepository;
    private final MaintenanceRequestRepository maintenanceRequestRepository;
    private final WorkOrderRepository workOrderRepository;
    private final SharingAgreementRepository sharingAgreementRepository;
    private final DepartmentRepository departmentRepository;
    private final CollegeRepository collegeRepository;

    public DepartmentDashboardService(
            EquipmentRepository equipmentRepository,
            BookingRepository bookingRepository,
            WaitlistRepository waitlistRepository,
            MaintenanceRequestRepository maintenanceRequestRepository,
            WorkOrderRepository workOrderRepository,
            SharingAgreementRepository sharingAgreementRepository,
            DepartmentRepository departmentRepository,
            CollegeRepository collegeRepository) {
        this.equipmentRepository = equipmentRepository;
        this.bookingRepository = bookingRepository;
        this.waitlistRepository = waitlistRepository;
        this.maintenanceRequestRepository = maintenanceRequestRepository;
        this.workOrderRepository = workOrderRepository;
        this.sharingAgreementRepository = sharingAgreementRepository;
        this.departmentRepository = departmentRepository;
        this.collegeRepository = collegeRepository;
    }

    @Transactional(readOnly = true)
    public DepartmentDashboardResponse getDepartmentDashboard(User currentUser, Long requestedDeptId) {
        validateDepartmentAccess(currentUser);

        Long deptId = resolveDepartmentId(currentUser, requestedDeptId);
        Department department = departmentRepository.findById(deptId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with ID: " + deptId));

        Long collegeId = department.getCollegeId() != null ? department.getCollegeId() : department.getInstitutionId();
        String collegeName = "Campus College";
        if (collegeId != null) {
            collegeName = collegeRepository.findById(collegeId).map(College::getName).orElse("Campus College");
        }

        Instant now = Instant.now();
        Instant thirtyDaysAgo = now.minus(Duration.ofDays(30));

        // 1. Fetch Department Equipment
        List<Equipment> allCollegeEquipment = equipmentRepository.findByInstitutionIdOrCollegeId(collegeId, collegeId);
        List<Equipment> deptEquipment = allCollegeEquipment.stream()
                .filter(e -> deptId.equals(e.getDepartmentId()))
                .collect(Collectors.toList());

        long totalEquipment = deptEquipment.size();
        long availableCount = 0;
        long inUseCount = 0;
        long maintenanceCount = 0;
        long decommissionedCount = 0;

        for (Equipment e : deptEquipment) {
            if (e.getStatus() == EquipmentStatus.AVAILABLE) availableCount++;
            else if (e.getStatus() == EquipmentStatus.IN_USE) inUseCount++;
            else if (e.getStatus() == EquipmentStatus.UNDER_MAINTENANCE) maintenanceCount++;
            else if (e.getStatus() == EquipmentStatus.DECOMMISSIONED) decommissionedCount++;
        }

        // 2. Fetch all bookings for department equipment in past 30 days
        Set<Long> deptEquipmentIds = deptEquipment.stream().map(Equipment::getId).collect(Collectors.toSet());
        List<Booking> deptBookings = bookingRepository.findBookingsInDateRangeForEquipments(deptEquipmentIds, thirtyDaysAgo, now);

        // Group bookings by equipment
        Map<Long, List<Booking>> bookingsByEquipment = deptBookings.stream()
                .filter(b -> b.getEquipment() != null)
                .collect(Collectors.groupingBy(b -> b.getEquipment().getId()));

        // Active waitlist counts
        Map<Long, Long> activeWaitlist = waitlistRepository.countActiveGroupedByEquipment().stream()
                .collect(Collectors.toMap(arr -> (Long) arr[0], arr -> (Long) arr[1], (a, b) -> a));

        // Calculate equipment-wise utilization
        List<DepartmentDashboardResponse.EquipmentUtilizationItemDto> equipWise = new ArrayList<>();
        double sumUsedHours = 0.0;
        double sumAvailableHours = 0.0;

        for (Equipment eq : deptEquipment) {
            List<Booking> eqBookings = bookingsByEquipment.getOrDefault(eq.getId(), Collections.emptyList());
            double usedHours = 0.0;
            for (Booking b : eqBookings) {
                if (b.getStatus() == BookingStatus.COMPLETED || b.getStatus() == BookingStatus.IN_USE || b.getStatus() == BookingStatus.CONFIRMED) {
                    if (b.getStartTime() != null && b.getEndTime() != null) {
                        usedHours += Math.max(0, Duration.between(b.getStartTime(), b.getEndTime()).toMinutes()) / 60.0;
                    }
                }
            }

            double utilRate = STANDARD_MONTHLY_OP_HOURS > 0 ? (usedHours / STANDARD_MONTHLY_OP_HOURS) * 100.0 : 0.0;
            utilRate = Math.min(100.0, Math.round(utilRate * 10.0) / 10.0);

            sumUsedHours += usedHours;
            sumAvailableHours += STANDARD_MONTHLY_OP_HOURS;

            equipWise.add(DepartmentDashboardResponse.EquipmentUtilizationItemDto.builder()
                    .equipmentId(eq.getId())
                    .equipmentName(eq.getName())
                    .assetTag(eq.getAssetTag())
                    .category(resolveCategory(eq))
                    .status(eq.getStatus() != null ? eq.getStatus().name() : "AVAILABLE")
                    .utilizationRate(utilRate)
                    .totalUsedHours(Math.round(usedHours * 10.0) / 10.0)
                    .operatingHoursAvailable(STANDARD_MONTHLY_OP_HOURS)
                    .totalBookings(eqBookings.size())
                    .build());
        }

        double overallUtilRate = sumAvailableHours > 0 ? (sumUsedHours / sumAvailableHours) * 100.0 : 0.0;
        overallUtilRate = Math.min(100.0, Math.round(overallUtilRate * 10.0) / 10.0);

        List<DepartmentDashboardResponse.EquipmentUtilizationItemDto> mostUtilized = equipWise.stream()
                .sorted(Comparator.comparingDouble(DepartmentDashboardResponse.EquipmentUtilizationItemDto::getUtilizationRate).reversed())
                .limit(5)
                .collect(Collectors.toList());

        List<DepartmentDashboardResponse.EquipmentUtilizationItemDto> leastUtilized = equipWise.stream()
                .filter(e -> e.getUtilizationRate() > 0)
                .sorted(Comparator.comparingDouble(DepartmentDashboardResponse.EquipmentUtilizationItemDto::getUtilizationRate))
                .limit(5)
                .collect(Collectors.toList());

        List<DepartmentDashboardResponse.EquipmentUtilizationItemDto> idleEquipment = equipWise.stream()
                .filter(e -> e.getUtilizationRate() == 0.0 && !"DECOMMISSIONED".equals(e.getStatus()))
                .collect(Collectors.toList());

        // Utilization & Booking Trends (last 4 weeks)
        List<DepartmentDashboardResponse.TrendPointDto> utilTrends = new ArrayList<>();
        List<DepartmentDashboardResponse.TrendPointDto> bookTrends = new ArrayList<>();

        for (int w = 3; w >= 0; w--) {
            Instant wStart = now.minus(Duration.ofDays((w + 1) * 7L));
            Instant wEnd = now.minus(Duration.ofDays(w * 7L));
            String label = "Week " + (4 - w);

            List<Booking> weekBookings = deptBookings.stream()
                    .filter(b -> b.getStartTime() != null && !b.getStartTime().isBefore(wStart) && b.getStartTime().isBefore(wEnd))
                    .collect(Collectors.toList());

            double weekHours = weekBookings.stream()
                    .filter(b -> b.getStatus() == BookingStatus.COMPLETED || b.getStatus() == BookingStatus.IN_USE || b.getStatus() == BookingStatus.CONFIRMED)
                    .mapToDouble(b -> Duration.between(b.getStartTime(), b.getEndTime()).toMinutes() / 60.0)
                    .sum();

            double weekAvail = totalEquipment * (STANDARD_MONTHLY_OP_HOURS / 4.0);
            double weekRate = weekAvail > 0 ? Math.min(100.0, Math.round((weekHours / weekAvail) * 1000.0) / 10.0) : 0.0;

            utilTrends.add(DepartmentDashboardResponse.TrendPointDto.builder()
                    .label(label)
                    .value(weekRate)
                    .count((long) weekHours)
                    .build());

            bookTrends.add(DepartmentDashboardResponse.TrendPointDto.builder()
                    .label(label)
                    .value(weekBookings.size())
                    .count(weekBookings.size())
                    .build());
        }

        // 3. Booking Intelligence Metrics
        long totalBookings = deptBookings.size();
        long pending = 0;
        long approved = 0;
        long rejected = 0;
        long cancelled = 0;
        long completed = 0;
        long inUseBookings = 0;
        long noShow = 0;

        for (Booking b : deptBookings) {
            BookingStatus s = b.getStatus();
            if (s == BookingStatus.PENDING_APPROVAL) pending++;
            else if (s == BookingStatus.CONFIRMED) approved++;
            else if (s == BookingStatus.REJECTED) rejected++;
            else if (s == BookingStatus.CANCELLED) cancelled++;
            else if (s == BookingStatus.COMPLETED) completed++;
            else if (s == BookingStatus.IN_USE) inUseBookings++;
            else if (s == BookingStatus.NO_SHOW) noShow++;
        }

        // No-show rate = NO_SHOW / (COMPLETED + NO_SHOW + IN_USE)
        long noShowDenominator = completed + noShow + inUseBookings;
        double noShowRate = noShowDenominator > 0 ? ((double) noShow / noShowDenominator) * 100.0 : 0.0;
        noShowRate = Math.round(noShowRate * 10.0) / 10.0;

        // Peak demand times
        List<DepartmentDashboardResponse.PeakDemandSlotDto> peakSlots = computePeakDemand(deptBookings);

        // High demand equipment
        List<DepartmentDashboardResponse.HighDemandEquipmentDto> highDemand = equipWise.stream()
                .map(eq -> {
                    long waitCount = activeWaitlist.getOrDefault(eq.getEquipmentId(), 0L);
                    return DepartmentDashboardResponse.HighDemandEquipmentDto.builder()
                            .equipmentId(eq.getEquipmentId())
                            .equipmentName(eq.getEquipmentName())
                            .category(eq.getCategory())
                            .bookingCount(eq.getTotalBookings())
                            .waitlistCount(waitCount)
                            .utilizationRate(eq.getUtilizationRate())
                            .build();
                })
                .sorted((a, b) -> Long.compare(b.getBookingCount() + b.getWaitlistCount() * 2, a.getBookingCount() + a.getWaitlistCount() * 2))
                .limit(5)
                .collect(Collectors.toList());

        // 4. Maintenance & Downtime
        List<MaintenanceRequest> activeRequests = maintenanceRequestRepository.findByInstitutionWithFilters(
                collegeId, null, null, null, Pageable.unpaged()).getContent().stream()
                .filter(r -> r.getEquipment() != null && deptEquipmentIds.contains(r.getEquipment().getId()))
                .filter(r -> r.getStatus() == MaintenanceRequestStatus.PENDING)
                .collect(Collectors.toList());

        List<WorkOrder> completedOrders = workOrderRepository.findByInstitutionWithFilters(
                collegeId, WorkOrderStatus.COMPLETED, null, null, null, Pageable.unpaged()).getContent().stream()
                .filter(w -> w.getEquipment() != null && deptEquipmentIds.contains(w.getEquipment().getId()))
                .collect(Collectors.toList());

        long totalDowntimeMins = 0;
        BigDecimal totalMaintCost = BigDecimal.ZERO;
        for (WorkOrder w : completedOrders) {
            if (w.getActualStartDate() != null && w.getActualEndDate() != null) {
                totalDowntimeMins += Math.max(0, Duration.between(w.getActualStartDate(), w.getActualEndDate()).toMinutes());
            }
            if (w.getCost() != null) {
                totalMaintCost = totalMaintCost.add(w.getCost());
            }
        }

        // 5. Sharing & Cross-Lab Utilization
        List<Booking> sharingBookings = deptBookings.stream()
                .filter(b -> b.isExternal() || b.getSharingAgreementId() != null)
                .collect(Collectors.toList());

        double sharedHours = sharingBookings.stream()
                .mapToDouble(b -> Duration.between(b.getStartTime(), b.getEndTime()).toMinutes() / 60.0)
                .sum();

        BigDecimal feesEarned = sharingBookings.stream()
                .map(b -> b.getActualFee() != null ? b.getActualFee() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 6. Procurement Recommendations (Rule-based)
        List<DepartmentDashboardResponse.ProcurementRecommendationDto> procurementRecs = generateProcurementRecommendations(
                equipWise, activeWaitlist, deptBookings);

        return DepartmentDashboardResponse.builder()
                .departmentId(department.getId())
                .departmentName(department.getName())
                .collegeId(collegeId)
                .collegeName(collegeName)
                .totalEquipment(totalEquipment)
                .availableEquipment(availableCount)
                .inUseEquipment(inUseCount)
                .maintenanceEquipment(maintenanceCount)
                .decommissionedEquipment(decommissionedCount)
                .overallUtilizationRate(overallUtilRate)
                .equipmentWiseUtilization(equipWise)
                .mostUtilizedEquipment(mostUtilized)
                .leastUtilizedEquipment(leastUtilized)
                .idleEquipment(idleEquipment)
                .utilizationTrends(utilTrends)
                .totalBookings(totalBookings)
                .pendingApprovals(pending)
                .approvedBookings(approved)
                .rejectedBookings(rejected)
                .cancelledBookings(cancelled)
                .completedBookings(completed)
                .inUseBookings(inUseBookings)
                .noShowCount(noShow)
                .noShowRate(noShowRate)
                .bookingTrends(bookTrends)
                .peakDemandTimes(peakSlots)
                .highDemandEquipment(highDemand)
                .activeMaintenanceRequests(activeRequests.size())
                .equipmentUnderMaintenance(maintenanceCount)
                .totalDowntimeMinutes(totalDowntimeMins)
                .totalDowntimeHours(Math.round((totalDowntimeMins / 60.0) * 10.0) / 10.0)
                .scheduledUpcomingMaintenance(activeRequests.size())
                .unresolvedIssues(activeRequests.size())
                .totalMaintenanceCost(totalMaintCost)
                .externalSharingRequests(sharingBookings.size())
                .interDepartmentBookings(sharingBookings.size())
                .sharedEquipmentHours(Math.round(sharedHours * 10.0) / 10.0)
                .incomingSharingHours(0.0)
                .outgoingSharingHours(Math.round(sharedHours * 10.0) / 10.0)
                .sharingFeesEarned(feesEarned)
                .sharingFeesOwed(BigDecimal.ZERO)
                .procurementRecommendations(procurementRecs)
                .build();
    }

    private List<DepartmentDashboardResponse.ProcurementRecommendationDto> generateProcurementRecommendations(
            List<DepartmentDashboardResponse.EquipmentUtilizationItemDto> equipWise,
            Map<Long, Long> activeWaitlist,
            List<Booking> deptBookings) {

        List<DepartmentDashboardResponse.ProcurementRecommendationDto> recs = new ArrayList<>();

        Map<Long, Long> rejectedByEquipment = deptBookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.REJECTED && b.getEquipment() != null)
                .collect(Collectors.groupingBy(b -> b.getEquipment().getId(), Collectors.counting()));

        for (DepartmentDashboardResponse.EquipmentUtilizationItemDto eq : equipWise) {
            long waitlistCount = activeWaitlist.getOrDefault(eq.getEquipmentId(), 0L);
            long rejectedCount = rejectedByEquipment.getOrDefault(eq.getEquipmentId(), 0L);
            double rate = eq.getUtilizationRate();

            if (rate >= 80.0 || (rate >= 70.0 && (waitlistCount > 0 || rejectedCount > 0))) {
                recs.add(DepartmentDashboardResponse.ProcurementRecommendationDto.builder()
                        .equipmentId(eq.getEquipmentId())
                        .equipmentName(eq.getEquipmentName())
                        .category(eq.getCategory())
                        .action(rate >= 85.0 ? "PROCURE_NEW" : "EXPAND_CAPACITY")
                        .priority("HIGH")
                        .currentUtilizationRate(rate)
                        .waitlistCount(waitlistCount)
                        .rejectedBookingsCount(rejectedCount)
                        .rationale("Critical high demand: Running at " + rate + "% utilization with "
                                + waitlistCount + " waitlist request(s) and " + rejectedCount + " schedule conflict rejection(s). Procuring a duplicate unit will eliminate scheduling bottlenecks.")
                        .build());
            } else if (rate >= 65.0 && waitlistCount > 0) {
                recs.add(DepartmentDashboardResponse.ProcurementRecommendationDto.builder()
                        .equipmentId(eq.getEquipmentId())
                        .equipmentName(eq.getEquipmentName())
                        .category(eq.getCategory())
                        .action("EXPAND_CAPACITY")
                        .priority("MEDIUM")
                        .currentUtilizationRate(rate)
                        .waitlistCount(waitlistCount)
                        .rejectedBookingsCount(rejectedCount)
                        .rationale("Approaching capacity limit (" + rate + "%). Consider extending daily lab operating hours or acquiring secondary modules.")
                        .build());
            } else if (rate == 0.0 && !"DECOMMISSIONED".equals(eq.getStatus())) {
                recs.add(DepartmentDashboardResponse.ProcurementRecommendationDto.builder()
                        .equipmentId(eq.getEquipmentId())
                        .equipmentName(eq.getEquipmentName())
                        .category(eq.getCategory())
                        .action("SHARE_EXTERNALLY")
                        .priority("LOW")
                        .currentUtilizationRate(0.0)
                        .waitlistCount(0)
                        .rejectedBookingsCount(0)
                        .rationale("Asset is currently idle with 0% utilization over the past 30 days. Recommend enabling inter-department sharing or relocating to partner labs to improve asset ROI.")
                        .build());
            }
        }

        return recs;
    }

    private List<DepartmentDashboardResponse.PeakDemandSlotDto> computePeakDemand(List<Booking> bookings) {
        Map<String, Long> slotCounts = new HashMap<>();
        for (Booking b : bookings) {
            if (b.getStartTime() != null) {
                ZonedDateTime zdt = b.getStartTime().atZone(PLATFORM_ZONE);
                String day = zdt.getDayOfWeek().name();
                int hour = zdt.getHour();
                String timeSlot = (hour < 12 ? "Morning (08:00 - 12:00)" : (hour < 16 ? "Afternoon (12:00 - 16:00)" : "Evening (16:00 - 20:00)"));
                String key = day + "|" + timeSlot;
                slotCounts.put(key, slotCounts.getOrDefault(key, 0L) + 1L);
            }
        }

        long maxCount = slotCounts.values().stream().max(Long::compareTo).orElse(1L);

        return slotCounts.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .limit(5)
                .map(e -> {
                    String[] parts = e.getKey().split("\\|");
                    double utilPct = Math.min(100.0, Math.round(((double) e.getValue() / maxCount) * 1000.0) / 10.0);
                    return DepartmentDashboardResponse.PeakDemandSlotDto.builder()
                            .dayOfWeek(parts[0])
                            .timeSlot(parts.length > 1 ? parts[1] : "Daytime")
                            .bookingCount(e.getValue())
                            .utilizationPercent(utilPct)
                            .build();
                })
                .collect(Collectors.toList());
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

    private void validateDepartmentAccess(User user) {
        if (user == null) {
            throw new ForbiddenException("Authentication required to access department dashboard");
        }
        User.Role r = user.getRole();
        if (r != User.Role.DEPARTMENT_HEAD && r != User.Role.LAB_MANAGER
                && r != User.Role.INSTITUTION_ADMINISTRATOR && r != User.Role.SYSTEM_ADMINISTRATOR) {
            throw new ForbiddenException("Access denied. Department operational dashboard is reserved for Lab Managers, Department Heads, and Administrators.");
        }
    }

    private Long resolveDepartmentId(User user, Long requestedDeptId) {
        if (user.getRole() == User.Role.INSTITUTION_ADMINISTRATOR || user.getRole() == User.Role.SYSTEM_ADMINISTRATOR) {
            if (requestedDeptId != null) {
                return requestedDeptId;
            }
        }
        if (user.getDepartmentId() != null) {
            return user.getDepartmentId();
        }
        if (requestedDeptId != null) {
            return requestedDeptId;
        }
        throw new ResourceNotFoundException("No department ID associated with the current user");
    }
}
