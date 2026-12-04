package com.campus.lab_resource_platform.report.service;

import com.campus.lab_resource_platform.billing.repository.DepartmentBudgetRepository;
import com.campus.lab_resource_platform.booking.entity.Booking;
import com.campus.lab_resource_platform.booking.entity.BookingStatus;
import com.campus.lab_resource_platform.booking.repository.BookingRepository;
import com.campus.lab_resource_platform.booking.repository.WaitlistRepository;
import com.campus.lab_resource_platform.college.entity.College;
import com.campus.lab_resource_platform.college.repository.CollegeRepository;
import com.campus.lab_resource_platform.common.exception.ResourceNotFoundException;
import com.campus.lab_resource_platform.department.entity.Department;
import com.campus.lab_resource_platform.department.repository.DepartmentRepository;
import com.campus.lab_resource_platform.equipment.entity.Equipment;
import com.campus.lab_resource_platform.equipment.entity.EquipmentStatus;
import com.campus.lab_resource_platform.equipment.repository.EquipmentRepository;
import com.campus.lab_resource_platform.institution.service.InstitutionService;
import com.campus.lab_resource_platform.maintenance.entity.WorkOrder;
import com.campus.lab_resource_platform.maintenance.entity.WorkOrderStatus;
import com.campus.lab_resource_platform.maintenance.repository.WorkOrderRepository;
import com.campus.lab_resource_platform.report.dto.ReportDataResponse;
import com.campus.lab_resource_platform.report.dto.ReportFilterRequest;
import com.campus.lab_resource_platform.report.dto.ReportType;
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
public class AnalyticsReportService {

    private static final ZoneId PLATFORM_ZONE = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy");

    private final EquipmentRepository equipmentRepository;
    private final BookingRepository bookingRepository;
    private final DepartmentRepository departmentRepository;
    private final CollegeRepository collegeRepository;
    private final WorkOrderRepository workOrderRepository;
    private final WaitlistRepository waitlistRepository;
    private final InstitutionService institutionService;

    public AnalyticsReportService(
            EquipmentRepository equipmentRepository,
            BookingRepository bookingRepository,
            DepartmentRepository departmentRepository,
            CollegeRepository collegeRepository,
            WorkOrderRepository workOrderRepository,
            WaitlistRepository waitlistRepository,
            InstitutionService institutionService) {
        this.equipmentRepository = equipmentRepository;
        this.bookingRepository = bookingRepository;
        this.departmentRepository = departmentRepository;
        this.collegeRepository = collegeRepository;
        this.workOrderRepository = workOrderRepository;
        this.waitlistRepository = waitlistRepository;
        this.institutionService = institutionService;
    }

    @Transactional(readOnly = true)
    public ReportDataResponse generateReport(ReportFilterRequest request, User currentUser) {
        Long instId = resolveInstitutionId(currentUser, request.getCollegeId());
        String instName = institutionService.getInstitutionName(instId);

        Instant now = Instant.now();
        Instant startDate = request.getStartDate() != null ? request.getStartDate() : now.minus(Duration.ofDays(30));
        Instant endDate = request.getEndDate() != null ? request.getEndDate() : now;

        ReportType type = request.getReportType() != null ? request.getReportType() : ReportType.EQUIPMENT_UTILIZATION;

        Map<String, Object> filtersApplied = new LinkedHashMap<>();
        filtersApplied.put("reportType", type.name());
        filtersApplied.put("startDate", startDate.toString());
        filtersApplied.put("endDate", endDate.toString());
        if (request.getDepartmentId() != null) filtersApplied.put("departmentId", request.getDepartmentId());
        if (request.getEquipmentId() != null) filtersApplied.put("equipmentId", request.getEquipmentId());
        if (request.getCategoryId() != null) filtersApplied.put("categoryId", request.getCategoryId());

        String periodSummary = DATE_FORMATTER.format(startDate.atZone(PLATFORM_ZONE)) + " to " + DATE_FORMATTER.format(endDate.atZone(PLATFORM_ZONE));

        switch (type) {
            case EQUIPMENT_UTILIZATION:
                return generateEquipmentUtilizationReport(request, instId, instName, startDate, endDate, periodSummary, filtersApplied, currentUser);
            case DEPARTMENT_USAGE:
                return generateDepartmentUsageReport(request, instId, instName, startDate, endDate, periodSummary, filtersApplied, currentUser);
            case MAINTENANCE_DOWNTIME:
                return generateMaintenanceDowntimeReport(request, instId, instName, startDate, endDate, periodSummary, filtersApplied, currentUser);
            case EQUIPMENT_SHARING:
                return generateEquipmentSharingReport(request, instId, instName, startDate, endDate, periodSummary, filtersApplied, currentUser);
            case PROCUREMENT_COST_ANALYSIS:
                return generateProcurementCostReport(request, instId, instName, startDate, endDate, periodSummary, filtersApplied, currentUser);
            default:
                throw new IllegalArgumentException("Unsupported report type: " + type);
        }
    }

    // =========================================================================
    // 1. EQUIPMENT UTILIZATION REPORT
    // =========================================================================
    private ReportDataResponse generateEquipmentUtilizationReport(
            ReportFilterRequest request, Long instId, String instName, Instant start, Instant end,
            String periodSummary, Map<String, Object> filters, User currentUser) {

        List<Equipment> equipmentList = getFilteredEquipment(instId, request);
        Set<Long> eqIds = equipmentList.stream().map(Equipment::getId).collect(Collectors.toSet());
        List<Booking> bookings = bookingRepository.findBookingsInDateRangeForEquipments(eqIds, start, end);

        Map<Long, List<Booking>> bookingsByEq = bookings.stream()
                .filter(b -> b.getEquipment() != null)
                .collect(Collectors.groupingBy(b -> b.getEquipment().getId()));

        Map<Long, String> deptMap = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Department::getName, (a, b) -> a));

        long daysInRange = Math.max(1, Duration.between(start, end).toDays());
        double opHoursPerEquipment = daysInRange * 8.0;

        double totalBookedHours = 0.0;
        double totalAvailableHours = equipmentList.size() * opHoursPerEquipment;
        long totalBookingsCount = 0;

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Equipment eq : equipmentList) {
            List<Booking> eqBookings = bookingsByEq.getOrDefault(eq.getId(), Collections.emptyList());
            double bookedHours = 0.0;
            for (Booking b : eqBookings) {
                if (b.getStatus() == BookingStatus.COMPLETED || b.getStatus() == BookingStatus.IN_USE || b.getStatus() == BookingStatus.CONFIRMED) {
                    if (b.getStartTime() != null && b.getEndTime() != null) {
                        bookedHours += Math.max(0, Duration.between(b.getStartTime(), b.getEndTime()).toMinutes()) / 60.0;
                    }
                }
            }

            double utilPct = opHoursPerEquipment > 0 ? (bookedHours / opHoursPerEquipment) * 100.0 : 0.0;
            utilPct = Math.min(100.0, Math.round(utilPct * 10.0) / 10.0);

            totalBookedHours += bookedHours;
            totalBookingsCount += eqBookings.size();

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("equipmentId", eq.getId());
            row.put("assetTag", eq.getAssetTag() != null ? eq.getAssetTag() : "-");
            row.put("equipmentName", eq.getName());
            row.put("category", resolveCategory(eq));
            row.put("department", deptMap.getOrDefault(eq.getDepartmentId(), "Campus Lab"));
            row.put("status", eq.getStatus() != null ? eq.getStatus().name() : "AVAILABLE");
            row.put("availableHours", Math.round(opHoursPerEquipment * 10.0) / 10.0);
            row.put("bookedHours", Math.round(bookedHours * 10.0) / 10.0);
            row.put("utilizationPercent", utilPct);
            row.put("totalBookings", eqBookings.size());
            rows.add(row);
        }

        double overallUtil = totalAvailableHours > 0 ? (totalBookedHours / totalAvailableHours) * 100.0 : 0.0;
        overallUtil = Math.min(100.0, Math.round(overallUtil * 10.0) / 10.0);

        List<ReportDataResponse.KpiSummaryCardDto> kpis = List.of(
                ReportDataResponse.KpiSummaryCardDto.builder().label("Total Equipment").value(String.valueOf(equipmentList.size())).subtitle("Filtered assets").status("NEUTRAL").build(),
                ReportDataResponse.KpiSummaryCardDto.builder().label("Overall Utilization").value(overallUtil + "%").subtitle("Across selected date range").status(overallUtil >= 60 ? "POSITIVE" : "WARNING").build(),
                ReportDataResponse.KpiSummaryCardDto.builder().label("Total Utilized Hours").value(String.format("%.1f hrs", totalBookedHours)).subtitle("Delivered run-time").status("POSITIVE").build(),
                ReportDataResponse.KpiSummaryCardDto.builder().label("Total Bookings").value(String.valueOf(totalBookingsCount)).subtitle("Confirmed/completed sessions").status("NEUTRAL").build()
        );

        List<String> headers = List.of("Equipment ID", "Asset Tag", "Equipment Name", "Category", "Department", "Status", "Available Hours", "Booked Hours", "Utilization %", "Total Bookings");

        return ReportDataResponse.builder()
                .reportTitle("Equipment Utilization Analytics Report")
                .reportType(ReportType.EQUIPMENT_UTILIZATION)
                .generatedAt(Instant.now())
                .generatedBy(currentUser != null ? currentUser.getFullName() : "System")
                .institutionName(instName)
                .filterPeriodSummary(periodSummary)
                .filtersApplied(filters)
                .summaryKpis(kpis)
                .tableHeaders(headers)
                .rows(rows)
                .build();
    }

    // =========================================================================
    // 2. DEPARTMENT USAGE REPORT
    // =========================================================================
    private ReportDataResponse generateDepartmentUsageReport(
            ReportFilterRequest request, Long instId, String instName, Instant start, Instant end,
            String periodSummary, Map<String, Object> filters, User currentUser) {

        List<Department> departments = departmentRepository.findByCollegeIdOrInstitutionId(instId, instId);
        if (departments.isEmpty()) departments = departmentRepository.findAll();
        if (request.getDepartmentId() != null) {
            departments = departments.stream().filter(d -> d.getId().equals(request.getDepartmentId())).collect(Collectors.toList());
        }

        List<Equipment> allEquipment = equipmentRepository.findByInstitutionIdOrCollegeId(instId, instId);
        Map<Long, List<Equipment>> eqByDept = allEquipment.stream()
                .filter(e -> e.getDepartmentId() != null)
                .collect(Collectors.groupingBy(Equipment::getDepartmentId));

        Set<Long> allEqIds = allEquipment.stream().map(Equipment::getId).collect(Collectors.toSet());
        List<Booking> allBookings = bookingRepository.findBookingsInDateRangeForEquipments(allEqIds, start, end);
        Map<Long, List<Booking>> bookingsByDept = allBookings.stream()
                .filter(b -> b.getEquipment() != null && b.getEquipment().getDepartmentId() != null)
                .collect(Collectors.groupingBy(b -> b.getEquipment().getDepartmentId()));

        long daysInRange = Math.max(1, Duration.between(start, end).toDays());

        long grandTotalBookings = 0;
        double grandTotalHours = 0.0;
        long grandNoShow = 0;
        long grandCompleted = 0;

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Department d : departments) {
            List<Equipment> dEqList = eqByDept.getOrDefault(d.getId(), Collections.emptyList());
            List<Booking> dBookings = bookingsByDept.getOrDefault(d.getId(), Collections.emptyList());

            long completed = 0;
            long noShow = 0;
            double usedHours = 0.0;

            for (Booking b : dBookings) {
                if (b.getStatus() == BookingStatus.COMPLETED) completed++;
                else if (b.getStatus() == BookingStatus.NO_SHOW) noShow++;

                if (b.getStatus() == BookingStatus.COMPLETED || b.getStatus() == BookingStatus.IN_USE || b.getStatus() == BookingStatus.CONFIRMED) {
                    if (b.getStartTime() != null && b.getEndTime() != null) {
                        usedHours += Math.max(0, Duration.between(b.getStartTime(), b.getEndTime()).toMinutes()) / 60.0;
                    }
                }
            }

            grandTotalBookings += dBookings.size();
            grandTotalHours += usedHours;
            grandCompleted += completed;
            grandNoShow += noShow;

            long noShowDenom = completed + noShow;
            double noShowPct = noShowDenom > 0 ? ((double) noShow / noShowDenom) * 100.0 : 0.0;
            double opAvail = dEqList.size() * daysInRange * 8.0;
            double utilPct = opAvail > 0 ? (usedHours / opAvail) * 100.0 : 0.0;

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("departmentId", d.getId());
            row.put("departmentName", d.getName());
            row.put("equipmentCount", dEqList.size());
            row.put("totalBookings", dBookings.size());
            row.put("completedBookings", completed);
            row.put("noShowCount", noShow);
            row.put("noShowPercent", Math.round(noShowPct * 10.0) / 10.0);
            row.put("totalHours", Math.round(usedHours * 10.0) / 10.0);
            row.put("utilizationPercent", Math.min(100.0, Math.round(utilPct * 10.0) / 10.0));
            rows.add(row);
        }

        long grandDenom = grandCompleted + grandNoShow;
        double overallNoShowRate = grandDenom > 0 ? ((double) grandNoShow / grandDenom) * 100.0 : 0.0;

        List<ReportDataResponse.KpiSummaryCardDto> kpis = List.of(
                ReportDataResponse.KpiSummaryCardDto.builder().label("Active Departments").value(String.valueOf(departments.size())).subtitle("Departments reporting").status("NEUTRAL").build(),
                ReportDataResponse.KpiSummaryCardDto.builder().label("Total Bookings").value(String.valueOf(grandTotalBookings)).subtitle("Sessions recorded").status("POSITIVE").build(),
                ReportDataResponse.KpiSummaryCardDto.builder().label("Delivered Hours").value(String.format("%.1f hrs", grandTotalHours)).subtitle("Total equipment time").status("POSITIVE").build(),
                ReportDataResponse.KpiSummaryCardDto.builder().label("Institution No-Show %").value(String.format("%.1f%%", overallNoShowRate)).subtitle("Unattended slots").status(overallNoShowRate > 10 ? "WARNING" : "POSITIVE").build()
        );

        List<String> headers = List.of("Department ID", "Department Name", "Equipment Count", "Total Bookings", "Completed Bookings", "No-Show Count", "No-Show %", "Total Hours", "Utilization %");

        return ReportDataResponse.builder()
                .reportTitle("Department Resource Usage & Activity Report")
                .reportType(ReportType.DEPARTMENT_USAGE)
                .generatedAt(Instant.now())
                .generatedBy(currentUser != null ? currentUser.getFullName() : "System")
                .institutionName(instName)
                .filterPeriodSummary(periodSummary)
                .filtersApplied(filters)
                .summaryKpis(kpis)
                .tableHeaders(headers)
                .rows(rows)
                .build();
    }

    // =========================================================================
    // 3. MAINTENANCE AND DOWNTIME REPORT
    // =========================================================================
    private ReportDataResponse generateMaintenanceDowntimeReport(
            ReportFilterRequest request, Long instId, String instName, Instant start, Instant end,
            String periodSummary, Map<String, Object> filters, User currentUser) {

        List<WorkOrder> orders = workOrderRepository.findByInstitutionWithFilters(instId, null, null, request.getEquipmentId(), null, Pageable.unpaged()).getContent();

        // Filter by date range and department
        List<WorkOrder> filteredOrders = orders.stream()
                .filter(w -> {
                    Instant dt = w.getCreatedAt() != null ? w.getCreatedAt() : w.getActualStartDate();
                    return dt != null && !dt.isBefore(start) && !dt.isAfter(end);
                })
                .filter(w -> {
                    if (request.getDepartmentId() == null) return true;
                    return w.getEquipment() != null && request.getDepartmentId().equals(w.getEquipment().getDepartmentId());
                })
                .collect(Collectors.toList());

        Map<Long, String> deptMap = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Department::getName, (a, b) -> a));

        long totalDowntimeMins = 0;
        BigDecimal totalCost = BigDecimal.ZERO;

        List<Map<String, Object>> rows = new ArrayList<>();
        for (WorkOrder w : filteredOrders) {
            long mins = 0;
            if (w.getActualStartDate() != null && w.getActualEndDate() != null) {
                mins = Math.max(0, Duration.between(w.getActualStartDate(), w.getActualEndDate()).toMinutes());
            }
            totalDowntimeMins += mins;

            BigDecimal c = w.getCost() != null ? w.getCost() : BigDecimal.ZERO;
            totalCost = totalCost.add(c);

            Equipment eq = w.getEquipment();

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("workOrderNumber", w.getWorkOrderNumber() != null ? w.getWorkOrderNumber() : "WO-" + w.getId());
            row.put("equipmentName", eq != null ? eq.getName() : "Unknown");
            row.put("assetTag", eq != null && eq.getAssetTag() != null ? eq.getAssetTag() : "-");
            row.put("department", eq != null ? deptMap.getOrDefault(eq.getDepartmentId(), "Lab") : "Lab");
            row.put("type", w.getType() != null ? w.getType().name() : "CORRECTIVE");
            row.put("priority", w.getPriority() != null ? w.getPriority().name() : "MEDIUM");
            row.put("status", w.getStatus() != null ? w.getStatus().name() : "PENDING");
            row.put("technician", w.getAssignedTechnician() != null ? w.getAssignedTechnician().getFullName() : "Unassigned");
            row.put("startDate", w.getActualStartDate() != null ? DATE_TIME_FORMATTER.format(w.getActualStartDate().atZone(PLATFORM_ZONE)) : "-");
            row.put("endDate", w.getActualEndDate() != null ? DATE_TIME_FORMATTER.format(w.getActualEndDate().atZone(PLATFORM_ZONE)) : "-");
            row.put("downtimeHours", Math.round((mins / 60.0) * 10.0) / 10.0);
            row.put("cost", c);
            rows.add(row);
        }

        double totalDowntimeHours = totalDowntimeMins / 60.0;
        double avgDowntime = filteredOrders.size() > 0 ? totalDowntimeHours / filteredOrders.size() : 0.0;

        List<ReportDataResponse.KpiSummaryCardDto> kpis = List.of(
                ReportDataResponse.KpiSummaryCardDto.builder().label("Total Work Orders").value(String.valueOf(filteredOrders.size())).subtitle("Maintenance events").status("NEUTRAL").build(),
                ReportDataResponse.KpiSummaryCardDto.builder().label("Total Downtime").value(String.format("%.1f hrs", totalDowntimeHours)).subtitle("Out-of-service duration").status(totalDowntimeHours > 100 ? "WARNING" : "POSITIVE").build(),
                ReportDataResponse.KpiSummaryCardDto.builder().label("Total Maintenance Cost").value("₹" + totalCost.setScale(2, RoundingMode.HALF_UP)).subtitle("Direct repair expenditure").status("NEUTRAL").build(),
                ReportDataResponse.KpiSummaryCardDto.builder().label("Avg Downtime / WO").value(String.format("%.1f hrs", avgDowntime)).subtitle("Mean resolution time").status("NEUTRAL").build()
        );

        List<String> headers = List.of("Work Order #", "Equipment Name", "Asset Tag", "Department", "Type", "Priority", "Status", "Technician", "Start Date", "End Date", "Downtime (Hours)", "Cost (₹)");

        return ReportDataResponse.builder()
                .reportTitle("Equipment Maintenance, Downtime & Reliability Report")
                .reportType(ReportType.MAINTENANCE_DOWNTIME)
                .generatedAt(Instant.now())
                .generatedBy(currentUser != null ? currentUser.getFullName() : "System")
                .institutionName(instName)
                .filterPeriodSummary(periodSummary)
                .filtersApplied(filters)
                .summaryKpis(kpis)
                .tableHeaders(headers)
                .rows(rows)
                .build();
    }

    // =========================================================================
    // 4. EQUIPMENT SHARING REPORT
    // =========================================================================
    private ReportDataResponse generateEquipmentSharingReport(
            ReportFilterRequest request, Long instId, String instName, Instant start, Instant end,
            String periodSummary, Map<String, Object> filters, User currentUser) {

        List<Booking> sharingBookings = bookingRepository.findAllSharingBookingsForInstitution(instId);

        // Filter by date range and equipment
        List<Booking> filtered = sharingBookings.stream()
                .filter(b -> b.getStartTime() != null && !b.getStartTime().isBefore(start) && !b.getStartTime().isAfter(end))
                .filter(b -> request.getEquipmentId() == null || (b.getEquipment() != null && b.getEquipment().getId().equals(request.getEquipmentId())))
                .filter(b -> request.getDepartmentId() == null || (b.getEquipment() != null && request.getDepartmentId().equals(b.getEquipment().getDepartmentId())))
                .collect(Collectors.toList());

        Map<Long, String> deptMap = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Department::getName, (a, b) -> a));

        double totalSharedHours = 0.0;
        BigDecimal totalFees = BigDecimal.ZERO;
        long completedSessions = 0;

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Booking b : filtered) {
            double hrs = 0.0;
            if (b.getStartTime() != null && b.getEndTime() != null) {
                hrs = Math.max(0, Duration.between(b.getStartTime(), b.getEndTime()).toMinutes()) / 60.0;
            }
            totalSharedHours += hrs;

            BigDecimal fee = b.getActualFee() != null ? b.getActualFee() : (b.getEstimatedFee() != null ? b.getEstimatedFee() : BigDecimal.ZERO);
            totalFees = totalFees.add(fee);

            if (b.getStatus() == BookingStatus.COMPLETED) {
                completedSessions++;
            }

            Equipment eq = b.getEquipment();
            User user = b.getUser();

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("bookingId", b.getId());
            row.put("equipmentName", eq != null ? eq.getName() : "Unknown");
            row.put("assetTag", eq != null && eq.getAssetTag() != null ? eq.getAssetTag() : "-");
            row.put("ownerDepartment", eq != null ? deptMap.getOrDefault(eq.getDepartmentId(), "Campus Lab") : "Lab");
            row.put("borrower", user != null ? user.getFullName() + " (" + user.getEmail() + ")" : "External Lab");
            row.put("date", b.getStartTime() != null ? DATE_FORMATTER.format(b.getStartTime().atZone(PLATFORM_ZONE)) : "-");
            row.put("durationHours", Math.round(hrs * 10.0) / 10.0);
            row.put("status", b.getStatus() != null ? b.getStatus().name() : "CONFIRMED");
            row.put("feePerHour", b.getFeePerHour() != null ? b.getFeePerHour() : BigDecimal.ZERO);
            row.put("totalFee", fee);
            rows.add(row);
        }

        List<ReportDataResponse.KpiSummaryCardDto> kpis = List.of(
                ReportDataResponse.KpiSummaryCardDto.builder().label("Total Sharing Bookings").value(String.valueOf(filtered.size())).subtitle("Cross-lab sessions").status("NEUTRAL").build(),
                ReportDataResponse.KpiSummaryCardDto.builder().label("Shared Equipment Hours").value(String.format("%.1f hrs", totalSharedHours)).subtitle("Inter-lab collaboration").status("POSITIVE").build(),
                ReportDataResponse.KpiSummaryCardDto.builder().label("Completed Sessions").value(String.valueOf(completedSessions)).subtitle("Fully utilized slots").status("POSITIVE").build(),
                ReportDataResponse.KpiSummaryCardDto.builder().label("Sharing Revenue / Fees").value("₹" + totalFees.setScale(2, RoundingMode.HALF_UP)).subtitle("Total usage charges").status("POSITIVE").build()
        );

        List<String> headers = List.of("Booking ID", "Equipment Name", "Asset Tag", "Owner Department", "Borrower / External Lab", "Date", "Duration (Hours)", "Status", "Fee / Hour (₹)", "Total Fee (₹)");

        return ReportDataResponse.builder()
                .reportTitle("Inter-Department & Inter-Institutional Equipment Sharing Report")
                .reportType(ReportType.EQUIPMENT_SHARING)
                .generatedAt(Instant.now())
                .generatedBy(currentUser != null ? currentUser.getFullName() : "System")
                .institutionName(instName)
                .filterPeriodSummary(periodSummary)
                .filtersApplied(filters)
                .summaryKpis(kpis)
                .tableHeaders(headers)
                .rows(rows)
                .build();
    }

    // =========================================================================
    // 5. PROCUREMENT AND COST ANALYSIS REPORT
    // =========================================================================
    private ReportDataResponse generateProcurementCostReport(
            ReportFilterRequest request, Long instId, String instName, Instant start, Instant end,
            String periodSummary, Map<String, Object> filters, User currentUser) {

        List<Equipment> equipmentList = getFilteredEquipment(instId, request);
        Set<Long> eqIds = equipmentList.stream().map(Equipment::getId).collect(Collectors.toSet());
        List<Booking> bookings = bookingRepository.findBookingsInDateRangeForEquipments(eqIds, start, end);
        Map<Long, List<Booking>> bookingsByEq = bookings.stream()
                .filter(b -> b.getEquipment() != null)
                .collect(Collectors.groupingBy(b -> b.getEquipment().getId()));

        List<WorkOrder> completedWO = workOrderRepository.findByInstitutionWithFilters(instId, WorkOrderStatus.COMPLETED, null, null, null, Pageable.unpaged()).getContent();
        Map<Long, BigDecimal> maintenanceCostByEq = new HashMap<>();
        for (WorkOrder wo : completedWO) {
            if (wo.getEquipment() != null && wo.getCost() != null) {
                Long eqId = wo.getEquipment().getId();
                maintenanceCostByEq.put(eqId, maintenanceCostByEq.getOrDefault(eqId, BigDecimal.ZERO).add(wo.getCost()));
            }
        }

        Map<Long, String> deptMap = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Department::getName, (a, b) -> a));

        LocalDate today = LocalDate.now(PLATFORM_ZONE);

        BigDecimal totalAssetValue = BigDecimal.ZERO;
        BigDecimal totalMaintenanceExp = BigDecimal.ZERO;
        double grandTotalHours = 0.0;
        double totalAgeSum = 0.0;

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Equipment eq : equipmentList) {
            BigDecimal pCost = eq.getPurchaseCost() != null ? eq.getPurchaseCost() : BigDecimal.ZERO;
            BigDecimal mCost = maintenanceCostByEq.getOrDefault(eq.getId(), BigDecimal.ZERO);

            totalAssetValue = totalAssetValue.add(pCost);
            totalMaintenanceExp = totalMaintenanceExp.add(mCost);

            double ageYears = 1.0;
            if (eq.getPurchaseDate() != null) {
                long days = Period.between(eq.getPurchaseDate(), today).getDays()
                        + (long) Period.between(eq.getPurchaseDate(), today).getMonths() * 30
                        + (long) Period.between(eq.getPurchaseDate(), today).getYears() * 365;
                ageYears = Math.max(0.1, days / 365.25);
            }
            totalAgeSum += ageYears;

            List<Booking> eqBookings = bookingsByEq.getOrDefault(eq.getId(), Collections.emptyList());
            double totalHours = eqBookings.stream()
                    .filter(b -> b.getStatus() == BookingStatus.COMPLETED || b.getStatus() == BookingStatus.IN_USE || b.getStatus() == BookingStatus.CONFIRMED)
                    .mapToDouble(b -> Duration.between(b.getStartTime(), b.getEndTime()).toMinutes() / 60.0)
                    .sum();
            grandTotalHours += totalHours;

            BigDecimal costPerHour = BigDecimal.ZERO;
            if (totalHours > 0) {
                costPerHour = pCost.add(mCost).divide(BigDecimal.valueOf(totalHours), 2, RoundingMode.HALF_UP);
            }

            double maintRatio = pCost.compareTo(BigDecimal.ZERO) > 0
                    ? mCost.divide(pCost, 4, RoundingMode.HALF_UP).doubleValue() * 100.0 : 0.0;

            String statusOrRecommendation;
            if (maintRatio > 50.0) {
                statusOrRecommendation = "High Maintenance: Consider Replacement";
            } else if (ageYears >= 7.0) {
                statusOrRecommendation = "End of Life: Budget Refurbishment";
            } else if (totalHours == 0.0) {
                statusOrRecommendation = "Underutilized: Enable Sharing";
            } else {
                statusOrRecommendation = "Optimal ROI";
            }

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("equipmentId", eq.getId());
            row.put("assetTag", eq.getAssetTag() != null ? eq.getAssetTag() : "-");
            row.put("equipmentName", eq.getName());
            row.put("category", resolveCategory(eq));
            row.put("department", deptMap.getOrDefault(eq.getDepartmentId(), "Campus Lab"));
            row.put("purchaseDate", eq.getPurchaseDate() != null ? eq.getPurchaseDate().toString() : "-");
            row.put("ageYears", Math.round(ageYears * 10.0) / 10.0);
            row.put("purchaseCost", pCost);
            row.put("maintenanceCost", mCost);
            row.put("totalHours", Math.round(totalHours * 10.0) / 10.0);
            row.put("costPerHour", costPerHour);
            row.put("recommendation", statusOrRecommendation);
            rows.add(row);
        }

        double avgAge = equipmentList.size() > 0 ? totalAgeSum / equipmentList.size() : 0.0;
        BigDecimal avgCostPerHour = grandTotalHours > 0
                ? totalMaintenanceExp.divide(BigDecimal.valueOf(grandTotalHours), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<ReportDataResponse.KpiSummaryCardDto> kpis = List.of(
                ReportDataResponse.KpiSummaryCardDto.builder().label("Total Asset Value").value("₹" + totalAssetValue.setScale(2, RoundingMode.HALF_UP)).subtitle("Capital investment").status("NEUTRAL").build(),
                ReportDataResponse.KpiSummaryCardDto.builder().label("Total Maintenance Exp.").value("₹" + totalMaintenanceExp.setScale(2, RoundingMode.HALF_UP)).subtitle("Direct lifecycle upkeep").status(totalMaintenanceExp.compareTo(totalAssetValue.multiply(BigDecimal.valueOf(0.3))) > 0 ? "WARNING" : "POSITIVE").build(),
                ReportDataResponse.KpiSummaryCardDto.builder().label("Average Asset Age").value(String.format("%.1f yrs", avgAge)).subtitle("Fleet age profile").status("NEUTRAL").build(),
                ReportDataResponse.KpiSummaryCardDto.builder().label("Avg Maint Cost / Hr").value("₹" + avgCostPerHour).subtitle("Cost per active hour").status("NEUTRAL").build()
        );

        List<String> headers = List.of("Equipment ID", "Asset Tag", "Equipment Name", "Category", "Department", "Purchase Date", "Age (Years)", "Purchase Cost (₹)", "Maintenance Cost (₹)", "Total Hours", "Cost / Hour (₹)", "Recommendation / Status");

        return ReportDataResponse.builder()
                .reportTitle("Procurement, Asset Lifecycle & Cost Analysis Report")
                .reportType(ReportType.PROCUREMENT_COST_ANALYSIS)
                .generatedAt(Instant.now())
                .generatedBy(currentUser != null ? currentUser.getFullName() : "System")
                .institutionName(instName)
                .filterPeriodSummary(periodSummary)
                .filtersApplied(filters)
                .summaryKpis(kpis)
                .tableHeaders(headers)
                .rows(rows)
                .build();
    }

    private List<Equipment> getFilteredEquipment(Long instId, ReportFilterRequest request) {
        List<Equipment> all = equipmentRepository.findByInstitutionIdOrCollegeId(instId, instId);
        return all.stream()
                .filter(e -> request.getDepartmentId() == null || (e.getDepartmentId() != null && e.getDepartmentId().equals(request.getDepartmentId())))
                .filter(e -> request.getEquipmentId() == null || e.getId().equals(request.getEquipmentId()))
                .filter(e -> request.getCategoryId() == null || (e.getCategory() != null && e.getCategory().getId().equals(request.getCategoryId())))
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

    private Long resolveInstitutionId(User currentUser, Long requestedCollegeId) {
        if (requestedCollegeId != null) return requestedCollegeId;
        if (currentUser != null) {
            if (currentUser.getInstitutionId() != null) return currentUser.getInstitutionId();
            if (currentUser.getCollegeId() != null) return currentUser.getCollegeId();
        }
        return 1L;
    }
}
