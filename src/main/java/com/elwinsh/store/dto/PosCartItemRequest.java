package com.elwinsh.store.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents ONE line item sent from the POS cart when the cashier clicks "Complete Sale".
 *
 * <p>WHY WE ONLY ACCEPT `productId` AND `quantity` (AND NEVER `price`) FROM THE BROWSER: Never
 * trust prices submitted by the client — a browser DevTools edit could change an iPhone's price to
 * 1 EGP. `PosService` always looks up the authoritative price from MariaDB.
 */
public class PosCartItemRequest {

    private Long productId;
    private int quantity;

    // Optional serial/IMEI numbers entered by the cashier for warranted devices (e.g.,
    // smartphones/earbuds).
    // If a customer buys 2 phones, the cashier can supply up to 2 serial numbers.
    private List<String> serialNumbers = new ArrayList<>();

    public PosCartItemRequest() {}

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public List<String> getSerialNumbers() {
        return serialNumbers;
    }

    public void setSerialNumbers(List<String> serialNumbers) {
        this.serialNumbers = (serialNumbers != null) ? serialNumbers : new ArrayList<>();
    }
}
