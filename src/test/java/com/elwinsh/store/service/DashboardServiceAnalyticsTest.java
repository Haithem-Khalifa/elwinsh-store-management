package com.elwinsh.store.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.elwinsh.store.dto.DashboardSummaryDto;
import com.elwinsh.store.entity.*;
import com.elwinsh.store.entity.enums.PaymentMethod;
import com.elwinsh.store.entity.enums.RepairStatus;
import com.elwinsh.store.repository.*;
import com.elwinsh.store.security.CustomUserDetails;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Pure unit tests for DashboardService analytics, branch-scoping, and CSV exports.
 *
 * <p>WHY `@ExtendWith(MockitoExtension.class)` INSTEAD OF `@SpringBootTest`: Mockito injects
 * lightweight mock repositories directly into `DashboardService` without starting Tomcat,
 * Hibernate, or MariaDB — so the entire suite runs in milliseconds and tests business math in
 * complete isolation.
 */
@ExtendWith(MockitoExtension.class)
class DashboardServiceAnalyticsTest {

    @Mock private BranchRepository branchRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private ProductRepository productRepository;
    @Mock private BranchInventoryRepository inventoryRepository;
    @Mock private SaleRepository saleRepository;
    @Mock private RepairTicketRepository repairTicketRepository;
    @Mock private UserRepository userRepository;
    @Mock private StoreSettingRepository settingRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private DashboardService dashboardService;

    @BeforeEach
    void setUp() {
        dashboardService =
                new DashboardService(
                        branchRepository,
                        categoryRepository,
                        productRepository,
                        inventoryRepository,
                        saleRepository,
                        repairTicketRepository,
                        userRepository,
                        settingRepository,
                        passwordEncoder);
    }

    @Test
    @DisplayName(
            "MANAGER branch scope ignores tampered ?branchId query params and stays locked to own"
                + " branch")
    void resolveBranchScope_locksManagerToOwnBranch() {
        CustomUserDetails manager = mock(CustomUserDetails.class);
        when(manager.getBranchId()).thenReturn(1L);

        // Attempt to view Branch 2 as a Branch 1 Manager
        Long resolved = dashboardService.resolveBranchScope(manager, 2L);

        assertEquals(1L, resolved);
        verifyNoInteractions(branchRepository);
    }

    @Test
    @DisplayName(
            "OWNER branch scope supports All Branches (null), valid branch ID, and falls back on"
                + " invalid ID")
    void resolveBranchScope_allowsOwnerMultiBranchFiltering() {
        CustomUserDetails owner = mock(CustomUserDetails.class);
        when(owner.getBranchId()).thenReturn(null);
        when(branchRepository.existsById(2L)).thenReturn(true);
        when(branchRepository.existsById(99L)).thenReturn(false);

        assertNull(dashboardService.resolveBranchScope(owner, null));
        assertEquals(2L, dashboardService.resolveBranchScope(owner, 2L));
        assertNull(dashboardService.resolveBranchScope(owner, 99L));
    }

    @Test
    @DisplayName(
            "getSummary computes exact BigDecimal sales revenue, repair revenue, gross profit, and"
                + " AOV")
    void getSummary_calculatesExactRevenueAndProfit() {
        // Line Item 1: (1500 - 1000) * 2 = 1000.00 profit
        Product phone = mock(Product.class);
        when(phone.getCostPrice()).thenReturn(new BigDecimal("1000.00"));
        SaleItem item1 = mock(SaleItem.class);
        when(item1.getProduct()).thenReturn(phone);
        when(item1.getUnitPrice()).thenReturn(new BigDecimal("1500.00"));
        when(item1.getQuantity()).thenReturn(2);

        // Line Item 2: (350 - 200) * 1 = 150.00 profit
        Product charger = mock(Product.class);
        when(charger.getCostPrice()).thenReturn(new BigDecimal("200.00"));
        SaleItem item2 = mock(SaleItem.class);
        when(item2.getProduct()).thenReturn(charger);
        when(item2.getUnitPrice()).thenReturn(new BigDecimal("350.00"));
        when(item2.getQuantity()).thenReturn(1);

        Sale sale = mock(Sale.class);
        when(sale.getTotalAmount()).thenReturn(new BigDecimal("3819.00"));
        when(sale.getItems()).thenReturn(List.of(item1, item2));

        // Completed Repair: 400.00 service fee (counted as both repair revenue and service margin)
        RepairTicket completedRepair = mock(RepairTicket.class);
        when(completedRepair.getFinalAmount()).thenReturn(new BigDecimal("400.00"));

        when(saleRepository.findSalesWithItemsForAnalytics(eq(1L), any(), any()))
                .thenReturn(List.of(sale));
        when(repairTicketRepository.findCompletedForAnalytics(
                        eq(RepairStatus.COMPLETED), eq(1L), any(), any()))
                .thenReturn(List.of(completedRepair));
        when(repairTicketRepository.countByStatusInAndOptionalBranch(anyList(), eq(1L)))
                .thenReturn(3L);
        when(settingRepository.findById("slow_moving_days"))
                .thenReturn(
                        Optional.of(new StoreSetting("slow_moving_days", "45", "Test threshold")));
        when(inventoryRepository.findLowStockByBranch(1L)).thenReturn(Collections.emptyList());
        when(inventoryRepository.findSlowMovingByBranch(eq(1L), any()))
                .thenReturn(Collections.emptyList());

        DashboardSummaryDto summary = dashboardService.getSummary(1L, "30d");

        assertEquals(new BigDecimal("3819.00"), summary.getSalesRevenue());
        assertEquals(new BigDecimal("400.00"), summary.getRepairRevenue());
        assertEquals(new BigDecimal("4219.00"), summary.getTotalRevenue());
        // 1000.00 + 150.00 retail margin + 400.00 repair service = 1550.00
        assertEquals(new BigDecimal("1550.00"), summary.getEstimatedProfit());
        assertEquals(new BigDecimal("3819.00"), summary.getAverageOrderValue());
        assertEquals(1, summary.getSalesCount());
        assertEquals(1, summary.getCompletedRepairsCount());
        assertEquals(3L, summary.getActiveRepairsCount());
        assertEquals(45, summary.getSlowMovingDaysThreshold());
    }

    @Test
    @DisplayName(
            "getSummary handles zero sales cleanly without ArithmeticException (division by zero)")
    void getSummary_handlesEmptyPeriodSafely() {
        when(saleRepository.findSalesWithItemsForAnalytics(isNull(), any(), any()))
                .thenReturn(Collections.emptyList());
        when(repairTicketRepository.findCompletedForAnalytics(
                        eq(RepairStatus.COMPLETED), isNull(), any(), any()))
                .thenReturn(Collections.emptyList());
        when(repairTicketRepository.countByStatusInAndOptionalBranch(anyList(), isNull()))
                .thenReturn(0L);
        when(settingRepository.findById("slow_moving_days")).thenReturn(Optional.empty());
        when(inventoryRepository.findAllLowStock()).thenReturn(Collections.emptyList());
        when(inventoryRepository.findAllSlowMoving(any())).thenReturn(Collections.emptyList());

        DashboardSummaryDto summary = dashboardService.getSummary(null, "today");

        assertEquals(new BigDecimal("0.00"), summary.getTotalRevenue());
        assertEquals(new BigDecimal("0.00"), summary.getAverageOrderValue());
        assertEquals(30, summary.getSlowMovingDaysThreshold()); // Default fallback
    }

    @Test
    @DisplayName(
            "buildSalesCsv emits UTF-8 BOM, quotes commas, and neutralizes spreadsheet formula"
                + " injection")
    void buildSalesCsv_formatsAndSanitizesCells() {
        Branch branch = mock(Branch.class);
        when(branch.getNameEn()).thenReturn("Branch 1, El Geish");

        User cashier = mock(User.class);
        // Leading '=' simulates a CSV formula-injection payload
        when(cashier.getFullName()).thenReturn("=SUM(A1:A5)");

        Product product = mock(Product.class);
        when(product.getCostPrice()).thenReturn(new BigDecimal("300.00"));
        SaleItem item = mock(SaleItem.class);
        when(item.getProduct()).thenReturn(product);
        when(item.getUnitPrice()).thenReturn(new BigDecimal("500.00"));
        when(item.getQuantity()).thenReturn(1);

        Sale sale = mock(Sale.class);
        when(sale.getInvoiceNumber()).thenReturn("INV-2026-0001");
        when(sale.getSaleDate()).thenReturn(LocalDateTime.of(2026, 12, 2, 10, 30));
        when(sale.getBranch()).thenReturn(branch);
        when(sale.getCashier()).thenReturn(cashier);
        when(sale.getItems()).thenReturn(List.of(item));
        when(sale.getPaymentMethod()).thenReturn(PaymentMethod.CASH);
        when(sale.getSubtotal()).thenReturn(new BigDecimal("500.00"));
        when(sale.getTaxRateApplied()).thenReturn(new BigDecimal("14.00"));
        when(sale.getTaxAmount()).thenReturn(new BigDecimal("70.00"));
        when(sale.getTotalAmount()).thenReturn(new BigDecimal("570.00"));

        when(saleRepository.findSalesWithItemsForAnalytics(eq(1L), any(), any()))
                .thenReturn(List.of(sale));

        String csv = dashboardService.buildSalesCsv(1L, "7d");

        assertTrue(
                csv.startsWith("\uFEFF"),
                "CSV should start with UTF-8 BOM for Arabic compatibility");
        assertTrue(
                csv.contains("\"Branch 1, El Geish\""), "Fields containing commas must be quoted");
        assertTrue(csv.contains("'=SUM(A1:A5)"), "Leading '=' must be prefixed with apostrophe");
        assertTrue(
                csv.contains(",570.00,200.00"),
                "Should include invoice total and exact profit margin");
    }
}
