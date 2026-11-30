
package com.campus.lab_resource_platform.billing.service;

import com.campus.lab_resource_platform.billing.dto.InvoiceGenerationRequest;
import com.campus.lab_resource_platform.billing.dto.InvoiceResponse;
import com.campus.lab_resource_platform.billing.entity.*;
import com.campus.lab_resource_platform.billing.repository.*;
import com.campus.lab_resource_platform.common.exception.ForbiddenException;
import com.campus.lab_resource_platform.common.exception.ResourceNotFoundException;
import com.campus.lab_resource_platform.user.entity.User;
import com.campus.lab_resource_platform.user.repository.UserRepository;
import com.campus.lab_resource_platform.billing.dto.FinancialSummaryResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.campus.lab_resource_platform.billing.dto.InvoiceDetailResponse;
import com.campus.lab_resource_platform.billing.dto.InvoiceItemResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Year;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.time.Instant;
import java.util.Arrays;

@Service
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceItemRepository invoiceItemRepository;
    private final InvoiceNumberCounterRepository counterRepository;
    private final UsageChargeRepository chargeRepository;
    private final UserRepository userRepository;

    @Value("${app.billing.tax-percentage:0.00}")
    private BigDecimal taxPercentage;

    @Value("${app.billing.invoice-due-days:30}")
    private int invoiceDueDays;

    public InvoiceService(
            InvoiceRepository invoiceRepository,
            InvoiceItemRepository invoiceItemRepository,
            InvoiceNumberCounterRepository counterRepository,
            UsageChargeRepository chargeRepository,
            UserRepository userRepository) {

        this.invoiceRepository = invoiceRepository;
        this.invoiceItemRepository = invoiceItemRepository;
        this.counterRepository = counterRepository;
        this.chargeRepository = chargeRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public List<InvoiceResponse> generateDraftInvoices(
            InvoiceGenerationRequest request,
            String userEmail) {

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        if (user.getRole() != User.Role.INSTITUTION_ADMINISTRATOR) {
            throw new ForbiddenException(
                    "Only Institution Administrators can generate invoices");
        }

        Long institutionId = user.getInstitutionId() != null
                ? user.getInstitutionId()
                : user.getCollegeId();

        if (institutionId == null) {
            throw new IllegalArgumentException(
                    "User is not associated with an institution");
        }

        if (request == null
                || request.getInvoiceType() == null
                || request.getPeriodStart() == null
                || request.getPeriodEnd() == null) {
            throw new IllegalArgumentException(
                    "Invoice type and billing period are required");
        }

        if (request.getPeriodStart().isAfter(request.getPeriodEnd())) {
            throw new IllegalArgumentException(
                    "Period start cannot be after period end");
        }

        if (taxPercentage == null
                || taxPercentage.signum() < 0
                || invoiceDueDays < 0) {
            throw new IllegalStateException(
                    "Invalid invoice tax or due-date configuration");
        }

        ChargeType chargeType = request.getInvoiceType()
                == InvoiceType.INTERNAL_CHARGEBACK
                ? ChargeType.INTERNAL
                : ChargeType.EXTERNAL;

        List<UsageCharge> eligibleCharges =
                chargeRepository.findEligibleChargesForInvoice(
                        institutionId,
                        chargeType,
                        InvoiceChargeStatus.PENDING,
                        request.getPeriodStart(),
                        request.getPeriodEnd());

        Map<Long, List<UsageCharge>> groupedCharges =
                new LinkedHashMap<>();

        for (UsageCharge charge : eligibleCharges) {

            Long recipientId;

            if (chargeType == ChargeType.INTERNAL) {
                recipientId = charge.getDepartmentId();
            } else {
                User recipient = charge.getBooking().getUser();

                recipientId = recipient.getInstitutionId() != null
                        ? recipient.getInstitutionId()
                        : recipient.getCollegeId();
            }

            if (recipientId == null) {
                continue;
            }

            groupedCharges.computeIfAbsent(
                    recipientId,
                    key -> new ArrayList<>()
            ).add(charge);
        }

        List<InvoiceResponse> responses = new ArrayList<>();

        int invoiceYear = Year.now().getValue();

        for (Map.Entry<Long, List<UsageCharge>> entry
                : groupedCharges.entrySet()) {

            Long recipientId = entry.getKey();
            List<UsageCharge> charges = entry.getValue();

            BigDecimal subtotal = charges.stream()
                    .map(UsageCharge::getTotalCharge)
                    .filter(amount -> amount != null)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP);

            BigDecimal taxAmount = subtotal
                    .multiply(taxPercentage)
                    .divide(
                            BigDecimal.valueOf(100),
                            2,
                            RoundingMode.HALF_UP
                    );

            BigDecimal total = subtotal.add(taxAmount);

            // Generate the next invoice number atomically.
            Long nextNumber =
                    counterRepository.getNextNumber(invoiceYear);

            if (nextNumber == null) {
                throw new IllegalStateException(
                        "Unable to generate invoice number");
            }

            String invoiceNumber = String.format(
                    "INV-%d-%06d",
                    invoiceYear,
                    nextNumber
            );

            Invoice invoice = Invoice.builder()
                    .invoiceNumber(invoiceNumber)
                    .invoiceType(request.getInvoiceType())
                    .issuerInstitutionId(institutionId)
                    .billedInstitutionId(
                            chargeType == ChargeType.EXTERNAL
                                    ? recipientId : null)
                    .billedDepartmentId(
                            chargeType == ChargeType.INTERNAL
                                    ? recipientId : null)
                    .periodStart(request.getPeriodStart())
                    .periodEnd(request.getPeriodEnd())
                    .subtotal(subtotal)
                    .taxPercentage(taxPercentage)
                    .taxAmount(taxAmount)
                    .total(total)
                    .dueDate(
                            LocalDate.now().plusDays(invoiceDueDays))
                    .status(InvoiceStatus.DRAFT)
                    .createdBy(user.getId())
                    .build();

            Invoice savedInvoice =
                    invoiceRepository.save(invoice);

            List<InvoiceItem> items = new ArrayList<>();

            for (UsageCharge charge : charges) {

                InvoiceItem item = InvoiceItem.builder()
                        .invoice(savedInvoice)
                        .usageCharge(charge)
                        .amount(charge.getTotalCharge())
                        .build();

                items.add(item);

                // A charge in a draft invoice is not yet officially invoiced.
                charge.setInvoiceStatus(
                        InvoiceChargeStatus.DRAFTED);
            }

            invoiceItemRepository.saveAll(items);
            chargeRepository.saveAll(charges);

            responses.add(toResponse(savedInvoice));
        }

        return responses;
    }


    @Transactional
    public InvoiceResponse issueInvoice(Long invoiceId, String userEmail) {
        User user = getInvoiceUser(userEmail);
        Long institutionId = getInstitutionId(user);

        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Invoice not found"));

        if (!invoice.getIssuerInstitutionId().equals(institutionId)
                || user.getRole() != User.Role.INSTITUTION_ADMINISTRATOR) {
            throw new ForbiddenException(
                    "Only the issuing institution administrator can issue this invoice");
        }

        if (invoice.getStatus() != InvoiceStatus.DRAFT) {
            throw new IllegalStateException(
                    "Only draft invoices can be issued");
        }

        List<InvoiceItem> items =
                invoiceItemRepository.findByInvoiceId(invoiceId);

        if (items.isEmpty()) {
            throw new IllegalStateException(
                    "An invoice without charge items cannot be issued");
        }

        invoice.setStatus(InvoiceStatus.ISSUED);
        invoice.setIssuedAt(java.time.Instant.now());

        for (InvoiceItem item : items) {
            item.getUsageCharge().setInvoiceStatus(
                    InvoiceChargeStatus.INVOICED);
        }

        chargeRepository.saveAll(
                items.stream()
                        .map(InvoiceItem::getUsageCharge)
                        .toList()
        );

        return toResponse(invoiceRepository.save(invoice));
    }

    
@Transactional
public InvoiceResponse markInvoiceAsPaid(
        Long invoiceId, String userEmail) {

    User user = getInvoiceUser(userEmail);
    Long institutionId = getInstitutionId(user);

    Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
            .orElseThrow(() ->
                    new ResourceNotFoundException("Invoice not found"));

    boolean issuer = invoice.getIssuerInstitutionId() != null
            && invoice.getIssuerInstitutionId().equals(institutionId);

    boolean recipientInstitution =
            invoice.getBilledInstitutionId() != null
            && invoice.getBilledInstitutionId().equals(institutionId);

    boolean recipientDepartment =
            invoice.getBilledDepartmentId() != null
            && invoice.getBilledDepartmentId().equals(user.getDepartmentId())
            && user.getRole() == User.Role.DEPARTMENT_HEAD;

    boolean institutionAdmin =
            user.getRole() == User.Role.INSTITUTION_ADMINISTRATOR;

    if (!((institutionAdmin && recipientInstitution)
        || recipientDepartment)) {
        throw new ForbiddenException(
                "You are not authorized to mark this invoice as paid");
    }

    if (invoice.getStatus() != InvoiceStatus.ISSUED) {
        throw new IllegalStateException(
                "Only issued invoices can be marked as paid");
    }

    invoice.setStatus(InvoiceStatus.PAID);
    invoice.setPaidAt(java.time.Instant.now());

    List<InvoiceItem> items =
            invoiceItemRepository.findByInvoiceId(invoiceId);

    for (InvoiceItem item : items) {
        item.getUsageCharge().setInvoiceStatus(
                InvoiceChargeStatus.PAID);
    }

    chargeRepository.saveAll(
            items.stream()
                    .map(InvoiceItem::getUsageCharge)
                    .toList()
    );

    return toResponse(invoiceRepository.save(invoice));
}


    @Transactional
    public InvoiceResponse cancelInvoice(
            Long invoiceId, String userEmail) {

        User user = getInvoiceUser(userEmail);
        Long institutionId = getInstitutionId(user);

        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Invoice not found"));

        if (!invoice.getIssuerInstitutionId().equals(institutionId)
                || user.getRole() != User.Role.INSTITUTION_ADMINISTRATOR) {
            throw new ForbiddenException(
                    "Only the issuing institution administrator can cancel this invoice");
        }

        if (invoice.getStatus() != InvoiceStatus.DRAFT
                && invoice.getStatus() != InvoiceStatus.ISSUED) {
            throw new IllegalStateException(
                    "Only draft or issued invoices can be cancelled");
        }

        List<InvoiceItem> items =
                invoiceItemRepository.findByInvoiceId(invoiceId);

        boolean wasDraft = invoice.getStatus() == InvoiceStatus.DRAFT;

        for (InvoiceItem item : items) {
            item.getUsageCharge().setInvoiceStatus(
                    wasDraft
                            ? InvoiceChargeStatus.PENDING
                            : InvoiceChargeStatus.CANCELLED);
        }

        chargeRepository.saveAll(
                items.stream()
                        .map(InvoiceItem::getUsageCharge)
                        .toList()
        );

        if (wasDraft) {
            invoiceItemRepository.deleteAll(items);
        }

        invoice.setStatus(InvoiceStatus.CANCELLED);
        invoice.setCancelledAt(java.time.Instant.now());

        return toResponse(invoiceRepository.save(invoice));
    }

    private User getInvoiceUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));
    }

    private Long getInstitutionId(User user) {
        Long institutionId = user.getInstitutionId() != null
                ? user.getInstitutionId()
                : user.getCollegeId();

        if (institutionId == null) {
            throw new ForbiddenException(
                    "User is not associated with an institution");
        }

        return institutionId;
    }


    @Transactional(readOnly = true)
    public Page<InvoiceResponse> getIssuedInvoices(
            InvoiceStatus status, String userEmail, Pageable pageable) {

        User user = getInvoiceUser(userEmail);
        validateInvoiceReadAccess(user);
        Long institutionId = getInstitutionId(user);

        return invoiceRepository.findIssuedInvoices(
                institutionId, status, pageable
        ).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<InvoiceResponse> getReceivedInvoices(
            InvoiceStatus status, String userEmail, Pageable pageable) {

        User user = getInvoiceUser(userEmail);
        validateInvoiceReadAccess(user);
        Long institutionId = getInstitutionId(user);

        return invoiceRepository.findReceivedInvoices(
                institutionId, status, pageable
        ).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public InvoiceDetailResponse getInvoiceDetails(
            Long invoiceId, String userEmail) {

        User user = getInvoiceUser(userEmail);
        validateInvoiceReadAccess(user);
        Long institutionId = getInstitutionId(user);

        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Invoice not found"));

        boolean issuer = invoice.getIssuerInstitutionId()
                .equals(institutionId);

        boolean recipientInstitution =
                invoice.getBilledInstitutionId() != null
                && invoice.getBilledInstitutionId().equals(institutionId);

        boolean recipientDepartment =
                invoice.getBilledDepartmentId() != null
                && invoice.getBilledDepartmentId().equals(user.getDepartmentId());

        if (!issuer && !recipientInstitution && !recipientDepartment) {
            throw new ForbiddenException(
                    "You are not authorized to view this invoice");
        }

        List<InvoiceItemResponse> items =
                invoiceItemRepository.findByInvoiceId(invoiceId)
                        .stream()
                        .map(item -> {
                            UsageCharge charge = item.getUsageCharge();

                            return InvoiceItemResponse.builder()
                                    .id(item.getId())
                                    .usageChargeId(charge.getId())
                                    .bookingId(charge.getBooking() != null
                                            ? charge.getBooking().getId() : null)
                                    .equipmentId(charge.getEquipment() != null
                                            ? charge.getEquipment().getId() : null)
                                    .amount(item.getAmount())
                                    .createdAt(item.getCreatedAt())
                                    .build();
                        })
                        .toList();

        return InvoiceDetailResponse.builder()
                .invoice(toResponse(invoice))
                .items(items)
                .build();
    }

    private void validateInvoiceReadAccess(User user) {
        if (user.getRole() != User.Role.INSTITUTION_ADMINISTRATOR
                && user.getRole() != User.Role.DEPARTMENT_HEAD
                && user.getRole() != User.Role.LAB_MANAGER) {
            throw new ForbiddenException(
                    "You are not authorized to view invoices");
        }
    }


    @Transactional(readOnly = true)
    public FinancialSummaryResponse getFinancialSummary(
            Instant periodStart,
            Instant periodEnd,
            String userEmail) {

        User user = getInvoiceUser(userEmail);
        validateInvoiceReadAccess(user);

        Long institutionId = getInstitutionId(user);

        if (periodStart == null || periodEnd == null
                || periodStart.isAfter(periodEnd)) {
            throw new IllegalArgumentException(
                    "A valid financial summary period is required");
        }

        List<InvoiceStatus> activeStatuses = List.of(
                InvoiceStatus.ISSUED,
                InvoiceStatus.PAID
        );

        List<Invoice> issuedInvoices =
                invoiceRepository.findIssuedInvoicesForFinancialSummary(
                        institutionId, periodStart, periodEnd, activeStatuses);

        List<Invoice> receivedInvoices =
                invoiceRepository.findReceivedInvoicesForFinancialSummary(
                        institutionId, periodStart, periodEnd, activeStatuses);

        BigDecimal totalIssued = BigDecimal.ZERO;
        BigDecimal paidIssued = BigDecimal.ZERO;
        BigDecimal outstandingIssued = BigDecimal.ZERO;
        BigDecimal overdueIssued = BigDecimal.ZERO;

        for (Invoice invoice : issuedInvoices) {
            BigDecimal total = invoice.getTotal() != null
                    ? invoice.getTotal() : BigDecimal.ZERO;

            totalIssued = totalIssued.add(total);

            if (invoice.getStatus() == InvoiceStatus.PAID) {
                paidIssued = paidIssued.add(total);
            } else if (invoice.getStatus() == InvoiceStatus.ISSUED) {
                outstandingIssued = outstandingIssued.add(total);

                if (invoice.getDueDate() != null
                        && invoice.getDueDate().isBefore(LocalDate.now())) {
                    overdueIssued = overdueIssued.add(total);
                }
            }
        }

        BigDecimal totalReceived = BigDecimal.ZERO;
        BigDecimal paidReceived = BigDecimal.ZERO;
        BigDecimal outstandingReceived = BigDecimal.ZERO;
        BigDecimal overdueReceived = BigDecimal.ZERO;

        for (Invoice invoice : receivedInvoices) {
            BigDecimal total = invoice.getTotal() != null
                    ? invoice.getTotal() : BigDecimal.ZERO;

            totalReceived = totalReceived.add(total);

            if (invoice.getStatus() == InvoiceStatus.PAID) {
                paidReceived = paidReceived.add(total);
            } else if (invoice.getStatus() == InvoiceStatus.ISSUED) {
                outstandingReceived = outstandingReceived.add(total);

                if (invoice.getDueDate() != null
                        && invoice.getDueDate().isBefore(LocalDate.now())) {
                    overdueReceived = overdueReceived.add(total);
                }
            }
        }

        BigDecimal pendingCharges =
                chargeRepository.sumPendingUninvoicedCharges(
                        institutionId,
                        InvoiceChargeStatus.PENDING,
                        List.of(ChargeType.INTERNAL, ChargeType.EXTERNAL),
                        periodStart,
                        periodEnd
                );

        if (pendingCharges == null) {
            pendingCharges = BigDecimal.ZERO;
        }

        return FinancialSummaryResponse.builder()
                .institutionId(institutionId)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .totalIssuedAmount(totalIssued)
                .paidIssuedAmount(paidIssued)
                .outstandingIssuedAmount(outstandingIssued)
                .overdueIssuedAmount(overdueIssued)
                .totalReceivedAmount(totalReceived)
                .paidReceivedAmount(paidReceived)
                .outstandingReceivedAmount(outstandingReceived)
                .overdueReceivedAmount(overdueReceived)
                .pendingUninvoicedCharges(pendingCharges)
                .build();
    }



    private InvoiceResponse toResponse(Invoice invoice) {

        return InvoiceResponse.builder()
                .id(invoice.getId())
                .invoiceNumber(invoice.getInvoiceNumber())
                .invoiceType(invoice.getInvoiceType())
                .issuerInstitutionId(invoice.getIssuerInstitutionId())
                .billedInstitutionId(invoice.getBilledInstitutionId())
                .billedDepartmentId(invoice.getBilledDepartmentId())
                .periodStart(invoice.getPeriodStart())
                .periodEnd(invoice.getPeriodEnd())
                .subtotal(invoice.getSubtotal())
                .taxPercentage(invoice.getTaxPercentage())
                .taxAmount(invoice.getTaxAmount())
                .total(invoice.getTotal())
                .dueDate(invoice.getDueDate())
                .status(invoice.getStatus())
                .issuedAt(invoice.getIssuedAt())
                .paidAt(invoice.getPaidAt())
                .cancelledAt(invoice.getCancelledAt())
                .createdAt(invoice.getCreatedAt())
                .overdue(
                        invoice.getStatus() == InvoiceStatus.ISSUED
                        && invoice.getDueDate() != null
                        && invoice.getDueDate().isBefore(LocalDate.now()))
                .build();
    }
}
