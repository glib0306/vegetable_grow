package com.vgi.domain;

import com.vgi.domain.models.ExpenseCategory;
import com.vgi.domain.models.FarmLedger;
import com.vgi.domain.models.PlantingBatch;
import com.vgi.domain.usecases.LedgerRules;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

/** FR-027 to FR-029: harvest, sale and expense records are checked before they are saved. */
public class LedgerRulesTest {
    private static final long TODAY = 20_000, PLANTED = 19_940;

    @Test public void validHarvestPasses() {
        assertNull(LedgerRules.harvest(12.5, 0.5, TODAY, PLANTED, TODAY));
    }

    @Test public void harvestNeedsPositiveWeight() {
        assertNotNull(LedgerRules.harvest(0, 0, TODAY, PLANTED, TODAY));
        assertNotNull(LedgerRules.harvest(Double.NaN, 0, TODAY, PLANTED, TODAY));
    }

    @Test public void rejectedCannotExceedHarvested() {
        assertNotNull(LedgerRules.harvest(5, 5.5, TODAY, PLANTED, TODAY));
        assertNull(LedgerRules.harvest(5, 5, TODAY, PLANTED, TODAY));
    }

    @Test public void harvestDateMustBeBetweenPlantingAndToday() {
        assertNotNull(LedgerRules.harvest(5, 0, TODAY + 1, PLANTED, TODAY));
        assertNotNull(LedgerRules.harvest(5, 0, PLANTED - 1, PLANTED, TODAY));
        assertNull(LedgerRules.harvest(5, 0, PLANTED, PLANTED, TODAY));
    }

    @Test public void cannotSellMoreThanUnsoldStock() {
        assertNotNull(LedgerRules.sale(10.01, 2, TODAY, TODAY, 10));
        assertNull(LedgerRules.sale(10, 2, TODAY, TODAY, 10));
        // Floating-point sums such as 0.1 + 0.2 must not block an exact sale.
        assertNull(LedgerRules.sale(0.3, 2, TODAY, TODAY, 0.1 + 0.2));
    }

    @Test public void unlinkedSaleHasNoStockLimit() {
        assertNull(LedgerRules.sale(500, 1.5, TODAY, TODAY, Double.NaN));
    }

    @Test public void saleRejectsBadPriceQuantityAndFutureDate() {
        assertNotNull(LedgerRules.sale(0, 2, TODAY, TODAY, Double.NaN));
        assertNotNull(LedgerRules.sale(1, -1, TODAY, TODAY, Double.NaN));
        assertNotNull(LedgerRules.sale(1, 2, TODAY + 1, TODAY, Double.NaN));
        assertNull(LedgerRules.sale(1, 0, TODAY, TODAY, Double.NaN)); // given away
    }

    @Test public void expenseNeedsPositiveAmountAndPastDate() {
        assertNotNull(LedgerRules.expense(0, TODAY, TODAY));
        assertNotNull(LedgerRules.expense(10, TODAY + 1, TODAY));
        assertNull(LedgerRules.expense(10, TODAY, TODAY));
    }

    @Test public void harvestThatBacksSalesCannotBeDeleted() {
        // Batch: 10 kg marketable, 7 kg sold. Removing a 4 kg harvest leaves 6 < 7.
        assertNotNull(LedgerRules.deleteHarvest(10, 4, 7));
        // Removing a 3 kg harvest leaves exactly 7.
        assertNull(LedgerRules.deleteHarvest(10, 3, 7));
    }

    @Test public void ledgerTotals() {
        FarmLedger l = new FarmLedger();
        l.harvestedKg = 40;
        l.rejectedKg = 4;
        l.revenue = 90;
        l.expensesByCategory[ExpenseCategory.SEEDS.ordinal()] = 10;
        l.expensesByCategory[ExpenseCategory.LABOUR.ordinal()] = 25;
        assertEquals(36, l.marketableKg(), 1e-9);
        assertEquals(35, l.totalExpenses(), 1e-9);
        assertEquals(55, l.net(), 1e-9);
        assertEquals(10, l.expenses(ExpenseCategory.SEEDS, ExpenseCategory.WATER), 1e-9);
    }

    @Test public void batchAvailableStockNeverNegative() {
        PlantingBatch b = new PlantingBatch();
        b.harvestedKg = 3;
        b.soldKg = 5;
        assertEquals(0, b.availableKg(), 1e-9);
        b.soldKg = 1;
        assertEquals(2, b.availableKg(), 1e-9);
    }

    @Test public void unknownExpenseCodeFallsBackToOther() {
        assertEquals(ExpenseCategory.OTHER, ExpenseCategory.fromCode("FUEL"));
        assertEquals(ExpenseCategory.LABOUR, ExpenseCategory.fromCode("LABOUR"));
    }
}
