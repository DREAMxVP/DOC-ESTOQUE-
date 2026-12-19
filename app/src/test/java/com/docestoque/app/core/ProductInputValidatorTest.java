package com.docestoque.app.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ProductInputValidatorTest {
    @Test
    public void acceptsValidProductAndDefaultsEmptyMinimumStockToZero() {
        ProductInputValidator.Result result =
                ProductInputValidator.validate(" Arroz ", "12", "1.234,56", "1.599,90", "");

        assertTrue(result.isValid());
        assertEquals(12, result.getQuantity());
        assertEquals(0, result.getMinimumStock());
        assertEquals(1234.56, result.getCostPrice(), 0.001);
        assertEquals(1599.90, result.getSalePrice(), 0.001);
    }

    @Test
    public void rejectsBlankName() {
        ProductInputValidator.Result result =
                ProductInputValidator.validate("  ", "1", "1,00", "2,00", "0");

        assertInvalid(result, ProductInputValidator.Field.NAME, ProductInputValidator.Error.REQUIRED);
    }

    @Test
    public void rejectsNegativeAndOutOfRangeQuantities() {
        ProductInputValidator.Result negative =
                ProductInputValidator.validate("Arroz", "-1", "1,00", "2,00", "0");
        ProductInputValidator.Result tooLarge =
                ProductInputValidator.validate("Arroz", "2147483648", "1,00", "2,00", "0");

        assertInvalid(negative, ProductInputValidator.Field.QUANTITY, ProductInputValidator.Error.NEGATIVE);
        assertInvalid(tooLarge, ProductInputValidator.Field.QUANTITY, ProductInputValidator.Error.INVALID);
    }

    @Test
    public void rejectsNegativeMinimumStock() {
        ProductInputValidator.Result result =
                ProductInputValidator.validate("Arroz", "1", "1,00", "2,00", "-1");

        assertInvalid(result, ProductInputValidator.Field.MINIMUM_STOCK, ProductInputValidator.Error.NEGATIVE);
    }

    @Test
    public void rejectsMissingAndUnrepresentablePrices() {
        ProductInputValidator.Result missing =
                ProductInputValidator.validate("Arroz", "1", "", "2,00", "0");
        ProductInputValidator.Result unrepresentable =
                ProductInputValidator.validate("Arroz", "1", repeat("9", 400), "2,00", "0");

        assertInvalid(missing, ProductInputValidator.Field.COST_PRICE, ProductInputValidator.Error.REQUIRED);
        assertInvalid(unrepresentable, ProductInputValidator.Field.COST_PRICE, ProductInputValidator.Error.INVALID);
    }

    private static void assertInvalid(ProductInputValidator.Result result,
                                      ProductInputValidator.Field field,
                                      ProductInputValidator.Error error) {
        assertFalse(result.isValid());
        assertEquals(field, result.getField());
        assertEquals(error, result.getError());
    }

    private static String repeat(String value, int count) {
        StringBuilder result = new StringBuilder(value.length() * count);
        for (int i = 0; i < count; i++) {
            result.append(value);
        }
        return result.toString();
    }
}
