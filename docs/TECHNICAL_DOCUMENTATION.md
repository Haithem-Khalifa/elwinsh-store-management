# El Winsh Store Management System — Technical & Maintenance Documentation

**Version:** `v1.0.0`  
**Domain:** Multi-Branch Smartphone Retail, POS, Repair Desk & Analytics Suite  
**Locations:** Zefta, El Gharbia, Egypt (Branch 1: El Geish · Branch 2: El Fondoq · Branch 3: El Gomhoria)  
**Stack:** Java 25 (`openjdk`) · Spring Boot · Spring Security · Spring Data JPA (Hibernate) · Thymeleaf · MariaDB · Chart.js v4 · JUnit 5 & Mockito

---

## Table of Contents

1. [System Overview & Architecture](#1-system-overview--architecture)
2. [Project Structure & Package Map](#2-project-structure--package-map)
3. [Database Schema & Entity Relationships](#3-database-schema--entity-relationships)
4. [Security, RBAC & Branch Isolation](#4-security-rbac--branch-isolation)
5. [Core Business Modules & Data Flows](#5-core-business-modules--data-flows)
6. [Bilingual Internationalization (EN / AR + RTL)](#6-bilingual-internationalization-en--ar--rtl)
7. [HTTP Route & API Reference](#7-http-route--api-reference)
8. [Automated Testing Suite](#8-automated-testing-suite)
9. [Maintenance Runbook (How-To Recipes)](#9-maintenance-runbook-how-to-recipes)
10. [Troubleshooting Guide](#10-troubleshooting-guide)

---

## 1. System Overview & Architecture

The **El Winsh Store Management System** is a monolithic, server-side rendered (SSR) Spring Boot web application serving four operational views over a single normalized MariaDB database:

| Portal | Base Path | Audience | Primary Purpose |
| :--- | :--- | :--- | :--- |
| **Public Online Store** | `/`, `/store/**` | Customers & Guests | Bilingual EN/AR product catalog with live 3-branch stock, product details, repair ticket tracker, and serial/phone warranty lookup |
| **POS Terminal** | `/pos`, `/pos/sales`, `/pos/receipt/**` | `CASHIER`, `MANAGER`, `OWNER` | Live branch inventory lookup, interactive cart, dynamic VAT math, IMEI/serial warranty issuance, printable invoices |
| **Repair Desk** | `/pos/repairs/**` | `TECHNICIAN`, `MANAGER`, `OWNER` | Ticket intake, live warranty verification, 5-stage repair status workbench, printable customer claim slips |
| **Management Dashboard** | `/dashboard/**` | `MANAGER`, `OWNER` | KPI analytics, Chart.js revenue & payment visuals, low-stock & slow-moving alerts, inline branch restocking, catalog CRUD, staff management, CSV exports |
| **Owner Control Center** | `/dashboard/owner/**` | `OWNER` only | Cross-branch executive performance comparison and live global `store_settings` management |

### High-Level Request Lifecycle

```text
[ Browser (Firefox / Mobile / POS Terminal) ]
                     │
                     ▼
   ┌───────────────────────────────────────┐
   │      Spring Security FilterChain      │  Authentication (Session + BCrypt),
   │   (SecurityConfig + CSRF + RBAC)      │  Role checks (/pos, /dashboard, /owner)
   └─────────────────┬─────────────────────┘
                     │
                     ▼
   ┌───────────────────────────────────────┐
   │        Spring MVC Dispatcher          │  LocaleChangeInterceptor (?lang=ar|en)
   │     + SessionLocaleResolver (i18n)    │  Routes to @Controller / @ResponseBody
   └─────────────────┬─────────────────────┘
                     │
                     ▼
   ┌───────────────────────────────────────┐
   │           Controller Layer            │  Validates request params, injects
   │  Store / Pos / Repair / Dashboard /   │  @AuthenticationPrincipal CustomUserDetails,
   │  Owner / Auth Controllers             │  passes DTOs to Thymeleaf or JSON/CSV
   └─────────────────┬─────────────────────┘
                     │
                     ▼
   ┌───────────────────────────────────────┐
   │        @Transactional Service         │  Enforces server-side branch isolation,
   │    Store / Pos / Repair / Dashboard   │  BigDecimal math, stock invariants,
   │                                       │  soft deletes, CSV sanitization
   └─────────────────┬─────────────────────┘
                     │
                     ▼
   ┌───────────────────────────────────────┐
   │    Spring Data JPA Repositories       │  Explicit JOIN FETCH queries
   │     (open-in-view = false)            │  (zero N+1 / zero lazy surprises)
   └─────────────────┬─────────────────────┘
                     │
                     ▼
   ┌───────────────────────────────────────┐
   │        MariaDB (InnoDB, utf8mb4)      │  11 normalized relational tables
   └───────────────────────────────────────┘
```

### Core Architectural Decisions

* **`spring.jpa.open-in-view=false`:** Hibernate sessions are strictly closed when a `@Transactional` service method returns. Templates can **never** trigger hidden SQL queries while rendering. Every association read by Thymeleaf must be eagerly loaded via explicit `JOIN FETCH` queries in the repository layer.
* **Exact Decimal Arithmetic (`BigDecimal`):** All prices, costs, VAT rates, profits, and repair fees use `BigDecimal` scaled to 2 decimal places (`RoundingMode.HALF_UP`). Floating-point types (`float`/`double`) are forbidden in financial calculations.
* **Soft Deletes Over Physical `DELETE`:** Discontinuing a product or disabling a staff member toggles `active = false` rather than deleting rows, preserving referential integrity across historical invoices, warranties, and repair records.

---

## 2. Project Structure & Package Map

```text
src/
├── main/
│   ├── java/com/elwinsh/store/
│   │   ├── StoreManagementApplication.java   # Spring Boot entry point
│   │   ├── config/
│   │   │   ├── SecurityConfig.java           # FilterChain, RBAC rules, BCrypt, login/logout
│   │   │   └── WebI18nConfig.java            # SessionLocaleResolver & ?lang= interceptor
│   │   ├── controller/
│   │   │   ├── AuthController.java           # /login, /access-denied
│   │   │   ├── StoreController.java          # /, /store/** (public catalog, track, warranty)
│   │   │   ├── PosController.java            # /pos/** (terminal, checkout API, receipts)
│   │   │   ├── RepairController.java         # /pos/repairs/** (repair desk workbench)
│   │   │   ├── DashboardController.java      # /dashboard/** (KPIs, charts API, CSV, CRUD)
│   │   │   └── OwnerController.java          # /dashboard/owner/settings (OWNER exclusive)
│   │   ├── dto/                              # Form backing objects & API payloads
│   │   │   ├── BranchComparisonDto.java
│   │   │   ├── DashboardChartsDto.java
│   │   │   ├── DashboardSummaryDto.java
│   │   │   ├── ProductFormDto.java
│   │   │   ├── StaffCreateRequest.java
│   │   │   ├── StoreProductDto.java
│   │   │   └── StoreSettingsFormDto.java
│   │   ├── entity/                           # JPA @Entity models + enums/
│   │   │   ├── Branch.java, BranchInventory.java, Category.java, Customer.java,
│   │   │   ├── Product.java, RepairTicket.java, Sale.java, SaleItem.java,
│   │   │   ├── StoreSetting.java, User.java, Warranty.java
│   │   │   └── enums/ (PaymentMethod, RepairStatus, Role, WarrantyStatus)
│   │   ├── repository/                       # Spring Data JpaRepository interfaces
│   │   ├── security/
│   │   │   ├── CustomUserDetails.java        # Authenticated principal (id, role, branchId)
│   │   │   ├── CustomUserDetailsService.java # Loads User by username from MariaDB
│   │   │   └── RoleBasedSuccessHandler.java  # Post-login redirect by Role
│   │   └── service/                          # Transactional business logic
│   │       ├── StoreService.java
│   │       ├── PosService.java
│   │       ├── RepairService.java
│   │       └── DashboardService.java
│   └── resources/
│       ├── application.properties            # Datasource, JPA, Thymeleaf settings
│       ├── messages.properties               # English UI message bundle (default)
│       ├── messages_ar.properties            # Arabic UI message bundle (?lang=ar)
│       ├── static/
│       │   ├── css/ (auth.css, store.css, pos.css, dashboard.css)
│       │   ├── js/  (pos.js, repair.js, dashboard-charts.js)
│       │   └── images/ (logo.jpg, products/*)
│       └── templates/
│           ├── auth/       (login.html, access-denied.html)
│           ├── error/      (404.html, 500.html)
│           ├── fragments/  (store-layout.html, pos-layout.html, dashboard-layout.html)
│           ├── store/      (index.html, product-detail.html, track-repair.html, warranty-check.html)
│           ├── pos/        (index.html, sales.html, receipt.html, repairs.html, repair-detail.html)
│           └── dashboard/  (index.html, inventory.html, products.html, product-form.html, staff.html, owner-settings.html)
└── test/
    └── java/com/elwinsh/store/service/
        ├── DashboardServiceAnalyticsTest.java
        └── DashboardServiceSecurityCrudTest.java
```

---

## 3. Database Schema & Entity Relationships

The MariaDB schema (`elwinsh_store`, charset `utf8mb4_unicode_ci`) consists of **11 tables**.

### Entity-Relationship Overview

```text
  [ categories ] 1 ───< N [ products ] 1 ───< N [ branch_inventory ] N >─── 1 [ branches ]
                               │                                                  │
                               │ 1                                                │ 1
                               ▼ N                                                ▼ N
                         [ sale_items ] N >─── 1 [ sales ] N >─── 1 [ users ] (branch_id NULL for OWNER)
                               │                     │
                               │ 0..1                │ N (optional)
                               ▼                     ▼ 1
                        [ warranties ] N >─── 1 [ customers ] 1 ───< N [ repair_tickets ]
                               │                                              │
                               └──────────────── 0..1 ────────────────────────┘
                                        (optional warranty claim)

  [ store_settings ]  (Standalone key-value table: tax_rate, slow_moving_days, receipt_footer_en/ar)
```

### Table Reference

| Table | Primary Key | Key Columns & Constraints | Business Role |
| :--- | :--- | :--- | :--- |
| `branches` | `id` | `name_en`, `name_ar`, `address_en`, `address_ar`, `phone` | Master registry of the 3 Zefta branches |
| `users` | `id` | `username` (UNIQUE), `password_hash` (BCrypt), `full_name`, `email` (UNIQUE nullable), `role`, `branch_id` (FK nullable), `active` | Staff login & RBAC. `branch_id` is `NULL` exclusively for `OWNER` accounts |
| `categories` | `id` | `name_en` | Shared product taxonomy (Smartphones, Accessories, Audio & Earbuds, Smart Watches, Tablets) |
| `products` | `id` | `sku` (UNIQUE uppercase), `name_en`, `name_ar`, `brand`, `category_id` (FK), `price`, `cost_price`, `warranty_months`, `specs_en`, `specs_ar`, `image_url`, `active` | Master catalog shared across all 3 branches |
| `branch_inventory` | `id` | `branch_id` (FK), `product_id` (FK), UNIQUE(`branch_id`, `product_id`), `quantity`, `reorder_level`, `last_sold_at` | Per-branch live stock levels, low-stock threshold (`quantity <= reorder_level`), and slow-moving tracking |
| `customers` | `id` | `full_name`, `phone` (indexed/lookup key) | Walk-in and returning customer profiles linked to sales, warranties, and repairs |
| `sales` | `id` | `invoice_number` (UNIQUE), `sale_date`, `branch_id` (FK), `cashier_id` (FK), `customer_id` (FK nullable), `payment_method`, `subtotal`, `tax_rate_applied`, `tax_amount`, `total_amount` | Completed POS checkout headers with frozen VAT snapshot |
| `sale_items` | `id` | `sale_id` (FK), `product_id` (FK), `quantity`, `unit_price` | Individual line items with frozen `unit_price` at time of sale |
| `warranties` | `id` | `serial_number` (UNIQUE), `product_id` (FK), `customer_id` (FK), `sale_item_id` (FK), `start_date`, `end_date`, `status` (`ACTIVE`/`EXPIRED`/`VOID`) | Official device warranty certificates checked via `isCurrentlyValid()` |
| `repair_tickets` | `id` | `tracking_code` (UNIQUE), `branch_id` (FK), `customer_id` (FK), `device_model`, `issue_description`, `status`, `warranty_id` (FK nullable), `repair_fee`, `final_amount`, `payment_method`, `created_at`, `updated_at`, `completed_at` | End-to-end repair service tracking & revenue logging |
| `store_settings` | `setting_key` | `setting_value`, `description` | Live editable store configuration read without restarting Spring Boot |

### Historical Snapshot Guarantee

When an `OWNER` updates `products.price` or `store_settings.tax_rate`, past invoices remain accurate because:
1. `sale_items.unit_price` freezes the exact selling price charged on that invoice.
2. `sales.tax_rate_applied` and `sales.tax_amount` freeze the exact VAT percentage active during checkout.

---

## 4. Security, RBAC & Branch Isolation

### Role Permission Matrix

| Capability / Route | Guest | `CASHIER` | `TECHNICIAN` | `MANAGER` | `OWNER` |
| :--- | :---: | :---: | :---: | :---: | :---: |
| Public Store (`/`, `/store/**`) | Yes | Yes | Yes | Yes | Yes |
| POS Terminal & Receipts (`/pos`, `/pos/sales`, `/pos/receipt/**`) | No | Own Branch | Own Branch | Own Branch | All Branches |
| Repair Desk (`/pos/repairs/**`) | No | Own Branch | Own Branch | Own Branch | All Branches |
| Dashboard KPIs, Charts, Inventory & CSV Exports (`/dashboard/**`) | No | 403 | 403 | Own Branch | All / Any Branch |
| Master Product Catalog CRUD (`/dashboard/products/**`) | No | 403 | 403 | Yes | Yes |
| Staff Creation & Activation (`/dashboard/staff/**`) | No | 403 | 403 | Cashier/Tech (Own Branch) | All Roles & Branches |
| Owner Control Center (`/dashboard/owner/**`) | No | 403 | 403 | 403 | Yes |

### Defense-in-Depth Mechanisms

1. **URL Authorization (`SecurityConfig`):** Specific matchers are registered **before** broad matchers (e.g., `/dashboard/owner/**` requires `ROLE_OWNER` before `/dashboard/**` permits `MANAGER` and `OWNER`). Unauthorized authenticated requests forward to `/access-denied` (HTTP 403).
2. **Post-Login Routing (`RoleBasedSuccessHandler`):**
   * `OWNER` & `MANAGER` → `/dashboard`
   * `CASHIER` → `/pos`
   * `TECHNICIAN` → `/pos/repairs`
3. **Instant Account Disabling:** `CustomUserDetails.isEnabled()` delegates directly to `user.isActive()`. Toggling a staff member to inactive immediately blocks future logins without deleting audit history.
4. **Server-Side Branch Isolation:** UI dropdowns are never trusted as a security boundary. Every branch-scoped service method passes `CustomUserDetails` into `DashboardService.resolveBranchScope(currentUser, requestedBranchId)`:
   * If `currentUser.getBranchId() != null`, the server **always** returns the user's assigned branch ID and ignores any tampered `?branchId=` parameter.
   * Mutating operations (`updateInventory`, `toggleStaffActive`) explicitly verify ownership and throw `SecurityException` (redirected to `/access-denied`) on cross-branch attempts.
   * `createStaff` blocks `MANAGER` accounts from creating `OWNER` or `MANAGER` users (preventing privilege escalation).
   * `toggleStaffActive` forbids any user from deactivating their own currently logged-in session.
5. **CSRF Protection:** Enabled globally. Every state-changing action (logout, stock updates, product create/edit/toggle, staff create/toggle, global settings, repair updates) uses `POST` forms with Thymeleaf `th:action` (automatically injecting `_csrf`) or sends the CSRF header on AJAX `fetch()` requests in POS checkout.

---

## 5. Core Business Modules & Data Flows

### 5.1 Public Storefront (`StoreController` & `StoreService`)
* Loads active products (`products.active = true`) paired with per-branch stock maps wrapped in `StoreProductDto`.
* Supports composable URL query filters (`categoryId`, `q`, `branchId`, `availability`, `sort`) so filtered catalog views are bookmarkable and survive category tab switches.
* Public self-service endpoints:
  * **Track Repair (`/store/track-repair?code=...`):** Maps the `RepairStatus` enum to a 5-stage visual progress bar (`RECEIVED` → `DIAGNOSING` → `IN_REPAIR` → `READY_FOR_PICKUP` → `COMPLETED`, with dedicated `CANCELLED` notice).
  * **Warranty Check (`/store/warranty?type=serial|phone&query=...`):** Evaluates `Warranty.isCurrentlyValid()` (`status == ACTIVE` and `!LocalDate.now().isAfter(endDate)`).

### 5.2 POS Checkout Flow (`PosController` & `PosService`)
1. Cashier searches in-stock branch products via `pos.js` and builds a cart.
2. For any product with `warrantyMonths > 0`, the UI requires one unique serial/IMEI input per unit quantity.
3. On checkout (`POST`), `PosService` executes a single `@Transactional` unit of work:
   * Verifies branch authorization and checks sufficient stock in `branch_inventory` (rolls back entire transaction if insufficient).
   * Reads live `tax_rate` from `store_settings`.
   * Decrements `branch_inventory.quantity` and stamps `branch_inventory.last_sold_at = LocalDateTime.now()`.
   * Saves `Sale` and `SaleItem` rows with frozen prices and tax values.
   * Generates `Warranty` records (`startDate = today`, `endDate = today.plusMonths(warrantyMonths)`) linked to the customer and serial numbers.
4. Redirects to `/pos/receipt/{invoiceNumber}` with print-optimized CSS (`@media print`) and bilingual footer text pulled from `store_settings`.

### 5.3 Repair Desk Workflow (`RepairController` & `RepairService`)
* **Intake:** Assigns a unique tracking code, links the customer and branch, and optionally verifies an El Winsh warranty serial number in real time via AJAX.
* **Warranty Fee Override:** When a valid warranty is attached with full coverage enabled, `finalAmount` is automatically zeroed while preserving the recorded `repairFee` for internal tracking.
* **Lifecycle Updates:** Technicians advance tickets through `RECEIVED` → `DIAGNOSING` → `IN_REPAIR` → `READY_FOR_PICKUP` → `COMPLETED` (stamping `completedAt` on completion so Dashboard repair revenue includes it in the exact completion date window).

### 5.4 Management Dashboard, Charts & CSV Exports (`DashboardController` & `DashboardService`)

* **KPI Formulas (`getSummary`):**
  * $\text{Total Revenue} = \text{POS Sales Revenue} + \text{Completed Repair Revenue}$
  * $\text{Estimated Gross Profit} = \sum (\text{item.unitPrice} - \text{product.costPrice}) \times \text{item.quantity} + \text{Completed Repair Revenue}$
  * $\text{Average Order Value (AOV)} = \frac{\text{POS Sales Revenue}}{\text{Sales Count}}$ (returns `0.00` safely when `sales.isEmpty()`).
* **Product Catalog Initialization (`createProduct`):** Uppercases and validates SKU uniqueness, saves the `Product`, and immediately initializes **3 zero-stock `BranchInventory` rows** (`quantity = 0`, `reorderLevel = 5`) — one per branch — so every branch manager can restock the product immediately.
* **Chart.js Pipeline:**
  * `dashboard/index.html` embeds `data-branch-id` and `data-period` on `<main id="dashboardChartConfig">`.
  * `dashboard-charts.js` fetches `GET /dashboard/api/charts?period=...&branchId=...` (`DashboardChartsDto`).
  * `DashboardService.getChartData` uses a `TreeMap<LocalDate, BigDecimal>` pre-seeded with continuous calendar dates for `today`, `7d`, and `30d` so days with zero sales still plot smoothly on the stacked bar chart, alongside an `EnumMap<PaymentMethod, BigDecimal>` for the payment doughnut chart.
* **CSV Report Exports (`/dashboard/export/sales` & `/dashboard/export/inventory`):**
  * Prepends a **UTF-8 BOM (`\uFEFF`)** so Microsoft Excel and LibreOffice Calc decode Arabic characters cleanly.
  * Applies **RFC-4180 quoting** for commas, quotes, and newlines.
  * Applies **formula-injection sanitization** (`escapeCsv`), prefixing any cell starting with `=`, `+`, `-`, or `@` with a leading apostrophe (`'`).

### 5.5 Custom Error Handling
* Spring Boot's `BasicErrorController` automatically serves `templates/error/404.html` (Not Found) and `templates/error/500.html` (Internal Server Error), styled with `css/auth.css`. Internal stack traces remain confined to server logs instead of exposing class or SQL details to end users.

---

## 6. Bilingual Internationalization (EN / AR + RTL)

Configured in `WebI18nConfig.java`:
1. **`SessionLocaleResolver`** defaults to `Locale.ENGLISH` and stores the visitor's language choice in their HTTP session.
2. **`LocaleChangeInterceptor`** watches every request for `?lang=ar` or `?lang=en`.
3. **HTML Directionality:** Storefront templates set:
   ```html
   <html th:lang="${#locale.language}"
         th:dir="${#locale.language == 'ar' ? 'rtl' : 'ltr'}">
   ```
   `store.css` includes `html[dir="rtl"]` overrides for Arabic font stack (`Cairo`, `Noto Sans Arabic`) and mirrored borders.
4. **Two-Layer Content Translation:**
   * **Static UI Copy:** Resolved via `#{key}` from `messages.properties` (EN) and `messages_ar.properties` (AR), including parameterized messages like `store.results.showing=عرض {0} منتج`.
   * **Dynamic Database Fields:** Entities store Arabic fields (`nameAr`, `specsAr`, `addressAr`). Templates select the Arabic column when `#locale.language == 'ar'` and fall back automatically to English if blank.
   * **Dynamic Category & Brand Keys:** Resolved via `#messages.msgOrNull('cat.' + normalizedKey) ?: cat.nameEn` and `#messages.msgOrNull('brand.' + normalizedKey) ?: dto.product.brand`, guaranteeing newly added catalog entries never throw missing-message errors.

---

## 7. HTTP Route & API Reference

| Method | Path | Controller | Response | Allowed Roles |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/`, `/store` | `StoreController` | HTML (`store/index`) | Public |
| `GET` | `/store/products/{id}` | `StoreController` | HTML (`store/product-detail`) | Public |
| `GET` | `/store/track-repair` | `StoreController` | HTML (`store/track-repair`) | Public |
| `GET` | `/store/warranty` | `StoreController` | HTML (`store/warranty-check`) | Public |
| `GET` | `/login`, `/access-denied` | `AuthController` | HTML (`auth/*`) | Public / Authenticated |
| `POST` | `/logout` | Spring Security | Redirect `/login?logout` | Authenticated |
| `GET` | `/pos` | `PosController` | HTML (`pos/index`) | `CASHIER`, `TECHNICIAN`, `MANAGER`, `OWNER` |
| `GET` | `/pos/sales` | `PosController` | HTML (`pos/sales`) | Staff |
| `GET` | `/pos/receipt/{invoiceNumber}` | `PosController` | HTML (`pos/receipt`) | Staff |
| `GET` | `/pos/repairs/**` | `RepairController` | HTML (`pos/repairs*`) | Staff |
| `GET` | `/dashboard` | `DashboardController` | HTML (`dashboard/index`) | `MANAGER`, `OWNER` |
| `GET` | `/dashboard/api/charts` | `DashboardController` | JSON (`DashboardChartsDto`) | `MANAGER`, `OWNER` |
| `GET` | `/dashboard/export/sales` | `DashboardController` | `text/csv` attachment | `MANAGER`, `OWNER` |
| `GET` | `/dashboard/export/inventory` | `DashboardController` | `text/csv` attachment | `MANAGER`, `OWNER` |
| `GET` | `/dashboard/inventory` | `DashboardController` | HTML (`dashboard/inventory`) | `MANAGER`, `OWNER` |
| `POST` | `/dashboard/inventory/{id}/update` | `DashboardController` | Redirect | `MANAGER`, `OWNER` |
| `GET/POST` | `/dashboard/products/**` | `DashboardController` | HTML / Redirect | `MANAGER`, `OWNER` |
| `GET/POST` | `/dashboard/staff/**` | `DashboardController` | HTML / Redirect | `MANAGER`, `OWNER` |
| `GET/POST` | `/dashboard/owner/settings` | `OwnerController` | HTML / Redirect | `OWNER` only |

---

## 8. Automated Testing Suite

Pure unit tests use **JUnit 5 + Mockito** (`@ExtendWith(MockitoExtension.class)`) so business logic runs in ~2 seconds with **zero database or Tomcat dependency**:

| Test Class | Coverage |
| :--- | :--- |
| `DashboardServiceAnalyticsTest` | Manager branch-scope locking, Owner multi-branch & invalid-ID fallback, exact `BigDecimal` revenue/profit/AOV math, division-by-zero safety on empty periods, UTF-8 BOM + RFC-4180 CSV quoting + formula-injection neutralization |
| `DashboardServiceSecurityCrudTest` | Cross-branch inventory `SecurityException`, SKU uppercasing & 3-branch `BranchInventory` auto-initialization on product creation, Manager privilege-escalation blocking, BCrypt encoding & Manager branch lock on staff creation, self-deactivation prevention, VAT range validation (`0..100%`) |

### Commands
```bash
# Fast unit test run (no MariaDB required)
./mvnw test -Dtest="DashboardService*Test"

# Full test suite (includes Spring context test; requires MariaDB)
./mvnw test
```

---

## 9. Maintenance Runbook (How-To Recipes)

### Recipe 1: Adding a New Arabic Brand or Category Translation
1. Open `src/main/resources/messages_ar.properties`.
2. Normalize the English name to lowercase, replacing spaces with `_` (and `&` with `and` for categories):
   ```properties
   brand.motorola=موتورولا
   cat.gaming_accessories=إكسسوارات الألعاب
   ```
3. Restart `./mvnw spring-boot:run` so Maven copies the updated `.properties` file into `target/classes/`.

### Recipe 2: Adding a 4th Store Branch
1. Insert the new row into MariaDB's `branches` table (`name_en`, `name_ar`, `address_en`, `address_ar`, `phone`).
2. Seed `branch_inventory` rows for all existing `products` for the new `branch_id`:
   ```sql
   INSERT INTO branch_inventory (branch_id, product_id, quantity, reorder_level)
   SELECT 4, p.id, 0, 5 FROM products p;
   ```
3. Update static copy referencing "3 branches" in `messages.properties` / `messages_ar.properties` if desired (`store.filter.allBranches`, `store.stock.inBranches`, `store.detail.availableAcross`).
4. Log in as `OWNER` → **Staff Accounts** to create the new branch's Manager, Cashier, and Technician.

### Recipe 3: Adding a New Global Setting (`store_settings`)
1. Add the field to `StoreSettingsFormDto.java`.
2. Read and save the key inside `DashboardService.getStoreSettingsForm()` and `updateStoreSettings(...)` using `upsertSetting(key, value, description)`.
3. Add the matching `th:field` input to `templates/dashboard/owner-settings.html`.

### Recipe 4: Adding a New Column to Dashboard Tables or CSV Exports
Because `spring.jpa.open-in-view=false` is enforced:
1. Check the repository `@Query` that feeds the page or CSV method.
2. If the new column reads a `@ManyToOne` or `@OneToMany` association (e.g., `sale.customer` or `product.category`), add `LEFT JOIN FETCH` to the JPQL query **before** referencing it in Thymeleaf or `DashboardService`.

### Recipe 5: Standard Git Feature Workflow
```bash
git checkout main
git checkout -b feat/short-feature-name
# make edits and run ./mvnw test -Dtest="DashboardService*Test"
git add src/
git commit -m "feat(scope): concise description"
git checkout main
git merge feat/short-feature-name
git push origin main
git branch -d feat/short-feature-name
```

---

## 10. Troubleshooting Guide

| Symptom | Root Cause | Fix |
| :--- | :--- | :--- |
| `Ambiguous mapping` on startup after deleting/renaming a controller | Stale `.class` file left inside `target/classes/` | Run `./mvnw clean spring-boot:run` to wipe `target/` before compiling |
| `LazyInitializationException: could not initialize proxy` in Thymeleaf | Template accessed an unfetched JPA association under `open-in-view=false` | Add `JOIN FETCH` (or `LEFT JOIN FETCH` for nullable FKs) to the corresponding repository query |
| `TemplateProcessingException: Could not parse as expression: "\${...}"` | Stray backslash or slash pasted before `${...}` | Scan and clean with `grep -rnE '[\\/]\$\{' src/main/resources/templates/` |
| `403 Forbidden` on form submission (`POST`) | Missing CSRF token (used plain `action="/..."` instead of Thymeleaf `th:action="@{/...}"`) | Always use `th:action="@{...}"` on every `<form method="post">` |
| Arabic text appears garbled in Excel after CSV export | Spreadsheet viewer defaulted to ANSI instead of UTF-8 | Ensure `DashboardService` prepends `UTF8_BOM` (`\uFEFF`) and sets `text/csv; charset=UTF-8` |
| Updated `messages_ar.properties` or CSS not visible in browser | Cached browser asset or stale `target/classes/` resource | Restart `./mvnw spring-boot:run` and hard-refresh with `Ctrl + Shift + R` |
| Newly deactivated staff can still browse open tabs briefly | Existing session cookie until next login/request check | Wait for session expiration or restart server; new login attempts are blocked immediately via `CustomUserDetails.isEnabled()` |