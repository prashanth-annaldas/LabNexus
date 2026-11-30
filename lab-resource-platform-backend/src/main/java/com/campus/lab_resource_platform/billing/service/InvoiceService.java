
package com.campus.lab_resource_platform.billing.service;

import com.campus.lab_resource_platform.billing.entity.ChargeType;
import com.campus.lab_resource_platform.billing.entity.Invoice;
import com.campus.lab_resource_platform.billing.entity.InvoiceItem;
import com.campus.lab_resource_platform.billing.entity.InvoiceStatus;
import com.campus.lab_resource_platform.billing.entity.UsageCharge;

import com.campus.lab_resource_platform.billing.repository.InvoiceItemRepository;
import com.campus.lab_resource_platform.billing.repository.InvoiceRepository;
import com.campus.lab_resource_platform.billing.repository.UsageChargeRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class InvoiceService {

    private static final ZoneId IST =
            ZoneId.of("Asia/Kolkata");

    private final InvoiceRepository invoiceRepository;
    private final InvoiceItemRepository invoiceItemRepository;
    private final UsageChargeRepository usageChargeRepository;

    public InvoiceService(
            InvoiceRepository invoiceRepository,
            InvoiceItemRepository invoiceItemRepository,
            UsageChargeRepository usageChargeRepository) {

        this.invoiceRepository = invoiceRepository;
        this.invoiceItemRepository = invoiceItemRepository;
        this.usageChargeRepository = usageChargeRepository;
    }

    // Generate monthly consolidated invoices
    @Transactional
    public List<Invoice> generateMonthlyInvoices(
            Long ownerInstitutionId,
            int year,
            int month) {

        if (ownerInstitutionId == null || ownerInstitutionId <= 0) {
            throw new IllegalArgumentException(
                    "Invalid owner institution ID");
        }

        YearMonth billingPeriod = YearMonth.of(year, month);

        Instant startDate = billingPeriod.atDay(1)
                .atStartOfDay(IST)
                .toInstant();

        Instant endDate = billingPeriod.plusMonths(1)
                .atDay(1)
                .atStartOfDay(IST)
                .toInstant();

        // Fetch external usage charges for the selected month
        List<UsageCharge> externalCharges =
                usageChargeRepository
                        .findByChargeTypeAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                                ChargeType.EXTERNAL,
                                startDate,
                                endDate
                        );

        // Keep charges belonging to this equipment-owning institution
        List<UsageCharge> ownerCharges = externalCharges.stream()
                .filter(charge ->
                        Objects.equals(
                                charge.getInstitutionId(),
                                ownerInstitutionId
                        ))
                .filter(charge -> charge.getUser() != null)
                .filter(charge ->
                        getPartnerInstitutionId(charge) != null
                )
                .filter(charge ->
                        !Objects.equals(
                                getPartnerInstitutionId(charge),
                                ownerInstitutionId
                        ))
                .toList();

        // Group charges by partner institution
        Map<Long, List<UsageCharge>> chargesByPartner =
                ownerCharges.stream()
                        .collect(Collectors.groupingBy(
                                this::getPartnerInstitutionId
                        ));

        List<Invoice> generatedInvoices = new ArrayList<>();

        for (Map.Entry<Long, List<UsageCharge>> entry :
                chargesByPartner.entrySet()) {

            Long partnerInstitutionId = entry.getKey();

            Invoice invoice = invoiceRepository
                    .findByOwnerInstitutionIdAndPartnerInstitutionIdAndBillingYearAndBillingMonth(
                            ownerInstitutionId,
                            partnerInstitutionId,
                            year,
                            month
                    )
                    .orElseGet(() -> createDraftInvoice(
                            ownerInstitutionId,
                            partnerInstitutionId,
                            year,
                            month
                    ));

            // Issued or paid invoices must not be modified
            if (invoice.getStatus() != InvoiceStatus.DRAFT) {
                continue;
            }

            for (UsageCharge charge : entry.getValue()) {

                // Prevent duplicate invoice items
                if (invoiceItemRepository.existsByUsageChargeId(
                        charge.getId())) {
                    continue;
                }

                BigDecimal amount = charge.getTotalCharge() != null
                        ? charge.getTotalCharge()
                        : BigDecimal.ZERO;

                InvoiceItem item = InvoiceItem.builder()
                        .invoice(invoice)
                        .usageCharge(charge)
                        .description(
                                "Equipment usage: "
                                        + charge.getEquipment().getName()
                                        + " (Booking #"
                                        + charge.getBooking().getId()
                                        + ")"
                        )
                        .usedMinutes(charge.getUsedMinutes())
                        .hourlyRate(charge.getHourlyRateSnapshot())
                        .amount(amount)
                        .build();

                invoice.getItems().add(item);
            }

            // Calculate invoice subtotal and total
            BigDecimal subtotal = invoice.getItems().stream()
                    .map(InvoiceItem::getAmount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            invoice.setSubtotal(subtotal);
            invoice.setTotalAmount(subtotal);

            generatedInvoices.add(invoiceRepository.save(invoice));
        }

        return generatedInvoices;
    }

    // Create a new draft invoice
    private Invoice createDraftInvoice(
            Long ownerInstitutionId,
            Long partnerInstitutionId,
            int year,
            int month) {

        YearMonth period = YearMonth.of(year, month);

        String invoiceNumber = String.format(
                "INV-%d-%d-%s",
                ownerInstitutionId,
                partnerInstitutionId,
                period.format(DateTimeFormatter.ofPattern("yyyyMM"))
        );

        LocalDate invoiceDate = LocalDate.now(IST);
        LocalDate dueDate = period.plusMonths(1).atDay(15);

        return Invoice.builder()
                .invoiceNumber(invoiceNumber)
                .ownerInstitutionId(ownerInstitutionId)
                .partnerInstitutionId(partnerInstitutionId)
                .billingYear(year)
                .billingMonth(month)
                .subtotal(BigDecimal.ZERO)
                .totalAmount(BigDecimal.ZERO)
                .status(InvoiceStatus.DRAFT)
                .invoiceDate(invoiceDate)
                .dueDate(dueDate)
                .build();
    }

    // Get partner institution ID
    private Long getPartnerInstitutionId(UsageCharge charge) {

        if (charge.getUser().getInstitutionId() != null) {
            return charge.getUser().getInstitutionId();
        }

        return charge.getUser().getCollegeId();
    }

    // Get invoices issued by an institution
    @Transactional(readOnly = true)
    public List<Invoice> getInvoicesIssuedByInstitution(
            Long institutionId) {

        return invoiceRepository
                .findByOwnerInstitutionIdOrderByCreatedAtDesc(
                        institutionId
                );
    }

    // Get invoices received by an institution
    @Transactional(readOnly = true)
    public List<Invoice> getInvoicesReceivedByInstitution(
            Long institutionId) {

        return invoiceRepository
                .findByPartnerInstitutionIdOrderByCreatedAtDesc(
                        institutionId
                );
    }

    // Get invoice by ID
    @Transactional(readOnly = true)
    public Invoice getInvoiceById(Long invoiceId) {

        return invoiceRepository.findById(invoiceId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Invoice not found with ID: " + invoiceId
                        ));
    }

    // Issue a draft invoice
    @Transactional
    public Invoice issueInvoice(Long invoiceId) {

        Invoice invoice = getInvoiceById(invoiceId);

        if (invoice.getStatus() != InvoiceStatus.DRAFT) {
            throw new IllegalStateException(
                    "Only draft invoices can be issued");
        }

        invoice.setStatus(InvoiceStatus.ISSUED);

        return invoiceRepository.save(invoice);
    }

    // Mark an invoice as paid
    @Transactional
    public Invoice markInvoiceAsPaid(Long invoiceId) {

        Invoice invoice = getInvoiceById(invoiceId);

        if (invoice.getStatus() != InvoiceStatus.ISSUED &&
                invoice.getStatus() != InvoiceStatus.OVERDUE) {

            throw new IllegalStateException(
                    "Only issued or overdue invoices can be marked as paid");
        }

        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setPaidAt(Instant.now());

        return invoiceRepository.save(invoice);
    }

    // Cancel a draft invoice
    @Transactional
    public Invoice cancelInvoice(Long invoiceId) {

        Invoice invoice = getInvoiceById(invoiceId);

        if (invoice.getStatus() != InvoiceStatus.DRAFT) {
            throw new IllegalStateException(
                    "Only draft invoices can be cancelled");
        }

        invoice.setStatus(InvoiceStatus.CANCELLED);

        return invoiceRepository.save(invoice);
    }
}
