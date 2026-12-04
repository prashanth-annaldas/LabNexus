package com.campus.lab_resource_platform.dashboard.service;

import com.campus.lab_resource_platform.booking.entity.Booking;
import com.campus.lab_resource_platform.booking.entity.BookingStatus;
import com.campus.lab_resource_platform.booking.repository.BookingRepository;
import com.campus.lab_resource_platform.dashboard.dto.EquipmentRecommendationDto;
import com.campus.lab_resource_platform.department.entity.Department;
import com.campus.lab_resource_platform.department.repository.DepartmentRepository;
import com.campus.lab_resource_platform.equipment.entity.Equipment;
import com.campus.lab_resource_platform.equipment.entity.EquipmentCategory;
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
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class EquipmentRecommendationServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private EquipmentRepository equipmentRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @InjectMocks
    private EquipmentRecommendationService recommendationService;

    private User student;
    private Department bioDept;
    private Equipment eq1;
    private Equipment eq2;
    private Equipment eqDecommissioned;

    @BeforeEach
    void setUp() {
        bioDept = Department.builder()
                .id(10L)
                .name("Bioengineering")
                .collegeId(1L)
                .build();

        student = new User();
        student.setId(100L);
        student.setEmail("student@campus.edu");
        student.setFullName("Alice Researcher");
        student.setRole(User.Role.RESEARCHER_STUDENT);
        student.setDepartmentId(10L);
        student.setCollegeId(1L);
        student.setInstitutionId(1L);

        EquipmentCategory genomicsCat = new EquipmentCategory();
        genomicsCat.setId(1L);
        genomicsCat.setName("Genomics");

        eq1 = Equipment.builder()
                .id(1L)
                .name("DNA Sequencer")
                .assetTag("SEQ-001")
                .category(genomicsCat)
                .status(EquipmentStatus.AVAILABLE)
                .departmentId(10L)
                .hourlyCost(BigDecimal.valueOf(150))
                .isShareable(true)
                .build();

        eq2 = Equipment.builder()
                .id(2L)
                .name("PCR Thermocycler")
                .assetTag("PCR-002")
                .category(genomicsCat)
                .status(EquipmentStatus.AVAILABLE)
                .departmentId(10L)
                .hourlyCost(BigDecimal.valueOf(50))
                .isShareable(false)
                .build();

        eqDecommissioned = Equipment.builder()
                .id(3L)
                .name("Old Centrifuge")
                .assetTag("CEN-OLD")
                .status(EquipmentStatus.DECOMMISSIONED)
                .departmentId(10L)
                .build();
    }

    @Test
    void testColdStartRecommendations_NoBookingHistory() {
        when(equipmentRepository.findByInstitutionIdOrCollegeId(1L, 1L)).thenReturn(List.of(eq1, eq2, eqDecommissioned));
        when(bookingRepository.findByUserId(eq(100L), any(Pageable.class))).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(departmentRepository.findAll()).thenReturn(List.of(bioDept));

        List<EquipmentRecommendationDto> recs = recommendationService.getRecommendationsForUser(student, 5);

        assertNotNull(recs);
        assertEquals(2, recs.size());
        // Verify decommissioned is filtered out
        assertTrue(recs.stream().noneMatch(r -> r.getEquipmentId().equals(3L)));
        // Verify recommendation reason explains department proximity
        assertTrue(recs.get(0).getRecommendationReason().contains("department"));
    }

    @Test
    void testPersonalizedRecommendations_WithBookingHistory() {
        when(equipmentRepository.findByInstitutionIdOrCollegeId(1L, 1L)).thenReturn(List.of(eq1, eq2));
        
        Booking pastBooking = Booking.builder()
                .id(501L)
                .equipment(eq1)
                .user(student)
                .status(BookingStatus.COMPLETED)
                .startTime(Instant.now().minusSeconds(86400))
                .endTime(Instant.now().minusSeconds(82800))
                .build();

        when(bookingRepository.findByUserId(eq(100L), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(pastBooking)));
        when(departmentRepository.findAll()).thenReturn(List.of(bioDept));

        List<EquipmentRecommendationDto> recs = recommendationService.getRecommendationsForUser(student, 5);

        assertNotNull(recs);
        assertEquals(2, recs.size());

        // eq2 has not been booked yet, but belongs to the same Genomics category -> should get high exploration score
        EquipmentRecommendationDto rec2 = recs.stream().filter(r -> r.getEquipmentId().equals(2L)).findFirst().orElseThrow();
        assertTrue(rec2.getRecommendationReason().contains("Genomics"));
        assertFalse(rec2.isPreviouslyUsed());

        // eq1 was previously booked
        EquipmentRecommendationDto rec1 = recs.stream().filter(r -> r.getEquipmentId().equals(1L)).findFirst().orElseThrow();
        assertTrue(rec1.isPreviouslyUsed());
        assertEquals(1L, rec1.getTotalPastBookings());
    }
}
