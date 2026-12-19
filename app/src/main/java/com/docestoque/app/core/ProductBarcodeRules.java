package com.docestoque.app.core;

import java.util.List;

public final class ProductBarcodeRules {
    private ProductBarcodeRules() {
    }

    public static String normalize(String barcode) {
        if (barcode == null) {
            return null;
        }
        String normalized = barcode.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    public static boolean hasDuplicate(String barcode, List<String> existingBarcodes) {
        String normalized = normalize(barcode);
        if (normalized == null) {
            return false;
        }
        for (String existingBarcode : existingBarcodes) {
            if (normalized.equals(normalize(existingBarcode))) {
                return true;
            }
        }
        return false;
    }
}
