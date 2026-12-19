package com.docestoque.app;

public class Movement {
    private final String productName;
    private final String type;
    private final int quantity;
    private final long createdAt;
    private final String reason;
    private final Integer stockBefore;
    private final Integer stockAfter;
    private final String barcode;

    public Movement(String productName, String type, int quantity, long createdAt) {
        this(productName, type, quantity, createdAt, null, null, null);
    }

    public Movement(String productName, String type, int quantity, long createdAt,
                    String reason, Integer stockBefore, Integer stockAfter) {
        this(productName, type, quantity, createdAt, reason, stockBefore, stockAfter, null);
    }

    public Movement(String productName, String type, int quantity, long createdAt,
                    String reason, Integer stockBefore, Integer stockAfter, String barcode) {
        this.productName = productName;
        this.type = type;
        this.quantity = quantity;
        this.createdAt = createdAt;
        this.reason = reason;
        this.stockBefore = stockBefore;
        this.stockAfter = stockAfter;
        this.barcode = barcode;
    }

    public String getProductName() {
        return productName;
    }

    public String getType() {
        return type;
    }

    public int getQuantity() {
        return quantity;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public String getReason() {
        return reason;
    }

    public Integer getStockBefore() {
        return stockBefore;
    }

    public Integer getStockAfter() {
        return stockAfter;
    }

    public String getBarcode() {
        return barcode;
    }
}