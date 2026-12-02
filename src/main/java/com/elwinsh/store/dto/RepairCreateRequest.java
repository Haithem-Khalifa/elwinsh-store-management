package com.elwinsh.store.dto;

/**
 * Form-backing DTO bound automatically by Spring MVC (`@ModelAttribute`) when staff submit the "New
 * Repair Ticket" HTML form at `POST /pos/repairs/new`.
 *
 * <p>WHY A DTO INSTEAD OF BINDING DIRECTLY TO `RepairTicket`: Binding an HTML form directly to a
 * JPA `@Entity` risks "mass assignment" bugs (where a crafted request tries to overwrite `status`,
 * `finalAmount`, or `branch`). A dedicated DTO accepts ONLY the intake fields a staff member is
 * allowed to type.
 */
public class RepairCreateRequest {

    // Used ONLY by OWNER (who can switch operating branches); ignored for branch-locked staff
    private Long branchId;

    // Customer details (matched by phone if returning, or auto-created if new)
    private String customerPhone;
    private String customerName;
    private String customerEmail;

    // Device & reported fault details
    private String deviceModel;
    private String serialNumber;
    private String issueDescription;

    public RepairCreateRequest() {}

    public Long getBranchId() {
        return branchId;
    }

    public void setBranchId(Long branchId) {
        this.branchId = branchId;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public void setCustomerPhone(String customerPhone) {
        this.customerPhone = customerPhone;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
    }

    public String getDeviceModel() {
        return deviceModel;
    }

    public void setDeviceModel(String deviceModel) {
        this.deviceModel = deviceModel;
    }

    public String getSerialNumber() {
        return serialNumber;
    }

    public void setSerialNumber(String serialNumber) {
        this.serialNumber = serialNumber;
    }

    public String getIssueDescription() {
        return issueDescription;
    }

    public void setIssueDescription(String issueDescription) {
        this.issueDescription = issueDescription;
    }
}
