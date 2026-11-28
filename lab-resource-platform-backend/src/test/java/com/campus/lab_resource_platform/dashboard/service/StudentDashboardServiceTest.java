package com.campus.lab_resource_platform.dashboard.service;

import com.campus.lab_resource_platform.booking.entity.Booking;
import com.campus.lab_resource_platform.booking.entity.BookingStatus;
import com.campus.lab_resource_platform.booking.repository.BookingRepository;
import com.campus.lab_resource_platform.dashboard.dto.EquipmentRecommendationDto;
import com.campus.lab_resource_platform.dashboard.dto.StudentDashboardResponse;
import com.campus.lab_resource_platform.department.entity.Department;
import com.campus.lab_resource_platform.department.repository.DepartmentRepository;
import com.campus.lab_resource_platform.equipment.entity.Equipment;
import com.campus.lab_resource_platform.equipment.entity.EquipmentStatus;
import com.campus.lab_resource_platform.equipment.repository.EquipmentRepository;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class StudentDashboardServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private EquipmentRepository equipmentRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private EquipmentRecommendationService recommendationService;

    @InjectMocks
    private StudentDashboardService studentDashboardService;

    private User student;
    private Department csDept;
    private Equipment gpuCluster;

    @BeforeEach
    void setUp() {
        csDept = Department.builder().id(20L).name("Computer Science").collegeId(1L).build();
        student = new User();
        student.setId(101L);
        student.setEmail("student2@campus.edu");
        student.setFullName("Bob Scholar");
        student.setRole(User.Role.RESEARCHER_STUDENT);
        student.setDepartmentId(20L);
        student.setCollegeId(1L);
        student.setInstitutionId(1L);

        gpuCluster = Equipment.builder()
                .id(10L)
                .name("NVIDIA H100 Cluster")
                .assetTag("GPU-001")
                .status(EquipmentStatus.AVAILABLE)
                .departmentId(20L)
                .hourlyCost(BigDecimal.valueOf(350))
                .build();
    }

    @Test
    void testGetStudentDashboard_AggregatesCorrectly() {
        Instant now = Instant.now();
        Booking bCompleted = Booking.builder()
                .id(1L)
                .equipment(gpuCluster)
                .user(student)
                .status(BookingStatus.COMPLETED)
                .startTime(now.minus(4, ChronoUnit.HOURS))
                .endTime(now.minus(2, ChronoUnit.HOURS))
                .actualFee(BigDecimal.valueOf(700))
                .build();

        Booking bUpcoming = Booking.builder()
                .id(2L)
                .equipment(gpuCluster)
                .user(student)
                .status(BookingStatus.CONFIRMED)
                .startTime(now.plus(1, ChronoUnit.DAYS))
                .endTime(now.plus(1, ChronoUnit.DAYS).plus(2, ChronoUnit.HOURS))
                .estimatedFee(BigDecimal.valueOf(700))
                .build();

        Booking bCancelled = Booking.builder()
                .id(3L)
                .equipment(gpuCluster)
                .user(student)
                .status(BookingStatus.CANCELLED)
                .startTime(now.minus(10, ChronoUnit.DAYS))
                .endTime(now.minus(10, ChronoUnit.DAYS).plus(1, ChronoUnit.HOURS))
                .build();

        when(bookingRepository.findByUserId(eq(101L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(bCompleted, bUpcoming, bCancelled)));
        when(departmentRepository.findAll()).thenReturn(List.of(csDept));
        when(equipmentRepository.findByInstitutionIdOrCollegeId(1L, 1L)).thenReturn(List.of(gpuCluster));
        when(equipmentRepository.findById(10L)).thenReturn(java.util.Optional.of(gpuCluster));
        when(recommendationService.getRecommendationsForUser(student, 5)).thenReturn(Collections.emptyList());

        StudentDashboardResponse response = studentDashboardService.getStudentDashboard(student);

        assertNotNull(response);
        assertEquals(3L, response.getTotalBookings());
        assertEquals(1L, response.getUpcomingBookings());
        assertEquals(1L, response.getCompletedBookings());
        assertEquals(1L, response.getCancelledBookings());
        assertEquals(2.0, response.getTotalHoursUsed()); // 2 hours from completed
        assertEquals(new BigDecimal(1400), response.getTotalExpenditure()); // 700 actual + 700 estimated
        assertEquals(1, response.getRecentlyUsedEquipment().size());
        assertEquals(1, response.getMostFrequentEquipment().size());
        assertEquals(6, response.getBookingActivityOverTime().size());
    }
}
