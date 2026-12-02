package com.elwinsh.store.dto;

/**
 * Clean JSON response returned by `POST /pos/api/checkout`. On success, the POS frontend redirects
 * straight to `receiptUrl` to print the receipt; on validation failure (e.g., insufficient stock or
 * duplicate serial), the frontend displays `message` in an alert banner without wiping out the
 * cashier's cart.
 */
public class PosCheckoutResponse {

    private final boolean success;
    private final String message;
    private final String invoiceNumber;
    private final String receiptUrl;

    private PosCheckoutResponse(
            boolean success, String message, String invoiceNumber, String receiptUrl) {
        this.success = success;
        this.message = message;
        this.invoiceNumber = invoiceNumber;
        this.receiptUrl = receiptUrl;
    }

    // Static factory methods make controller return statements self-documenting
    public static PosCheckoutResponse ok(String invoiceNumber) {
        return new PosCheckoutResponse(
                true,
                "Sale completed successfully.",
                invoiceNumber,
                "/pos/receipt/" + invoiceNumber);
    }

    public static PosCheckoutResponse error(String message) {
        return new PosCheckoutResponse(false, message, null, null);
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public String getReceiptUrl() {
        return receiptUrl;
    }
}
