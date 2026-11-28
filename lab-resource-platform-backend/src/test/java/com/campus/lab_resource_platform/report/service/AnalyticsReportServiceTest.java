package com.campus.lab_resource_platform.report.service;

import com.campus.lab_resource_platform.booking.entity.Booking;
import com.campus.lab_resource_platform.booking.entity.BookingStatus;
import com.campus.lab_resource_platform.booking.repository.BookingRepository;
import com.campus.lab_resource_platform.booking.repository.WaitlistRepository;
import com.campus.lab_resource_platform.college.repository.CollegeRepository;
import com.campus.lab_resource_platform.department.entity.Department;
import com.campus.lab_resource_platform.department.repository.DepartmentRepository;
import com.campus.lab_resource_platform.equipment.entity.Equipment;
import com.campus.lab_resource_platform.equipment.entity.EquipmentStatus;
import com.campus.lab_resource_platform.equipment.repository.EquipmentRepository;
import com.campus.lab_resource_platform.institution.service.InstitutionService;
import com.campus.lab_resource_platform.maintenance.repository.WorkOrderRepository;
import com.campus.lab_resource_platform.report.dto.ReportDataResponse;
import com.campus.lab_resource_platform.report.dto.ReportFilterRequest;
import com.campus.lab_resource_platform.report.dto.ReportType;
import com.campus.lab_resource_platform.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class AnalyticsReportServiceTest {

    @Mock
    private EquipmentRepository equipmentRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private CollegeRepository collegeRepository;

    @Mock
    private WorkOrderRepository workOrderRepository;

    @Mock
    private WaitlistRepository waitlistRepository;

    @Mock
    private InstitutionService institutionService;

    @InjectMocks
    private AnalyticsReportService reportService;

    private User admin;
    private Department physicsDept;
    private Equipment microscope;

    @BeforeEach
    void setUp() {
        admin = new User();
        admin.setId(1L);
        admin.setEmail("admin@campus.edu");
        admin.setFullName("System Admin");
        admin.setRole(User.Role.INSTITUTION_ADMINISTRATOR);
        admin.setInstitutionId(1L);

        physicsDept = Department.builder()
                .id(50L)
                .name("Applied Physics")
                .collegeId(1L)
                .build();

        microscope = Equipment.builder()
                .id(201L)
                .name("Electron Microscope")
                .assetTag("EM-201")
                .status(EquipmentStatus.AVAILABLE)
                .departmentId(50L)
                .purchaseCost(BigDecimal.valueOf(500000))
                .purchaseDate(LocalDate.now().minusYears(2))
                .build();
    }

    @Test
    void testEquipmentUtilizationReport() {
        when(institutionService.getInstitutionName(1L)).thenReturn("Test Campus");
        when(equipmentRepository.findByInstitutionIdOrCollegeId(1L, 1L)).thenReturn(List.of(microscope));
        when(departmentRepository.findAll()).thenReturn(List.of(physicsDept));

        Instant now = Instant.now();
        Booking b = Booking.builder()
                .id(88L)
                .equipment(microscope)
                .status(BookingStatus.COMPLETED)
                .startTime(now.minus(10, ChronoUnit.HOURS))
                .endTime(now.minus(6, ChronoUnit.HOURS))
                .build();

        when(bookingRepository.findBookingsInDateRangeForEquipments(any(), any(), any()))
                .thenReturn(List.of(b));

        ReportFilterRequest req = ReportFilterRequest.builder()
                .reportType(ReportType.EQUIPMENT_UTILIZATION)
                .startDate(now.minus(30, ChronoUnit.DAYS))
                .endDate(now)
                .build();

        ReportDataResponse resp = reportService.generateReport(req, admin);

        assertNotNull(resp);
        assertEquals(ReportType.EQUIPMENT_UTILIZATION, resp.getReportType());
        assertFalse(resp.getSummaryKpis().isEmpty());
        assertEquals(1, resp.getRows().size());
        assertEquals("Electron Microscope", resp.getRows().get(0).get("equipmentName"));
    }

    @Test
    void testDepartmentUsageReport() {
        when(institutionService.getInstitutionName(1L)).thenReturn("Test Campus");
        when(departmentRepository.findByCollegeIdOrInstitutionId(1L, 1L)).thenReturn(List.of(physicsDept));
        when(equipmentRepository.findByInstitutionIdOrCollegeId(1L, 1L)).thenReturn(List.of(microscope));
        when(bookingRepository.findBookingsInDateRangeForEquipments(any(), any(), any())).thenReturn(Collections.emptyList());

        ReportFilterRequest req = ReportFilterRequest.builder()
                .reportType(ReportType.DEPARTMENT_USAGE)
                .build();

        ReportDataResponse resp = reportService.generateReport(req, admin);

        assertNotNull(resp);
        assertEquals(ReportType.DEPARTMENT_USAGE, resp.getReportType());
        assertEquals(1, resp.getRows().size());
        assertEquals("Applied Physics", resp.getRows().get(0).get("departmentName"));
    }

    @Test
    void testProcurementCostReport() {
        when(institutionService.getInstitutionName(1L)).thenReturn("Test Campus");
        when(equipmentRepository.findByInstitutionIdOrCollegeId(1L, 1L)).thenReturn(List.of(microscope));
        when(departmentRepository.findAll()).thenReturn(List.of(physicsDept));
        when(bookingRepository.findBookingsInDateRangeForEquipments(any(), any(), any())).thenReturn(Collections.emptyList());
        when(workOrderRepository.findByInstitutionWithFilters(eq(1L), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));

        ReportFilterRequest req = ReportFilterRequest.builder()
                .reportType(ReportType.PROCUREMENT_COST_ANALYSIS)
                .build();

        ReportDataResponse resp = reportService.generateReport(req, admin);

        assertNotNull(resp);
        assertEquals(ReportType.PROCUREMENT_COST_ANALYSIS, resp.getReportType());
        assertEquals(1, resp.getRows().size());
        assertEquals(new BigDecimal(500000), resp.getRows().get(0).get("purchaseCost"));
    }
}
