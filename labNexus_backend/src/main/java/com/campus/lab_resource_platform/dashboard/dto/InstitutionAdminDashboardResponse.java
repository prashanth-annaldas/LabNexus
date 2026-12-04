package com.campus.lab_resource_platform.dashboard.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstitutionAdminDashboardResponse {
    private Long institutionId;
    private String institutionName;

    // A. Institutional Equipment Utilization
    private long totalEquipment;
    private long totalDepartments;
    private double overallInstitutionUtilizationRate;
    private Map<String, Long> departmentEquipmentDistribution;
    private List<DepartmentUtilizationSummaryDto> crossDepartmentUtilization;
    private List<EquipmentLifecycleRoiDto> underutilizedEquipment;

    // B. Operational Performance
    private long totalBookings;
    private List<DepartmentBookingSummaryDto> departmentBookingComparison;
    private double overallNoShowRate;
    private long totalMaintenanceDowntimeMinutes;
    private double totalMaintenanceDowntimeHours;
    private long totalInterDepartmentSharingVolume;
    private double totalSharedHours;

    // C. Procurement & Cost Intelligence
    private BigDecimal totalAssetValue; // sum of purchaseCost
    private BigDecimal totalMaintenanceExpenditure; // sum of WorkOrder cost
    private BigDecimal costPerUtilizationHour; // totalExpenditure / totalUtilizationHours
    private List<DepartmentBudgetSummaryDto> departmentBudgetUtilization;

    // D. Equipment Lifecycle & ROI Metrics
    private List<EquipmentLifecycleRoiDto> equipmentLifecycleAndRoi;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DepartmentUtilizationSummaryDto {
        private Long departmentId;
        private String departmentName;
        private long equipmentCount;
        private double utilizationRate;
        private double totalHours;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DepartmentBookingSummaryDto {
        private Long departmentId;
        private String departmentName;
        private long totalBookings;
        private long completedBookings;
        private long noShowBookings;
        private double noShowRate;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DepartmentBudgetSummaryDto {
        private Long departmentId;
        private String departmentName;
        private BigDecimal allocatedBudget;
        private BigDecimal spentBudget;
        private BigDecimal remainingBudget;
        private double spentPercentage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EquipmentLifecycleRoiDto {
        private Long equipmentId;
        private String equipmentName;
        private String assetTag;
        private String category;
        private String departmentName;
        private LocalDate purchaseDate;
        private double ageYears;
        private BigDecimal purchaseCost;
        private BigDecimal totalMaintenanceCost;
        private double totalUtilizationHours;
        private BigDecimal revenueGenerated;
        private double maintenanceToPurchaseRatioPercent;
        private BigDecimal effectiveCostPerHour;
        private String lifecycleStatus; // OPTIMAL, HIGH_MAINTENANCE, END_OF_LIFE, UNDERUTILIZED
    }
}
