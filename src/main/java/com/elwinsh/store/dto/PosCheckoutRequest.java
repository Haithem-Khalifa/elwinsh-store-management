package com.elwinsh.store.dto;

import com.elwinsh.store.entity.enums.PaymentMethod;

import java.util.ArrayList;
import java.util.List;

/**
 * Full JSON payload deserialized automatically by Spring (`@RequestBody`) when a cashier completes
 * a checkout on `/pos`.
 */
public class PosCheckoutRequest {

    // Used ONLY when the logged-in user is OWNER (who has branchId = null and can switch branches).
    // Ignored for CASHIER/MANAGER — server-side security always locks them to their assigned
    // branch.
    private Long branchId;

    // Optional walk-in customer fields; REQUIRED if any cart item registers a device warranty
    // serial number
    private String customerName;
    private String customerPhone;
    private String customerEmail;

    private PaymentMethod paymentMethod;
    private List<PosCartItemRequest> items = new ArrayList<>();

    public PosCheckoutRequest() {}

    public Long getBranchId() {
        return branchId;
    }

    public void setBranchId(Long branchId) {
        this.branchId = branchId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public void setCustomerPhone(String customerPhone) {
        this.customerPhone = customerPhone;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public List<PosCartItemRequest> getItems() {
        return items;
    }

    public void setItems(List<PosCartItemRequest> items) {
        this.items = (items != null) ? items : new ArrayList<>();
    }
}
