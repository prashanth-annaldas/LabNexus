package com.campus.lab_resource_platform.dashboard.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DepartmentDashboardResponse {
    private Long departmentId;
    private String departmentName;
    private Long collegeId;
    private String collegeName;

    // A. Equipment Utilization Intelligence
    private long totalEquipment;
    private long availableEquipment;
    private long inUseEquipment;
    private long maintenanceEquipment;
    private long decommissionedEquipment;
    private double overallUtilizationRate;
    private List<EquipmentUtilizationItemDto> equipmentWiseUtilization;
    private List<EquipmentUtilizationItemDto> mostUtilizedEquipment;
    private List<EquipmentUtilizationItemDto> leastUtilizedEquipment;
    private List<EquipmentUtilizationItemDto> idleEquipment;
    private List<TrendPointDto> utilizationTrends;

    // B. Booking Intelligence
    private long totalBookings;
    private long pendingApprovals;
    private long approvedBookings;
    private long rejectedBookings;
    private long cancelledBookings;
    private long completedBookings;
    private long inUseBookings;
    private long noShowCount;
    private double noShowRate; // noShow / (completed + noShow + inUse)
    private List<TrendPointDto> bookingTrends;
    private List<PeakDemandSlotDto> peakDemandTimes;
    private List<HighDemandEquipmentDto> highDemandEquipment;

    // C. Maintenance and Downtime
    private long activeMaintenanceRequests;
    private long equipmentUnderMaintenance;
    private long totalDowntimeMinutes;
    private double totalDowntimeHours;
    private long scheduledUpcomingMaintenance;
    private long unresolvedIssues;
    private BigDecimal totalMaintenanceCost;

    // D. Sharing and Cross-Lab Utilization
    private long externalSharingRequests;
    private long interDepartmentBookings;
    private double sharedEquipmentHours;
    private double incomingSharingHours;
    private double outgoingSharingHours;
    private BigDecimal sharingFeesEarned;
    private BigDecimal sharingFeesOwed;

    // E. Procurement Recommendations (Rule-based)
    private List<ProcurementRecommendationDto> procurementRecommendations;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EquipmentUtilizationItemDto {
        private Long equipmentId;
        private String equipmentName;
        private String assetTag;
        private String category;
        private String status;
        private double utilizationRate;
        private double totalUsedHours;
        private double operatingHoursAvailable;
        private long totalBookings;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TrendPointDto {
        private String label;
        private double value;
        private long count;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PeakDemandSlotDto {
        private String dayOfWeek;
        private String timeSlot;
        private long bookingCount;
        private double utilizationPercent;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HighDemandEquipmentDto {
        private Long equipmentId;
        private String equipmentName;
        private String category;
        private long bookingCount;
        private long waitlistCount;
        private double utilizationRate;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProcurementRecommendationDto {
        private Long equipmentId;
        private String equipmentName;
        private String category;
        private String action; // PROCURE_NEW, EXPAND_CAPACITY, SHARE_EXTERNALLY, RELOCATE_IDLE
        private String priority; // HIGH, MEDIUM, LOW
        private double currentUtilizationRate;
        private long waitlistCount;
        private long rejectedBookingsCount;
        private String rationale;
    }
}
