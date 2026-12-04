package com.campus.lab_resource_platform.dashboard.service;

import com.campus.lab_resource_platform.billing.entity.DepartmentBudget;
import com.campus.lab_resource_platform.billing.repository.DepartmentBudgetRepository;
import com.campus.lab_resource_platform.billing.repository.UsageChargeRepository;
import com.campus.lab_resource_platform.booking.entity.Booking;
import com.campus.lab_resource_platform.booking.entity.BookingStatus;
import com.campus.lab_resource_platform.booking.repository.BookingRepository;
import com.campus.lab_resource_platform.college.repository.CollegeRepository;
import com.campus.lab_resource_platform.common.exception.ForbiddenException;
import com.campus.lab_resource_platform.dashboard.dto.InstitutionAdminDashboardResponse;
import com.campus.lab_resource_platform.department.entity.Department;
import com.campus.lab_resource_platform.department.repository.DepartmentRepository;
import com.campus.lab_resource_platform.equipment.entity.Equipment;
import com.campus.lab_resource_platform.equipment.entity.EquipmentStatus;
import com.campus.lab_resource_platform.equipment.repository.EquipmentRepository;
import com.campus.lab_resource_platform.institution.service.InstitutionService;
import com.campus.lab_resource_platform.maintenance.entity.WorkOrder;
import com.campus.lab_resource_platform.maintenance.entity.WorkOrderStatus;
import com.campus.lab_resource_platform.maintenance.repository.WorkOrderRepository;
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
public class InstitutionAdminDashboardServiceTest {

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
    private DepartmentBudgetRepository budgetRepository;

    @Mock
    private UsageChargeRepository usageChargeRepository;

    @Mock
    private InstitutionService institutionService;

    @InjectMocks
    private InstitutionAdminDashboardService institutionAdminDashboardService;

    private User admin;
    private User student;
    private Department chemDept;
    private Equipment nmrSpectrometer;

    @BeforeEach
    void setUp() {
        admin = new User();
        admin.setId(1L);
        admin.setEmail("admin@campus.edu");
        admin.setFullName("Super Admin");
        admin.setRole(User.Role.INSTITUTION_ADMINISTRATOR);
        admin.setInstitutionId(1L);

        student = new User();
        student.setId(55L);
        student.setEmail("student@campus.edu");
        student.setRole(User.Role.RESEARCHER_STUDENT);

        chemDept = Department.builder().id(40L).name("Chemical Sciences").collegeId(1L).build();

        nmrSpectrometer = Equipment.builder()
                .id(301L)
                .name("600 MHz NMR Spectrometer")
                .assetTag("NMR-600")
                .status(EquipmentStatus.AVAILABLE)
                .departmentId(40L)
                .purchaseCost(BigDecimal.valueOf(1200000))
                .purchaseDate(LocalDate.now().minusYears(3))
                .build();
    }

    @Test
    void testAccessDenied_ForStudent() {
        assertThrows(ForbiddenException.class, () -> institutionAdminDashboardService.getInstitutionDashboard(student, 1L));
    }

    @Test
    void testGetInstitutionDashboard_Success() {
        when(institutionService.getInstitutionName(1L)).thenReturn("Central Science Campus");
        when(equipmentRepository.findByInstitutionIdOrCollegeId(1L, 1L)).thenReturn(List.of(nmrSpectrometer));
        when(departmentRepository.findByCollegeIdOrInstitutionId(1L, 1L)).thenReturn(List.of(chemDept));

        Instant now = Instant.now();
        Booking b = Booking.builder()
                .id(901L)
                .equipment(nmrSpectrometer)
                .status(BookingStatus.COMPLETED)
                .startTime(now.minus(12, ChronoUnit.HOURS))
                .endTime(now.minus(6, ChronoUnit.HOURS))
                .actualFee(BigDecimal.valueOf(3600))
                .build();

        when(bookingRepository.findBookingsInDateRangeForEquipments(any(), any(), any())).thenReturn(List.of(b));

        WorkOrder wo = WorkOrder.builder()
                .id(77L)
                .equipment(nmrSpectrometer)
                .status(WorkOrderStatus.COMPLETED)
                .actualStartDate(now.minus(48, ChronoUnit.HOURS))
                .actualEndDate(now.minus(44, ChronoUnit.HOURS))
                .cost(BigDecimal.valueOf(25000))
                .build();

        when(workOrderRepository.findByInstitutionWithFilters(eq(1L), eq(WorkOrderStatus.COMPLETED), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(wo)));

        when(budgetRepository.findByInstitutionWithFilters(eq(1L), any(), any())).thenReturn(Collections.emptyList());
        when(usageChargeRepository.findAllByInstitutionInPeriod(eq(1L), any(), any())).thenReturn(Collections.emptyList());

        InstitutionAdminDashboardResponse response = institutionAdminDashboardService.getInstitutionDashboard(admin, 1L);

        assertNotNull(response);
        assertEquals(1L, response.getTotalEquipment());
        assertEquals(1L, response.getTotalDepartments());
        assertEquals(new BigDecimal(1200000), response.getTotalAssetValue());
        assertEquals(new BigDecimal(25000), response.getTotalMaintenanceExpenditure());
        assertEquals(240L, response.getTotalMaintenanceDowntimeMinutes()); // 4 hours = 240 mins
        assertEquals(4.0, response.getTotalMaintenanceDowntimeHours());

        // Check ROI metrics
        assertFalse(response.getEquipmentLifecycleAndRoi().isEmpty());
        var roiItem = response.getEquipmentLifecycleAndRoi().get(0);
        assertEquals("600 MHz NMR Spectrometer", roiItem.getEquipmentName());
        assertEquals(6.0, roiItem.getTotalUtilizationHours());
        assertEquals(new BigDecimal(3600), roiItem.getRevenueGenerated());
    }
}
