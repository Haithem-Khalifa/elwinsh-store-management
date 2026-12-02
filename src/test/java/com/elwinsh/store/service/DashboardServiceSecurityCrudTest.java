package com.elwinsh.store.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.elwinsh.store.dto.ProductFormDto;
import com.elwinsh.store.dto.StaffCreateRequest;
import com.elwinsh.store.dto.StoreSettingsFormDto;
import com.elwinsh.store.entity.Branch;
import com.elwinsh.store.entity.BranchInventory;
import com.elwinsh.store.entity.Category;
import com.elwinsh.store.entity.Product;
import com.elwinsh.store.entity.User;
import com.elwinsh.store.entity.enums.Role;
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
import java.util.List;
import java.util.Optional;

/**
 * Unit tests verifying security guardrails and transactional CRUD invariants inside
 * DashboardService: - Branch Managers cannot modify another branch's inventory. - Branch Managers
 * cannot create OWNER/MANAGER accounts or assign staff to another branch. - Staff cannot deactivate
 * their own logged-in session. - Creating a new catalog product automatically creates 0-stock
 * inventory rows for all 3 branches.
 */
@ExtendWith(MockitoExtension.class)
class DashboardServiceSecurityCrudTest {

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
            "updateInventory throws SecurityException when a Manager targets another branch's stock"
                + " row")
    void updateInventory_blocksCrossBranchModification() {
        CustomUserDetails branch1Manager = mock(CustomUserDetails.class);
        when(branch1Manager.getBranchId()).thenReturn(1L);

        Branch branch2 = mock(Branch.class);
        when(branch2.getId()).thenReturn(2L);

        BranchInventory branch2Stock = mock(BranchInventory.class);
        when(branch2Stock.getBranch()).thenReturn(branch2);

        when(inventoryRepository.findByIdWithBranchAndProduct(42L))
                .thenReturn(Optional.of(branch2Stock));

        assertThrows(
                SecurityException.class,
                () -> dashboardService.updateInventory(42L, 25, 5, branch1Manager));

        verify(inventoryRepository, never()).save(any());
    }

    @Test
    @DisplayName(
            "createProduct uppercases SKU and auto-initializes 0-stock BranchInventory rows across"
                + " all 3 branches")
    void createProduct_initializesAllThreeBranchInventories() {
        ProductFormDto form = new ProductFormDto();
        form.setSku("  acc-cable-01 ");
        form.setNameEn("Anker USB-C Cable");
        form.setBrand("Anker");
        form.setCategoryId(2L);
        form.setPrice(new BigDecimal("350"));
        form.setCostPrice(new BigDecimal("210"));
        form.setWarrantyMonths(12);

        Category accessories = mock(Category.class);
        Branch b1 = mock(Branch.class);
        Branch b2 = mock(Branch.class);
        Branch b3 = mock(Branch.class);

        when(productRepository.existsBySku("ACC-CABLe-01".toUpperCase())).thenReturn(false);
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(accessories));
        when(productRepository.saveAndFlush(any(Product.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(branchRepository.findAllByOrderByIdAsc()).thenReturn(List.of(b1, b2, b3));

        Product saved = dashboardService.createProduct(form);

        assertEquals("ACC-CABLE-01", saved.getSku());
        assertEquals(new BigDecimal("350.00"), saved.getPrice());
        assertTrue(saved.isActive());
        // Must create 1 BranchInventory row per branch (3 total)
        verify(inventoryRepository, times(3)).save(any(BranchInventory.class));
    }

    @Test
    @DisplayName(
            "createStaff blocks a Branch Manager from escalating privileges to OWNER or MANAGER")
    void createStaff_preventsManagerPrivilegeEscalation() {
        CustomUserDetails manager = mock(CustomUserDetails.class);
        when(manager.getRole()).thenReturn(Role.MANAGER);

        StaffCreateRequest req = new StaffCreateRequest();
        req.setUsername("fakeowner");
        req.setPassword("secret123");
        req.setFullName("Escalation Attempt");
        req.setRole(Role.OWNER);

        when(userRepository.existsByUsername("fakeowner")).thenReturn(false);

        assertThrows(
                IllegalArgumentException.class, () -> dashboardService.createStaff(req, manager));

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName(
            "createStaff hashes password via BCrypt and locks Manager-created staff to Manager's"
                + " own branch")
    void createStaff_hashesPasswordAndLocksManagerBranch() {
        CustomUserDetails manager = mock(CustomUserDetails.class);
        when(manager.getRole()).thenReturn(Role.MANAGER);
        when(manager.getBranchId()).thenReturn(1L);

        Branch branch1 = mock(Branch.class);

        StaffCreateRequest req = new StaffCreateRequest();
        req.setUsername("  Cashier9 ");
        req.setPassword("pass1234");
        req.setFullName("Ali Mostafa");
        req.setRole(Role.CASHIER);
        req.setBranchId(3L); // Should be ignored for MANAGER

        when(userRepository.existsByUsername("cashier9")).thenReturn(false);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(branch1));
        when(passwordEncoder.encode("pass1234")).thenReturn("$2a$10$bcryptHashExample");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User created = dashboardService.createStaff(req, manager);

        assertEquals("cashier9", created.getUsername());
        assertEquals("$2a$10$bcryptHashExample", created.getPasswordHash());
        assertSame(branch1, created.getBranch());
        assertTrue(created.isActive());
    }

    @Test
    @DisplayName(
            "toggleStaffActive prevents users from deactivating their own currently logged-in"
                + " account")
    void toggleStaffActive_preventsSelfDeactivation() {
        CustomUserDetails currentUser = mock(CustomUserDetails.class);
        when(currentUser.getId()).thenReturn(7L);

        assertThrows(
                IllegalArgumentException.class,
                () -> dashboardService.toggleStaffActive(7L, currentUser));

        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("updateStoreSettings rejects invalid VAT rates outside 0..100%")
    void updateStoreSettings_rejectsOutOfRangeTaxRate() {
        StoreSettingsFormDto form = new StoreSettingsFormDto();
        form.setTaxRate(new BigDecimal("150.00"));
        form.setSlowMovingDays(30);

        assertThrows(
                IllegalArgumentException.class, () -> dashboardService.updateStoreSettings(form));

        verifyNoInteractions(settingRepository);
    }
}
