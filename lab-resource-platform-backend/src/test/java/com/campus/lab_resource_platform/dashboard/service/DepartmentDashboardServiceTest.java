package com.campus.lab_resource_platform.dashboard.service;

import com.campus.lab_resource_platform.booking.entity.Booking;
import com.campus.lab_resource_platform.booking.entity.BookingStatus;
import com.campus.lab_resource_platform.booking.repository.BookingRepository;
import com.campus.lab_resource_platform.booking.repository.WaitlistRepository;
import com.campus.lab_resource_platform.college.entity.College;
import com.campus.lab_resource_platform.college.repository.CollegeRepository;
import com.campus.lab_resource_platform.common.exception.ForbiddenException;
import com.campus.lab_resource_platform.dashboard.dto.DepartmentDashboardResponse;
import com.campus.lab_resource_platform.department.entity.Department;
import com.campus.lab_resource_platform.department.repository.DepartmentRepository;
import com.campus.lab_resource_platform.equipment.entity.Equipment;
import com.campus.lab_resource_platform.equipment.entity.EquipmentStatus;
import com.campus.lab_resource_platform.equipment.repository.EquipmentRepository;
import com.campus.lab_resource_platform.maintenance.entity.WorkOrder;
import com.campus.lab_resource_platform.maintenance.entity.WorkOrderStatus;
import com.campus.lab_resource_platform.maintenance.repository.MaintenanceRequestRepository;
import com.campus.lab_resource_platform.maintenance.repository.WorkOrderRepository;
import com.campus.lab_resource_platform.sharing.repository.SharingAgreementRepository;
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
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class DepartmentDashboardServiceTest {

    @Mock
    private EquipmentRepository equipmentRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private WaitlistRepository waitlistRepository;

    @Mock
    private MaintenanceRequestRepository maintenanceRequestRepository;

    @Mock
    private WorkOrderRepository workOrderRepository;

    @Mock
    private SharingAgreementRepository sharingAgreementRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private CollegeRepository collegeRepository;

    @InjectMocks
    private DepartmentDashboardService departmentDashboardService;

    private User deptHead;
    private User student;
    private Department mechDept;
    private Equipment cncMachine;
    private Equipment printer3D;

    @BeforeEach
    void setUp() {
        mechDept = Department.builder().id(30L).name("Mechanical Engineering").collegeId(1L).build();

        deptHead = new User();
        deptHead.setId(200L);
        deptHead.setEmail("head.mech@campus.edu");
        deptHead.setRole(User.Role.DEPARTMENT_HEAD);
        deptHead.setDepartmentId(30L);
        deptHead.setCollegeId(1L);

        student = new User();
        student.setId(105L);
        student.setEmail("student@campus.edu");
        student.setRole(User.Role.RESEARCHER_STUDENT);
        student.setDepartmentId(30L);

        cncMachine = Equipment.builder()
                .id(101L)
                .name("CNC Milling Center")
                .assetTag("CNC-01")
                .status(EquipmentStatus.AVAILABLE)
                .departmentId(30L)
                .build();

        printer3D = Equipment.builder()
                .id(102L)
                .name("Industrial 3D Printer")
                .assetTag("PRT-02")
                .status(EquipmentStatus.AVAILABLE)
                .departmentId(30L)
                .build();
    }

    @Test
    void testAccessDenied_ForStudent() {
        assertThrows(ForbiddenException.class, () -> departmentDashboardService.getDepartmentDashboard(student, 30L));
    }

    @Test
    void testGetDepartmentDashboard_Success() {
        when(departmentRepository.findById(30L)).thenReturn(Optional.of(mechDept));
        when(collegeRepository.findById(1L)).thenReturn(Optional.of(new College()));
        when(equipmentRepository.findByInstitutionIdOrCollegeId(1L, 1L)).thenReturn(List.of(cncMachine, printer3D));

        Instant now = Instant.now();
        // cncMachine has bookings totaling 200 hours out of 240 hours (> 80% utilization)
        Booking b1 = Booking.builder()
                .id(11L)
                .equipment(cncMachine)
                .status(BookingStatus.COMPLETED)
                .startTime(now.minus(200, ChronoUnit.HOURS))
                .endTime(now)
                .build();

        Booking bNoShow = Booking.builder()
                .id(12L)
                .equipment(cncMachine)
                .status(BookingStatus.NO_SHOW)
                .startTime(now.minus(205, ChronoUnit.HOURS))
                .endTime(now.minus(203, ChronoUnit.HOURS))
                .build();

        when(bookingRepository.findBookingsInDateRangeForEquipments(any(), any(), any()))
                .thenReturn(List.of(b1, bNoShow));

        // Waitlist for cncMachine = 3
        Object[] waitlistRow = new Object[]{101L, 3L};
        when(waitlistRepository.countActiveGroupedByEquipment()).thenReturn(List.<Object[]>of(waitlistRow));

        when(maintenanceRequestRepository.findByInstitutionWithFilters(eq(1L), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(workOrderRepository.findByInstitutionWithFilters(eq(1L), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));

        DepartmentDashboardResponse response = departmentDashboardService.getDepartmentDashboard(deptHead, 30L);

        assertNotNull(response);
        assertEquals(2L, response.getTotalEquipment());
        assertEquals(2L, response.getTotalBookings());
        assertEquals(1L, response.getCompletedBookings());
        assertEquals(1L, response.getNoShowCount());
        // No-show rate = 1 / (1 + 1) * 100 = 50%
        assertEquals(50.0, response.getNoShowRate());

        // Procurement recommendations should flag cncMachine (>80% utilization with 3 on waitlist) as PROCURE_NEW / EXPAND_CAPACITY
        assertFalse(response.getProcurementRecommendations().isEmpty());
        assertTrue(response.getProcurementRecommendations().stream()
                .anyMatch(r -> r.getEquipmentId().equals(101L) && "HIGH".equals(r.getPriority())));

        // 3D printer has 0% utilization -> recommended for SHARE_EXTERNALLY
        assertTrue(response.getProcurementRecommendations().stream()
                .anyMatch(r -> r.getEquipmentId().equals(102L) && "SHARE_EXTERNALLY".equals(r.getAction())));
    }
}
