package com.docestoque.app.core;

public final class StockAdjustmentRules {
    public enum Error {
        INVALID_QUANTITY,
        NEGATIVE_STOCK,
        QUANTITY_OVERFLOW
    }

    public static final class Result {
        private final int quantityAfter;
        private final Error error;

        private Result(int quantityAfter, Error error) {
            this.quantityAfter = quantityAfter;
            this.error = error;
        }

        public boolean isValid() {
            return error == null;
        }

        public int getQuantityAfter() {
            return quantityAfter;
        }

        public Error getError() {
            return error;
        }
    }

    private StockAdjustmentRules() {
    }

    public static Result apply(int currentQuantity, int amount, boolean entry) {
        if (currentQuantity < 0 || amount <= 0) {
            return new Result(currentQuantity, Error.INVALID_QUANTITY);
        }
        if (!entry && amount > currentQuantity) {
            return new Result(currentQuantity, Error.NEGATIVE_STOCK);
        }
        if (entry && amount > Integer.MAX_VALUE - currentQuantity) {
            return new Result(currentQuantity, Error.QUANTITY_OVERFLOW);
        }
        return new Result(entry ? currentQuantity + amount : currentQuantity - amount, null);
    }
}
