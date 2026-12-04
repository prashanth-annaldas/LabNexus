package com.campus.lab_resource_platform.dashboard.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudentDashboardResponse {
    private Long userId;
    private String userName;
    private String userEmail;
    private Long departmentId;
    private String departmentName;

    // Booking counts
    private long totalBookings;
    private long upcomingBookings;
    private long completedBookings;
    private long cancelledBookings;
    private long pendingBookings;
    private long inUseBookings;
    private long rejectedBookings;
    private long noShowBookings;

    // Usage summary
    private double totalHoursUsed;
    private BigDecimal totalExpenditure;

    // Detailed lists
    private List<BookingHistoryItemDto> recentBookings;
    private List<EquipmentUsageStatDto> recentlyUsedEquipment;
    private List<EquipmentUsageStatDto> mostFrequentEquipment;
    private List<ActivityTimelineDto> bookingActivityOverTime;
    private List<EquipmentAvailabilityDto> equipmentAvailability;
    private List<EquipmentRecommendationDto> recommendations;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BookingHistoryItemDto {
        private Long bookingId;
        private Long equipmentId;
        private String equipmentName;
        private String category;
        private Instant startTime;
        private Instant endTime;
        private double durationHours;
        private String status;
        private String purpose;
        private BigDecimal fee;
        private Instant createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EquipmentUsageStatDto {
        private Long equipmentId;
        private String equipmentName;
        private String assetTag;
        private String category;
        private String departmentName;
        private String status;
        private long bookingCount;
        private double totalHours;
        private Instant lastUsedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActivityTimelineDto {
        private String period;
        private long bookingCount;
        private double totalHours;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EquipmentAvailabilityDto {
        private Long equipmentId;
        private String equipmentName;
        private String category;
        private String status;
        private boolean isAvailableNow;
        private Instant nextAvailableSlot;
    }
}
