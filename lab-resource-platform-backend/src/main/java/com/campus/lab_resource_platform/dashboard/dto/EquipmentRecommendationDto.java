package com.campus.lab_resource_platform.dashboard.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EquipmentRecommendationDto {
    private Long equipmentId;
    private String equipmentName;
    private String assetTag;
    private String category;
    private String departmentName;
    private String location;
    private String status;
    private BigDecimal hourlyCost;
    private double recommendationScore;
    private String recommendationReason;
    private boolean previouslyUsed;
    private boolean shareable;
    private long totalPastBookings;
}
