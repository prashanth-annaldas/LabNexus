package com.campus.lab_resource_platform.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportDataResponse {
    private String reportTitle;
    private ReportType reportType;
    private Instant generatedAt;
    private String generatedBy;
    private String institutionName;
    private String filterPeriodSummary;
    private Map<String, Object> filtersApplied;
    private List<KpiSummaryCardDto> summaryKpis;
    private List<String> tableHeaders;
    private List<Map<String, Object>> rows;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KpiSummaryCardDto {
        private String label;
        private String value;
        private String subtitle;
        private String status; // POSITIVE, NEUTRAL, WARNING
    }
}
