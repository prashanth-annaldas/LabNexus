
package com.campus.lab_resource_platform.billing.service;

import com.campus.lab_resource_platform.billing.dto.FinancialSummaryResponse;
import com.campus.lab_resource_platform.billing.dto.InvoiceGenerationRequest;
import com.campus.lab_resource_platform.billing.dto.InvoiceResponse;
import com.campus.lab_resource_platform.billing.entity.*;
import com.campus.lab_resource_platform.billing.repository.*;
import com.campus.lab_resource_platform.common.exception.ForbiddenException;
import com.campus.lab_resource_platform.user.entity.User;
import com.campus.lab_resource_platform.user.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private InvoiceItemRepository invoiceItemRepository;

    @Mock
    private InvoiceNumberCounterRepository counterRepository;

    @Mock
    private UsageChargeRepository chargeRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private InvoiceService invoiceService;

    private User admin;

    @BeforeEach
    void setUp() {
        admin = new User();
        admin.setId(1L);
        admin.setEmail("admin@institution.edu");
        admin.setRole(User.Role.INSTITUTION_ADMINISTRATOR);
        admin.setInstitutionId(10L);

        ReflectionTestUtils.setField(
                invoiceService, "taxPercentage", new BigDecimal("18.00"));
        ReflectionTestUtils.setField(
                invoiceService, "invoiceDueDays", 30);
    }

    @Test
    void generateDraftInvoices_CreatesInternalDepartmentInvoice() {
        Instant start = Instant.parse("2026-10-01T00:00:00Z");
        Instant end = Instant.parse("2026-10-31T23:59:59Z");

        User researcher = new User();
        researcher.setId(2L);
        researcher.setInstitutionId(10L);
        researcher.setDepartmentId(5L);

        UsageCharge charge = UsageCharge.builder()
                .id(100L)
                .departmentId(5L)
                .chargeType(ChargeType.INTERNAL)
                .invoiceStatus(InvoiceChargeStatus.PENDING)
                .totalCharge(new BigDecimal("1000.00"))
                .createdAt(start)
                .build();

        InvoiceGenerationRequest request = InvoiceGenerationRequest.builder()
                .invoiceType(InvoiceType.INTERNAL_CHARGEBACK)
                .periodStart(start)
                .periodEnd(end)
                .build();

        when(userRepository.findByEmail(admin.getEmail()))
                .thenReturn(Optional.of(admin));

        when(chargeRepository.findEligibleChargesForInvoice(
                eq(10L),
                eq(ChargeType.INTERNAL),
                eq(InvoiceChargeStatus.PENDING),
                eq(start),
                eq(end)))
                .thenReturn(List.of(charge));

        when(counterRepository.getNextNumber(anyInt()))
                .thenReturn(1L);

        when(invoiceRepository.save(any(Invoice.class)))
                .thenAnswer(invocation -> {
                    Invoice invoice = invocation.getArgument(0);
                    invoice.setId(50L);
                    return invoice;
                });

        when(invoiceItemRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(chargeRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<InvoiceResponse> responses =
                invoiceService.generateDraftInvoices(
                        request, admin.getEmail());

        assertEquals(1, responses.size());

        InvoiceResponse response = responses.get(0);

        assertEquals("INV-" + java.time.Year.now().getValue() + "-000001",
                response.getInvoiceNumber());
        assertEquals(InvoiceType.INTERNAL_CHARGEBACK,
                response.getInvoiceType());
        assertEquals(InvoiceStatus.DRAFT, response.getStatus());
        assertEquals(5L, response.getBilledDepartmentId());

        assertEquals(new BigDecimal("1000.00"), response.getSubtotal());
        assertEquals(new BigDecimal("18.00"), response.getTaxPercentage());
        assertEquals(new BigDecimal("180.00"), response.getTaxAmount());
        assertEquals(new BigDecimal("1180.00"), response.getTotal());

        assertEquals(
                InvoiceChargeStatus.DRAFTED,
                charge.getInvoiceStatus());

        verify(invoiceItemRepository).saveAll(argThat(items ->
                ((List<?>) items).size() == 1));
        verify(chargeRepository).saveAll(anyList());
    }

    @Test
    void generateDraftInvoices_RejectsNonAdministrator() {
        User researcher = new User();
        researcher.setEmail("researcher@institution.edu");
        researcher.setRole(User.Role.RESEARCHER_STUDENT);
        researcher.setInstitutionId(10L);

        when(userRepository.findByEmail(researcher.getEmail()))
                .thenReturn(Optional.of(researcher));

        InvoiceGenerationRequest request = InvoiceGenerationRequest.builder()
                .invoiceType(InvoiceType.INTERNAL_CHARGEBACK)
                .periodStart(Instant.parse("2026-10-01T00:00:00Z"))
                .periodEnd(Instant.parse("2026-10-31T23:59:59Z"))
                .build();

        assertThrows(
                com.campus.lab_resource_platform.common.exception.ForbiddenException.class,
                () -> invoiceService.generateDraftInvoices(
                        request, researcher.getEmail()));

        verify(chargeRepository, never())
                .findEligibleChargesForInvoice(
                        anyLong(), any(), any(), any(), any());
    }

    @Test
    void generateDraftInvoices_RejectsInvalidPeriod() {
        when(userRepository.findByEmail(admin.getEmail()))
                .thenReturn(Optional.of(admin));

        InvoiceGenerationRequest request = InvoiceGenerationRequest.builder()
                .invoiceType(InvoiceType.INTERNAL_CHARGEBACK)
                .periodStart(Instant.parse("2026-11-30T00:00:00Z"))
                .periodEnd(Instant.parse("2026-10-01T00:00:00Z"))
                .build();

        assertThrows(
                IllegalArgumentException.class,
                () -> invoiceService.generateDraftInvoices(
                        request, admin.getEmail()));

        verify(chargeRepository, never())
                .findEligibleChargesForInvoice(
                        anyLong(), any(), any(), any(), any());
    }


    @Test
    void issueInvoice_UpdatesInvoiceAndChargeStatus() {
        Invoice invoice = Invoice.builder()
                .id(50L)
                .invoiceNumber("INV-2026-000001")
                .invoiceType(InvoiceType.INTERNAL_CHARGEBACK)
                .issuerInstitutionId(10L)
                .subtotal(new BigDecimal("1000.00"))
                .taxPercentage(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .total(new BigDecimal("1000.00"))
                .status(InvoiceStatus.DRAFT)
                .createdBy(1L)
                .build();

        UsageCharge charge = UsageCharge.builder()
                .id(100L)
                .invoiceStatus(InvoiceChargeStatus.DRAFTED)
                .totalCharge(new BigDecimal("1000.00"))
                .build();

        InvoiceItem item = InvoiceItem.builder()
                .invoice(invoice)
                .usageCharge(charge)
                .amount(new BigDecimal("1000.00"))
                .build();

        when(userRepository.findByEmail(admin.getEmail()))
                .thenReturn(Optional.of(admin));
        when(invoiceRepository.findByIdForUpdate(50L))
                .thenReturn(Optional.of(invoice));
        when(invoiceItemRepository.findByInvoiceId(50L))
                .thenReturn(List.of(item));
        when(invoiceRepository.save(any(Invoice.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(chargeRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        InvoiceResponse response =
                invoiceService.issueInvoice(50L, admin.getEmail());

        assertEquals(InvoiceStatus.ISSUED, response.getStatus());
        assertNotNull(response.getIssuedAt());
        assertEquals(
                InvoiceChargeStatus.INVOICED,
                charge.getInvoiceStatus());

        verify(chargeRepository).saveAll(anyList());
    }

    @Test
    void issueInvoice_RejectsInvoiceWithoutItems() {
        Invoice invoice = Invoice.builder()
                .id(51L)
                .invoiceNumber("INV-2026-000002")
                .invoiceType(InvoiceType.INTERNAL_CHARGEBACK)
                .issuerInstitutionId(10L)
                .subtotal(BigDecimal.ZERO)
                .taxPercentage(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .total(BigDecimal.ZERO)
                .status(InvoiceStatus.DRAFT)
                .createdBy(1L)
                .build();

        when(userRepository.findByEmail(admin.getEmail()))
                .thenReturn(Optional.of(admin));
        when(invoiceRepository.findByIdForUpdate(51L))
                .thenReturn(Optional.of(invoice));
        when(invoiceItemRepository.findByInvoiceId(51L))
                .thenReturn(List.of());

        assertThrows(
                IllegalStateException.class,
                () -> invoiceService.issueInvoice(51L, admin.getEmail()));

        verify(invoiceRepository, never()).save(any(Invoice.class));
    }


    @Test
    void markInvoiceAsPaid_UpdatesInvoiceAndChargeStatus() {
        User recipientAdmin = new User();
        recipientAdmin.setId(5L);
        recipientAdmin.setEmail("recipient@institution.edu");
        recipientAdmin.setRole(User.Role.INSTITUTION_ADMINISTRATOR);
        recipientAdmin.setInstitutionId(20L);
        Invoice invoice = Invoice.builder()
                .id(60L)
                .invoiceNumber("INV-2026-000003")
                .invoiceType(InvoiceType.EXTERNAL)
                .issuerInstitutionId(10L)
                .billedInstitutionId(20L)
                .subtotal(new BigDecimal("1000.00"))
                .taxPercentage(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .total(new BigDecimal("1000.00"))
                .status(InvoiceStatus.ISSUED)
                .createdBy(1L)
                .build();

        UsageCharge charge = UsageCharge.builder()
                .id(101L)
                .invoiceStatus(InvoiceChargeStatus.INVOICED)
                .totalCharge(new BigDecimal("1000.00"))
                .build();

        InvoiceItem item = InvoiceItem.builder()
                .invoice(invoice)
                .usageCharge(charge)
                .amount(new BigDecimal("1000.00"))
                .build();

        when(userRepository.findByEmail(recipientAdmin.getEmail()))
                .thenReturn(Optional.of(recipientAdmin));
        when(invoiceRepository.findByIdForUpdate(60L))
                .thenReturn(Optional.of(invoice));
        when(invoiceItemRepository.findByInvoiceId(60L))
                .thenReturn(List.of(item));
        when(invoiceRepository.save(any(Invoice.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(chargeRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        InvoiceResponse response =
                invoiceService.markInvoiceAsPaid(60L, recipientAdmin.getEmail());

        assertEquals(InvoiceStatus.PAID, response.getStatus());
        assertNotNull(response.getPaidAt());
        assertEquals(
                InvoiceChargeStatus.PAID,
                charge.getInvoiceStatus());
    }

    @Test
    void cancelDraftInvoice_ReleasesChargesForRegeneration() {
        Invoice invoice = Invoice.builder()
                .id(70L)
                .invoiceNumber("INV-2026-000004")
                .invoiceType(InvoiceType.INTERNAL_CHARGEBACK)
                .issuerInstitutionId(10L)
                .subtotal(new BigDecimal("500.00"))
                .taxPercentage(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .total(new BigDecimal("500.00"))
                .status(InvoiceStatus.DRAFT)
                .createdBy(1L)
                .build();

        UsageCharge charge = UsageCharge.builder()
                .id(102L)
                .invoiceStatus(InvoiceChargeStatus.DRAFTED)
                .totalCharge(new BigDecimal("500.00"))
                .build();

        InvoiceItem item = InvoiceItem.builder()
                .invoice(invoice)
                .usageCharge(charge)
                .amount(new BigDecimal("500.00"))
                .build();

        when(userRepository.findByEmail(admin.getEmail()))
                .thenReturn(Optional.of(admin));
        when(invoiceRepository.findByIdForUpdate(70L))
                .thenReturn(Optional.of(invoice));
        when(invoiceItemRepository.findByInvoiceId(70L))
                .thenReturn(List.of(item));
        when(invoiceRepository.save(any(Invoice.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(chargeRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        InvoiceResponse response =
                invoiceService.cancelInvoice(70L, admin.getEmail());

        assertEquals(InvoiceStatus.CANCELLED, response.getStatus());
        assertNotNull(response.getCancelledAt());
        assertEquals(
                InvoiceChargeStatus.PENDING,
                charge.getInvoiceStatus());

        verify(invoiceItemRepository).deleteAll(List.of(item));
    }


    @Test
    void getFinancialSummary_IncludesDepartmentChargebacksAndExternalInvoices() {
        Instant start = Instant.parse("2026-10-01T00:00:00Z");
        Instant end = Instant.parse("2026-10-31T23:59:59Z");

        Invoice departmentInvoice = Invoice.builder()
                .id(80L)
                .invoiceNumber("INV-2026-000005")
                .invoiceType(InvoiceType.INTERNAL_CHARGEBACK)
                .issuerInstitutionId(20L)
                .billedDepartmentId(5L)
                .subtotal(new BigDecimal("1000.00"))
                .taxPercentage(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .total(new BigDecimal("1000.00"))
                .dueDate(java.time.LocalDate.now().minusDays(5))
                .status(InvoiceStatus.ISSUED)
                .periodStart(start)
                .periodEnd(end)
                .build();

        Invoice externalInvoice = Invoice.builder()
                .id(81L)
                .invoiceNumber("INV-2026-000006")
                .invoiceType(InvoiceType.EXTERNAL)
                .issuerInstitutionId(20L)
                .billedInstitutionId(10L)
                .subtotal(new BigDecimal("500.00"))
                .taxPercentage(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .total(new BigDecimal("500.00"))
                .dueDate(java.time.LocalDate.now().plusDays(10))
                .status(InvoiceStatus.PAID)
                .periodStart(start)
                .periodEnd(end)
                .build();

        when(userRepository.findByEmail(admin.getEmail()))
                .thenReturn(Optional.of(admin));

        when(invoiceRepository.findIssuedInvoicesForFinancialSummary(
                eq(10L), eq(start), eq(end), anyList()))
                .thenReturn(List.of());

        when(invoiceRepository.findReceivedInvoicesForFinancialSummary(
                eq(10L), eq(start), eq(end), anyList()))
                .thenReturn(List.of(departmentInvoice, externalInvoice));

        when(chargeRepository.sumPendingUninvoicedCharges(
                eq(10L),
                eq(InvoiceChargeStatus.PENDING),
                anyList(),
                eq(start),
                eq(end)))
                .thenReturn(new BigDecimal("250.00"));

        FinancialSummaryResponse response =
                invoiceService.getFinancialSummary(
                        start, end, admin.getEmail());

        assertEquals(
                new BigDecimal("1500.00"),
                response.getTotalReceivedAmount());

        assertEquals(
                new BigDecimal("500.00"),
                response.getPaidReceivedAmount());

        assertEquals(
                new BigDecimal("1000.00"),
                response.getOutstandingReceivedAmount());

        assertEquals(
                new BigDecimal("1000.00"),
                response.getOverdueReceivedAmount());

        assertEquals(
                new BigDecimal("250.00"),
                response.getPendingUninvoicedCharges());
    }


@Test
void markInvoiceAsPaid_AllowsDepartmentHeadForOwnDepartment() {
    User departmentHead = new User();
    departmentHead.setId(3L);
    departmentHead.setEmail("head@institution.edu");
    departmentHead.setRole(User.Role.DEPARTMENT_HEAD);
    departmentHead.setInstitutionId(10L);
    departmentHead.setDepartmentId(5L);

    Invoice invoice = Invoice.builder()
            .id(90L)
            .invoiceNumber("INV-2026-000007")
            .invoiceType(InvoiceType.INTERNAL_CHARGEBACK)
            .issuerInstitutionId(20L)
            .billedDepartmentId(5L)
            .subtotal(new BigDecimal("1000.00"))
            .taxPercentage(BigDecimal.ZERO)
            .taxAmount(BigDecimal.ZERO)
            .total(new BigDecimal("1000.00"))
            .status(InvoiceStatus.ISSUED)
            .build();

    UsageCharge charge = UsageCharge.builder()
            .id(110L)
            .invoiceStatus(InvoiceChargeStatus.INVOICED)
            .totalCharge(new BigDecimal("1000.00"))
            .build();

    InvoiceItem item = InvoiceItem.builder()
            .invoice(invoice)
            .usageCharge(charge)
            .amount(new BigDecimal("1000.00"))
            .build();

    when(userRepository.findByEmail(departmentHead.getEmail()))
            .thenReturn(Optional.of(departmentHead));
    when(invoiceRepository.findByIdForUpdate(90L))
            .thenReturn(Optional.of(invoice));
    when(invoiceItemRepository.findByInvoiceId(90L))
            .thenReturn(List.of(item));
    when(invoiceRepository.save(any(Invoice.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));
    when(chargeRepository.saveAll(anyList()))
            .thenAnswer(invocation -> invocation.getArgument(0));

    InvoiceResponse response =
            invoiceService.markInvoiceAsPaid(
                    90L, departmentHead.getEmail());

    assertEquals(InvoiceStatus.PAID, response.getStatus());
    assertEquals(InvoiceChargeStatus.PAID, charge.getInvoiceStatus());
}

@Test
void markInvoiceAsPaid_RejectsDepartmentHeadForAnotherDepartment() {
    User departmentHead = new User();
    departmentHead.setId(4L);
    departmentHead.setEmail("otherhead@institution.edu");
    departmentHead.setRole(User.Role.DEPARTMENT_HEAD);
    departmentHead.setInstitutionId(10L);
    departmentHead.setDepartmentId(6L);

    Invoice invoice = Invoice.builder()
            .id(91L)
            .invoiceNumber("INV-2026-000008")
            .invoiceType(InvoiceType.INTERNAL_CHARGEBACK)
            .issuerInstitutionId(20L)
            .billedDepartmentId(5L)
            .subtotal(new BigDecimal("1000.00"))
            .taxPercentage(BigDecimal.ZERO)
            .taxAmount(BigDecimal.ZERO)
            .total(new BigDecimal("1000.00"))
            .status(InvoiceStatus.ISSUED)
            .build();

    when(userRepository.findByEmail(departmentHead.getEmail()))
            .thenReturn(Optional.of(departmentHead));
    when(invoiceRepository.findByIdForUpdate(91L))
            .thenReturn(Optional.of(invoice));

    assertThrows(
            com.campus.lab_resource_platform.common.exception.ForbiddenException.class,
            () -> invoiceService.markInvoiceAsPaid(
                    91L, departmentHead.getEmail()));

    verify(invoiceRepository, never()).save(any(Invoice.class));
    verify(chargeRepository, never()).saveAll(anyList());
}


@Test
void markInvoiceAsPaid_RejectsIssuerAdministrator() {
    Invoice invoice = new Invoice();
    invoice.setId(60L);
    invoice.setIssuerInstitutionId(10L);
    invoice.setBilledInstitutionId(20L);
    invoice.setStatus(InvoiceStatus.ISSUED);

    when(userRepository.findByEmail(admin.getEmail()))
            .thenReturn(Optional.of(admin));
    when(invoiceRepository.findByIdForUpdate(60L))
            .thenReturn(Optional.of(invoice));

    assertThrows(
            ForbiddenException.class,
            () -> invoiceService.markInvoiceAsPaid(
                    60L, admin.getEmail())
    );

    verify(invoiceRepository, never()).save(any(Invoice.class));
    verify(chargeRepository, never()).saveAll(anyList());
}

}
