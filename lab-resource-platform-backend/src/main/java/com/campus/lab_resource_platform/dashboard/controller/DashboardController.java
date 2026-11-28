package com.campus.lab_resource_platform.dashboard.controller;

import com.campus.lab_resource_platform.common.exception.ForbiddenException;
import com.campus.lab_resource_platform.common.exception.ResourceNotFoundException;
import com.campus.lab_resource_platform.dashboard.dto.DepartmentDashboardResponse;
import com.campus.lab_resource_platform.dashboard.dto.EquipmentRecommendationDto;
import com.campus.lab_resource_platform.dashboard.dto.InstitutionAdminDashboardResponse;
import com.campus.lab_resource_platform.dashboard.dto.StudentDashboardResponse;
import com.campus.lab_resource_platform.dashboard.service.DepartmentDashboardService;
import com.campus.lab_resource_platform.dashboard.service.EquipmentRecommendationService;
import com.campus.lab_resource_platform.dashboard.service.InstitutionAdminDashboardService;
import com.campus.lab_resource_platform.dashboard.service.StudentDashboardService;
import com.campus.lab_resource_platform.user.entity.User;
import com.campus.lab_resource_platform.user.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final UserRepository userRepository;
    private final StudentDashboardService studentDashboardService;
    private final EquipmentRecommendationService recommendationService;
    private final DepartmentDashboardService departmentDashboardService;
    private final InstitutionAdminDashboardService institutionAdminDashboardService;

    public DashboardController(
            UserRepository userRepository,
            StudentDashboardService studentDashboardService,
            EquipmentRecommendationService recommendationService,
            DepartmentDashboardService departmentDashboardService,
            InstitutionAdminDashboardService institutionAdminDashboardService) {
        this.userRepository = userRepository;
        this.studentDashboardService = studentDashboardService;
        this.recommendationService = recommendationService;
        this.departmentDashboardService = departmentDashboardService;
        this.institutionAdminDashboardService = institutionAdminDashboardService;
    }

    /**
     * Researcher & Student Personalized Dashboard API
     */
    @GetMapping({"/researcher", "/student"})
    public ResponseEntity<StudentDashboardResponse> getResearcherDashboard(Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        StudentDashboardResponse response = studentDashboardService.getStudentDashboard(user);
        return ResponseEntity.ok(response);
    }

    /**
     * Standalone Rule-Based Equipment Recommendations API
     */
    @GetMapping("/recommendations")
    public ResponseEntity<List<EquipmentRecommendationDto>> getRecommendations(
            @RequestParam(defaultValue = "10") int limit,
            Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        List<EquipmentRecommendationDto> recommendations = recommendationService.getRecommendationsForUser(user, limit);
        return ResponseEntity.ok(recommendations);
    }

    /**
     * Lab Manager / Department Head Department-Level Operational Dashboard API
     */
    @GetMapping("/department")
    public ResponseEntity<DepartmentDashboardResponse> getDepartmentDashboard(
            @RequestParam(required = false) Long departmentId,
            Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        DepartmentDashboardResponse response = departmentDashboardService.getDepartmentDashboard(user, departmentId);
        return ResponseEntity.ok(response);
    }

    /**
     * Institution Administrator Institutional Analytics Dashboard API
     */
    @GetMapping("/institution")
    public ResponseEntity<InstitutionAdminDashboardResponse> getInstitutionDashboard(
            @RequestParam(required = false) Long institutionId,
            Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        InstitutionAdminDashboardResponse response = institutionAdminDashboardService.getInstitutionDashboard(user, institutionId);
        return ResponseEntity.ok(response);
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new ForbiddenException("Authentication required to access dashboard");
        }
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + authentication.getName()));
    }
}
