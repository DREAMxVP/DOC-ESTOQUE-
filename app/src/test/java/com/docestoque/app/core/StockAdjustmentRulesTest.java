package com.docestoque.app.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class StockAdjustmentRulesTest {
    @Test
    public void appliesEntryAndExit() {
        assertEquals(8, StockAdjustmentRules.apply(5, 3, true).getQuantityAfter());
        assertEquals(2, StockAdjustmentRules.apply(5, 3, false).getQuantityAfter());
    }

    @Test
    public void rejectsExitThatWouldMakeStockNegative() {
        StockAdjustmentRules.Result result = StockAdjustmentRules.apply(2, 3, false);

        assertFalse(result.isValid());
        assertEquals(StockAdjustmentRules.Error.NEGATIVE_STOCK, result.getError());
        assertEquals(2, result.getQuantityAfter());
    }

    @Test
    public void rejectsInvalidAmountAndOverflow() {
        assertEquals(StockAdjustmentRules.Error.INVALID_QUANTITY,
                StockAdjustmentRules.apply(4, 0, true).getError());
        assertEquals(StockAdjustmentRules.Error.QUANTITY_OVERFLOW,
                StockAdjustmentRules.apply(Integer.MAX_VALUE, 1, true).getError());
        assertTrue(StockAdjustmentRules.apply(1, 1, false).isValid());
    }
}
