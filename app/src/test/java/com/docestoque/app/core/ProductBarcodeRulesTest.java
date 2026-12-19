package com.docestoque.app.core;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ProductBarcodeRulesTest {
    @Test
    public void trimsCodesAndTreatsBlankAsMissing() {
        assertEquals("0123456789012", ProductBarcodeRules.normalize(" 0123456789012 "));
        assertNull(ProductBarcodeRules.normalize("  "));
    }

    @Test
    public void detectsDuplicateCodesWithoutTreatingEmptyValuesAsDuplicates() {
        assertTrue(ProductBarcodeRules.hasDuplicate("0123456789012",
                Arrays.asList(null, " 0123456789012 ")));
        assertFalse(ProductBarcodeRules.hasDuplicate("0123456789012",
                Collections.singletonList("0123456789013")));
        assertFalse(ProductBarcodeRules.hasDuplicate(" ",
                Collections.singletonList(null)));
    }
}
