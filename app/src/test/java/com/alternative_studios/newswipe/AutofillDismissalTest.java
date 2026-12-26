package com.alternative_studios.newswipe;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AutofillDismissalTest {
    private static final int TEXT = 1, PASSWORD = 0x81;

    private static AutofillDismissal closedAt(int fieldId, int inputType) {
        AutofillDismissal d = new AutofillDismissal();
        d.enterField(fieldId, inputType, false);
        d.dismiss();
        return d;
    }

    @Test
    public void staysClosedWhenSameFieldReconnects() {
        AutofillDismissal d = closedAt(7, TEXT);
        assertFalse(d.enterField(7, TEXT, true));
        assertFalse(d.enterField(7, TEXT, true));
        assertTrue(d.dismissed());
    }

    @Test
    public void reopensInNewField() {
        AutofillDismissal d = closedAt(7, TEXT);
        assertTrue(d.enterField(7, TEXT, false));
        assertFalse(d.dismissed());
    }

    @Test
    public void reopensWhenWebPageMovesToAnotherField() {
        AutofillDismissal byType = closedAt(7, TEXT);
        assertTrue(byType.enterField(7, PASSWORD, true));
        assertFalse(byType.dismissed());

        AutofillDismissal byId = closedAt(7, TEXT);
        assertTrue(byId.enterField(8, TEXT, true));
        assertFalse(byId.dismissed());
    }

    @Test
    public void enteringFieldReportsNothingWhenNotClosed() {
        AutofillDismissal d = new AutofillDismissal();
        assertFalse(d.enterField(7, TEXT, false));
        assertFalse(d.enterField(8, PASSWORD, true));
    }

    @Test
    public void resetReopens() {
        AutofillDismissal d = closedAt(7, TEXT);
        d.reset();
        assertFalse(d.dismissed());
    }
}
