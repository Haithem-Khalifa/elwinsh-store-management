# El Winsh Store Management System

A full-stack, multi-branch retail, POS, repair desk, and analytics web application built for **El Winsh Store** (3 branches in Zefta, El Gharbia, Egypt) using **Java, Spring Boot, Spring Security, Thymeleaf, and MariaDB**.

---

## Architecture & Portals

The application serves three distinct workspaces from a single modular Spring Boot backend with strict **Role-Based Access Control (RBAC)** and **server-side branch isolation**:

| Portal | URL Scope | Allowed Roles | Core Capabilities |
| :--- | :--- | :--- | :--- |
| **Public Online Store** | `/`, `/store/**` | Public (Guest & Staff) | Bilingual EN/AR (LTR/RTL) catalog, live stock across 3 branches, product details, public repair ticket tracker, serial/phone warranty checker |
| **POS & Repair Desk** | `/pos/**` | `CASHIER`, `TECHNICIAN`, `MANAGER`, `OWNER` | Live stock search, interactive checkout cart, dynamic VAT calculation, IMEI/serial warranty auto-registration, printable invoices & repair claim slips, repair workbench with live warranty verification |
| **Management Dashboard** | `/dashboard/**` | `MANAGER`, `OWNER` | Financial KPIs (revenue, estimated gross profit, AOV), Chart.js revenue & payment analytics, low-stock & slow-moving alerts, inline branch restocking, master catalog CRUD, staff account management, CSV report exports |
| **Owner Control Center** | `/dashboard/owner/**` | `OWNER` only | Cross-branch executive comparison across all 3 branches, live editable global `store_settings` (VAT rate, slow-moving threshold, bilingual receipt footers) |

---

## Tech Stack

- **Backend:** Java 25, Spring Boot, Spring MVC, Spring Security (BCrypt + CSRF + Session RBAC), Spring Data JPA (Hibernate)
- **Database:** MariaDB (InnoDB, normalized multi-branch schema with `open-in-view=false` and explicit `JOIN FETCH` queries)
- **Frontend:** Server-Side Rendered Thymeleaf, HTML5, CSS3, Vanilla JavaScript, Chart.js v4
- **Internationalization:** Spring `SessionLocaleResolver` + `LocaleChangeInterceptor` (`?lang=en` / `?lang=ar` with dynamic RTL layout)
- **Testing:** JUnit 5, Mockito

---

## Security & Data Integrity Highlights

- **Server-Side Branch Isolation:** Branch Managers, Cashiers, and Technicians are strictly bound to their assigned `branch_id` at the service layer — URL tampering (e.g., `?branchId=2`) is ignored or blocked with `403 Access Denied`.
- **Transactional Checkout & Inventory Integrity:** POS sales decrement branch stock, persist line-item price snapshots, register warranted serial numbers, and update `last_sold_at` inside a single `@Transactional` boundary.
- **Soft-Delete Preservation:** Products and staff accounts use `active` flags instead of physical `DELETE` statements so historical invoices, warranties, and repair logs stay intact while immediately hiding discontinued items or blocking disabled logins.
- **CSV Export Hardening:** Sales and inventory CSV exports include UTF-8 BOM (for Arabic spreadsheet compatibility), RFC-4180 quoting, and formula-injection sanitization.

---

## Local Setup & Running

### 1. Prerequisites
- JDK 25+
- MariaDB Server running locally

### 2. Configure Database
Create the database and configure credentials in `src/main/resources/application.properties`:
```sql
CREATE DATABASE elwinsh_store CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

### 3. Run the Application
```bash
./mvnw spring-boot:run
```
Open `http://localhost:8080/store` in your browser.

### 4. Run Automated Unit Tests
```bash
# Run fast Mockito service unit tests (no database required)
./mvnw test -Dtest="DashboardService*Test"

# Run full test suite (requires MariaDB running)
./mvnw test
```

---

## Development Seed Accounts

| Role | Username | Password | Scope |
| :--- | :--- | :--- | :--- |
| **Owner** | `owner` | `password` | All 3 Branches + Global Settings |
| **Branch Manager** | `manager1` | `password` | Branch 1 (El Geish) |
| **Cashier** | `cashier1` | `password` | Branch 1 (POS Terminal) |
| **Technician** | `tech1` | `password` | Branch 1 (Repair Desk) |