
package com.campus.lab_resource_platform.billing.controller;

import com.campus.lab_resource_platform.billing.dto.InvoiceDetailResponse;
import com.campus.lab_resource_platform.billing.dto.InvoiceGenerationRequest;
import com.campus.lab_resource_platform.billing.dto.InvoiceResponse;
import com.campus.lab_resource_platform.billing.entity.InvoiceStatus;
import com.campus.lab_resource_platform.billing.service.InvoiceService;
import com.campus.lab_resource_platform.billing.dto.FinancialSummaryResponse;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.time.Instant;

@RestController
@RequestMapping("/api/billing/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @PostMapping("/drafts")
    public ResponseEntity<List<InvoiceResponse>> generateDraftInvoices(
            @Valid @RequestBody InvoiceGenerationRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                invoiceService.generateDraftInvoices(
                        request, authentication.getName()));
    }

    @GetMapping("/issued")
    public ResponseEntity<Page<InvoiceResponse>> getIssuedInvoices(
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication) {

        Pageable pageable = PageRequest.of(page, size);

        return ResponseEntity.ok(
                invoiceService.getIssuedInvoices(
                        status, authentication.getName(), pageable));
    }

    @GetMapping("/received")
    public ResponseEntity<Page<InvoiceResponse>> getReceivedInvoices(
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication) {

        Pageable pageable = PageRequest.of(page, size);

        return ResponseEntity.ok(
                invoiceService.getReceivedInvoices(
                        status, authentication.getName(), pageable));
    }

    @GetMapping("/{invoiceId}")
    public ResponseEntity<InvoiceDetailResponse> getInvoiceDetails(
            @PathVariable Long invoiceId,
            Authentication authentication) {

        return ResponseEntity.ok(
                invoiceService.getInvoiceDetails(
                        invoiceId, authentication.getName()));
    }

    @PatchMapping("/{invoiceId}/issue")
    public ResponseEntity<InvoiceResponse> issueInvoice(
            @PathVariable Long invoiceId,
            Authentication authentication) {

        return ResponseEntity.ok(
                invoiceService.issueInvoice(
                        invoiceId, authentication.getName()));
    }

    @PatchMapping("/{invoiceId}/pay")
    public ResponseEntity<InvoiceResponse> markInvoiceAsPaid(
            @PathVariable Long invoiceId,
            Authentication authentication) {

        return ResponseEntity.ok(
                invoiceService.markInvoiceAsPaid(
                        invoiceId, authentication.getName()));
    }

    @PatchMapping("/{invoiceId}/cancel")
    public ResponseEntity<InvoiceResponse> cancelInvoice(
            @PathVariable Long invoiceId,
            Authentication authentication) {

        return ResponseEntity.ok(
                invoiceService.cancelInvoice(
                        invoiceId, authentication.getName()));
    }


    @GetMapping("/financial-summary")
    public ResponseEntity<FinancialSummaryResponse> getFinancialSummary(
            @RequestParam Instant periodStart,
            @RequestParam Instant periodEnd,
            Authentication authentication) {

        return ResponseEntity.ok(
                invoiceService.getFinancialSummary(
                        periodStart,
                        periodEnd,
                        authentication.getName()
                )
        );
    }

}
