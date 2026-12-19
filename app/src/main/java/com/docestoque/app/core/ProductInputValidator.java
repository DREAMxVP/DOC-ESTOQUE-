package com.docestoque.app.core;

import java.math.BigDecimal;

public final class ProductInputValidator {
    public enum Field {
        NAME,
        QUANTITY,
        COST_PRICE,
        SALE_PRICE,
        MINIMUM_STOCK
    }

    public enum Error {
        REQUIRED,
        INVALID,
        NEGATIVE
    }

    public static final class Result {
        private final Field field;
        private final Error error;
        private final int quantity;
        private final int minimumStock;
        private final double costPrice;
        private final double salePrice;

        private Result(Field field, Error error, int quantity, int minimumStock,
                       double costPrice, double salePrice) {
            this.field = field;
            this.error = error;
            this.quantity = quantity;
            this.minimumStock = minimumStock;
            this.costPrice = costPrice;
            this.salePrice = salePrice;
        }

        public boolean isValid() {
            return error == null;
        }

        public Field getField() {
            return field;
        }

        public Error getError() {
            return error;
        }

        public int getQuantity() {
            return quantity;
        }

        public int getMinimumStock() {
            return minimumStock;
        }

        public double getCostPrice() {
            return costPrice;
        }

        public double getSalePrice() {
            return salePrice;
        }
    }

    private ProductInputValidator() {
    }

    public static Result validate(String name, String quantityText, String costPriceText,
                                  String salePriceText, String minimumStockText) {
        if (name == null || name.trim().isEmpty()) {
            return invalid(Field.NAME, Error.REQUIRED);
        }

        Result quantity = parseNonNegativeInteger(quantityText, Field.QUANTITY, false);
        if (!quantity.isValid()) {
            return quantity;
        }
        Result costPrice = parsePrice(costPriceText, Field.COST_PRICE);
        if (!costPrice.isValid()) {
            return costPrice;
        }
        Result salePrice = parsePrice(salePriceText, Field.SALE_PRICE);
        if (!salePrice.isValid()) {
            return salePrice;
        }
        Result minimumStock = parseNonNegativeInteger(minimumStockText, Field.MINIMUM_STOCK, true);
        if (!minimumStock.isValid()) {
            return minimumStock;
        }

        return new Result(null, null, quantity.quantity, minimumStock.minimumStock,
                costPrice.costPrice, salePrice.salePrice);
    }

    private static Result parseNonNegativeInteger(String raw, Field field, boolean optional) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            if (optional) {
                return parsedInteger(field, 0);
            }
            return invalid(field, Error.REQUIRED);
        }
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < 0) {
                return invalid(field, Error.NEGATIVE);
            }
            return parsedInteger(field, parsed);
        } catch (NumberFormatException exception) {
            return invalid(field, Error.INVALID);
        }
    }

    private static Result parsePrice(String raw, Field field) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            return invalid(field, Error.REQUIRED);
        }
        if (value.contains("-")) {
            return invalid(field, Error.NEGATIVE);
        }

        String digits = value.replaceAll("[^\\d]", "");
        if (digits.isEmpty()) {
            return invalid(field, Error.INVALID);
        }
        double parsed = new BigDecimal(digits).movePointLeft(2).doubleValue();
        if (!Double.isFinite(parsed)) {
            return invalid(field, Error.INVALID);
        }
        return field == Field.COST_PRICE
                ? new Result(null, null, 0, 0, parsed, 0)
                : new Result(null, null, 0, 0, 0, parsed);
    }

    private static Result parsedInteger(Field field, int value) {
        return field == Field.QUANTITY
                ? new Result(null, null, value, 0, 0, 0)
                : new Result(null, null, 0, value, 0, 0);
    }

    private static Result invalid(Field field, Error error) {
        return new Result(field, error, 0, 0, 0, 0);
    }
}
