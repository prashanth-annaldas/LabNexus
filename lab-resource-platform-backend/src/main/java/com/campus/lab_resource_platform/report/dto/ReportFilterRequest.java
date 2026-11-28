package com.campus.lab_resource_platform.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportFilterRequest {
    private ReportType reportType;
    private Instant startDate;
    private Instant endDate;
    private Long departmentId;
    private Long collegeId;
    private Long categoryId;
    private Long equipmentId;
    private String format; // JSON, PDF, EXCEL
}
