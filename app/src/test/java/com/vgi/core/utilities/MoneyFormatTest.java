package com.vgi.core.utilities;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Locale;

public class MoneyFormatTest {

    @Test
    public void symbolDecimalsAndSign() {
        assertEquals("$1,234.50", Formats.money("USD", 1234.5, Locale.US));
        assertEquals("-$3.00", Formats.money("USD", -3, Locale.US));
        assertEquals("$0.00", Formats.money("USD", -0.001, Locale.US));   // no "-0.00"
        assertEquals("–", Formats.money("USD", Double.NaN, Locale.US));
    }

    @Test
    public void currenciesWithoutCentsAndUnknownCodes() {
        String yen = Formats.money("JPY", 1234.6, Locale.US);
        assertTrue(yen, yen.contains("1,235"));
        assertFalse(yen, yen.contains("."));
        assertEquals(Formats.number(12.5, 2), Formats.money("XYZ", 12.5, Locale.US));
    }
}
