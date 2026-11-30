package com.campus.lab_resource_platform.dashboard.service;

import com.campus.lab_resource_platform.booking.entity.Booking;
import com.campus.lab_resource_platform.booking.entity.BookingStatus;
import com.campus.lab_resource_platform.booking.repository.BookingRepository;
import com.campus.lab_resource_platform.department.entity.Department;
import com.campus.lab_resource_platform.department.repository.DepartmentRepository;
import com.campus.lab_resource_platform.equipment.entity.Equipment;
import com.campus.lab_resource_platform.equipment.entity.EquipmentStatus;
import com.campus.lab_resource_platform.equipment.repository.EquipmentRepository;
import com.campus.lab_resource_platform.dashboard.dto.EquipmentRecommendationDto;
import com.campus.lab_resource_platform.user.entity.User;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class EquipmentRecommendationService {

    private final BookingRepository bookingRepository;
    private final EquipmentRepository equipmentRepository;
    private final DepartmentRepository departmentRepository;

    public EquipmentRecommendationService(
            BookingRepository bookingRepository,
            EquipmentRepository equipmentRepository,
            DepartmentRepository departmentRepository) {
        this.bookingRepository = bookingRepository;
        this.equipmentRepository = equipmentRepository;
        this.departmentRepository = departmentRepository;
    }

    @Transactional(readOnly = true)
    public List<EquipmentRecommendationDto> getRecommendationsForUser(User user, int limit) {
        if (user == null) {
            return Collections.emptyList();
        }

        Long userCollegeId = user.getCollegeId() != null ? user.getCollegeId() : user.getInstitutionId();
        if (userCollegeId == null) {
            userCollegeId = 1L;
        }

        // Fetch candidate equipment accessible to the user
        List<Equipment> allAccessible = equipmentRepository.findByInstitutionIdOrCollegeId(userCollegeId, userCollegeId);
        
        // Exclude decommissioned or maintenance equipment
        List<Equipment> availableCandidates = allAccessible.stream()
                .filter(e -> e.getStatus() == EquipmentStatus.AVAILABLE || e.getStatus() == EquipmentStatus.IN_USE)
                .collect(Collectors.toList());

        if (availableCandidates.isEmpty()) {
            return Collections.emptyList();
        }

        // Fetch user bookings
        List<Booking> userBookings = bookingRepository.findByUserId(user.getId(), Pageable.unpaged()).getContent();

        // Map department names
        Map<Long, String> departmentNames = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Department::getName, (a, b) -> a));

        // Group past bookings by equipment and category
        Map<Long, Long> bookingsPerEquipment = userBookings.stream()
                .filter(b -> b.getEquipment() != null)
                .collect(Collectors.groupingBy(b -> b.getEquipment().getId(), Collectors.counting()));

        Map<String, Long> categoryFrequency = new HashMap<>();
        for (Booking b : userBookings) {
            if (b.getEquipment() != null) {
                String cat = getCategoryName(b.getEquipment());
                if (cat != null && !cat.isBlank()) {
                    categoryFrequency.put(cat, categoryFrequency.getOrDefault(cat, 0L) + 1L);
                }
            }
        }

        List<EquipmentRecommendationDto> recommendations = new ArrayList<>();

        if (userBookings.isEmpty()) {
            // Cold start: Recommend popular and available equipment in user's department or college
            for (Equipment eq : availableCandidates) {
                boolean isSameDept = user.getDepartmentId() != null && user.getDepartmentId().equals(eq.getDepartmentId());
                double score = 50.0;
                String reason;

                if (isSameDept) {
                    score += 35.0;
                    reason = "Popular equipment available in your department (" + departmentNames.getOrDefault(eq.getDepartmentId(), "Department Lab") + ").";
                } else if (Boolean.TRUE.equals(eq.getIsShareable())) {
                    score += 20.0;
                    reason = "High-availability instrument open for inter-lab sharing.";
                } else {
                    reason = "Available for research booking in your campus.";
                }

                if (eq.getStatus() == EquipmentStatus.AVAILABLE) {
                    score += 10.0;
                }

                recommendations.add(buildDto(eq, departmentNames, score, reason, false, 0));
            }
        } else {
            // Personalized rule-based scoring based on booking history
            for (Equipment eq : availableCandidates) {
                Long pastBookings = bookingsPerEquipment.getOrDefault(eq.getId(), 0L);
                String eqCategory = getCategoryName(eq);
                long catFrequency = categoryFrequency.getOrDefault(eqCategory, 0L);
                boolean isSameDept = user.getDepartmentId() != null && user.getDepartmentId().equals(eq.getDepartmentId());

                double score = 30.0;
                StringBuilder reasonBuilder = new StringBuilder();

                // Rule 1: Category affinity
                if (catFrequency > 0) {
                    score += Math.min(35.0, catFrequency * 10.0);
                    reasonBuilder.append("Matches your frequent use of ").append(eqCategory).append(" instruments. ");
                }

                // Rule 2: Department proximity
                if (isSameDept) {
                    score += 15.0;
                    if (reasonBuilder.isEmpty()) {
                        reasonBuilder.append("Located in your department lab. ");
                    }
                }

                // Rule 3: Exploration preference - prefer relevant equipment the researcher has not frequently used
                if (pastBookings == 0) {
                    score += 20.0; // Boost new discoveries
                    if (catFrequency > 0) {
                        reasonBuilder.append("Broaden your workflow with this new instrument in ").append(eqCategory).append(". ");
                    } else {
                        reasonBuilder.append("Recommended resource in your laboratory. ");
                    }
                } else if (pastBookings < 3) {
                    score += 10.0;
                    reasonBuilder.append("Previously utilized (").append(pastBookings).append(" time").append(pastBookings > 1 ? "s" : "").append("). ");
                } else {
                    // Frequently used equipment gets a slight penalty so we don't just echo their exact history
                    score += 5.0;
                    reasonBuilder.append("Regularly booked by you (").append(pastBookings).append(" bookings). ");
                }

                // Rule 4: Immediate availability bonus
                if (eq.getStatus() == EquipmentStatus.AVAILABLE) {
                    score += 10.0;
                }

                // Rule 5: Shareable resource
                if (Boolean.TRUE.equals(eq.getIsShareable())) {
                    score += 5.0;
                }

                String finalReason = reasonBuilder.toString().trim();
                if (finalReason.isEmpty()) {
                    finalReason = "Recommended based on lab equipment compatibility and schedule availability.";
                }

                recommendations.add(buildDto(eq, departmentNames, score, finalReason, pastBookings > 0, pastBookings));
            }
        }

        // Sort by score descending and limit results
        recommendations.sort(Comparator.comparingDouble(EquipmentRecommendationDto::getRecommendationScore).reversed());

        int resultLimit = limit > 0 ? Math.min(limit, recommendations.size()) : recommendations.size();
        return recommendations.subList(0, resultLimit);
    }

    private String getCategoryName(Equipment eq) {
        if (eq.getCategory() != null && eq.getCategory().getName() != null) {
            return eq.getCategory().getName();
        }
        if (eq.getLegacyCategory() != null && !eq.getLegacyCategory().isBlank()) {
            return eq.getLegacyCategory();
        }
        return "General";
    }

    private EquipmentRecommendationDto buildDto(
            Equipment eq,
            Map<Long, String> departmentNames,
            double score,
            String reason,
            boolean previouslyUsed,
            long pastBookings) {
        return EquipmentRecommendationDto.builder()
                .equipmentId(eq.getId())
                .equipmentName(eq.getName())
                .assetTag(eq.getAssetTag())
                .category(getCategoryName(eq))
                .departmentName(departmentNames.getOrDefault(eq.getDepartmentId(), "Campus Lab"))
                .location(eq.getLocation())
                .status(eq.getStatus() != null ? eq.getStatus().name() : "AVAILABLE")
                .hourlyCost(eq.getHourlyCost())
                .recommendationScore(Math.round(score * 10.0) / 10.0)
                .recommendationReason(reason)
                .previouslyUsed(previouslyUsed)
                .shareable(Boolean.TRUE.equals(eq.getIsShareable()))
                .totalPastBookings(pastBookings)
                .build();
    }
}
