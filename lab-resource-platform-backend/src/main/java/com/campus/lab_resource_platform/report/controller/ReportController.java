package com.campus.lab_resource_platform.report.controller;

import com.campus.lab_resource_platform.common.exception.ForbiddenException;
import com.campus.lab_resource_platform.common.exception.ResourceNotFoundException;
import com.campus.lab_resource_platform.report.dto.ReportDataResponse;
import com.campus.lab_resource_platform.report.dto.ReportFilterRequest;
import com.campus.lab_resource_platform.report.dto.ReportType;
import com.campus.lab_resource_platform.report.service.AnalyticsReportService;
import com.campus.lab_resource_platform.report.service.ReportExcelExportService;
import com.campus.lab_resource_platform.report.service.ReportPdfExportService;
import com.campus.lab_resource_platform.user.entity.User;
import com.campus.lab_resource_platform.user.repository.UserRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.format.DateTimeFormatter;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final UserRepository userRepository;
    private final AnalyticsReportService reportService;
    private final ReportPdfExportService pdfExportService;
    private final ReportExcelExportService excelExportService;

    public ReportController(
            UserRepository userRepository,
            AnalyticsReportService reportService,
            ReportPdfExportService pdfExportService,
            ReportExcelExportService excelExportService) {
        this.userRepository = userRepository;
        this.reportService = reportService;
        this.pdfExportService = pdfExportService;
        this.excelExportService = excelExportService;
    }

    /**
     * Preview JSON Report Data
     */
    @PostMapping("/preview")
    public ResponseEntity<ReportDataResponse> previewReport(
            @RequestBody ReportFilterRequest request,
            Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        validateStaffAccess(user);
        ReportDataResponse response = reportService.generateReport(request, user);
        return ResponseEntity.ok(response);
    }

    /**
     * Export Report as PDF
     */
    @PostMapping("/export/pdf")
    public ResponseEntity<byte[]> exportPdf(
            @RequestBody ReportFilterRequest request,
            Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        validateStaffAccess(user);
        ReportDataResponse reportData = reportService.generateReport(request, user);
        byte[] pdfBytes = pdfExportService.exportToPdf(reportData);

        String filename = "Report_" + reportData.getReportType().name() + "_" + System.currentTimeMillis() + ".pdf";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }

    /**
     * Export Report as Excel (.xlsx)
     */
    @PostMapping("/export/excel")
    public ResponseEntity<byte[]> exportExcel(
            @RequestBody ReportFilterRequest request,
            Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        validateStaffAccess(user);
        ReportDataResponse reportData = reportService.generateReport(request, user);
        byte[] excelBytes = excelExportService.exportToExcel(reportData);

        String filename = "Report_" + reportData.getReportType().name() + "_" + System.currentTimeMillis() + ".xlsx";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(excelBytes);
    }

    /**
     * GET Convenience Endpoint for JSON data
     */
    @GetMapping("/{reportType}/data")
    public ResponseEntity<ReportDataResponse> getReportData(
            @PathVariable ReportType reportType,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long collegeId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long equipmentId,
            Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        validateStaffAccess(user);

        ReportFilterRequest request = ReportFilterRequest.builder()
                .reportType(reportType)
                .startDate(startDate)
                .endDate(endDate)
                .departmentId(departmentId)
                .collegeId(collegeId)
                .categoryId(categoryId)
                .equipmentId(equipmentId)
                .build();

        ReportDataResponse response = reportService.generateReport(request, user);
        return ResponseEntity.ok(response);
    }

    /**
     * GET Convenience Endpoint for PDF export
     */
    @GetMapping("/{reportType}/export/pdf")
    public ResponseEntity<byte[]> getPdfExport(
            @PathVariable ReportType reportType,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long collegeId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long equipmentId,
            Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        validateStaffAccess(user);

        ReportFilterRequest request = ReportFilterRequest.builder()
                .reportType(reportType)
                .startDate(startDate)
                .endDate(endDate)
                .departmentId(departmentId)
                .collegeId(collegeId)
                .categoryId(categoryId)
                .equipmentId(equipmentId)
                .build();

        ReportDataResponse reportData = reportService.generateReport(request, user);
        byte[] pdfBytes = pdfExportService.exportToPdf(reportData);
        String filename = "Report_" + reportType.name() + "_" + System.currentTimeMillis() + ".pdf";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }

    /**
     * GET Convenience Endpoint for Excel export
     */
    @GetMapping("/{reportType}/export/excel")
    public ResponseEntity<byte[]> getExcelExport(
            @PathVariable ReportType reportType,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long collegeId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long equipmentId,
            Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        validateStaffAccess(user);

        ReportFilterRequest request = ReportFilterRequest.builder()
                .reportType(reportType)
                .startDate(startDate)
                .endDate(endDate)
                .departmentId(departmentId)
                .collegeId(collegeId)
                .categoryId(categoryId)
                .equipmentId(equipmentId)
                .build();

        ReportDataResponse reportData = reportService.generateReport(request, user);
        byte[] excelBytes = excelExportService.exportToExcel(reportData);
        String filename = "Report_" + reportType.name() + "_" + System.currentTimeMillis() + ".xlsx";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(excelBytes);
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new ForbiddenException("Authentication required to access reports");
        }
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + authentication.getName()));
    }

    private void validateStaffAccess(User user) {
        User.Role r = user.getRole();
        if (r == User.Role.RESEARCHER_STUDENT) {
            throw new ForbiddenException("Access denied. Analytics reporting is accessible to Lab Technicians, Lab Managers, Department Heads, and Administrators.");
        }
    }
}
