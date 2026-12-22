package com.vgi.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.BitMatrix;
import com.vgi.domain.models.QrTarget;
import com.vgi.domain.usecases.QrCodes;

import org.junit.Test;

public class QrTest {

    @Test
    public void payloadRoundTrip() {
        for (QrTarget.Kind k : QrTarget.Kind.values()) {
            String p = QrCodes.payload(k, 42);
            QrTarget t = QrCodes.parse(p);
            assertNotNull(p, t);
            assertEquals(k, t.kind);
            assertEquals(42, t.id);
        }
        assertEquals("VGI1:B:12", QrCodes.payload(QrTarget.Kind.BATCH, 12));
        assertNotNull(QrCodes.parse("  VGI1:L:3\n"));
    }

    @Test
    public void rejectsOtherCodes() {
        assertNull(QrCodes.parse(null));
        assertNull(QrCodes.parse("https://example.com"));
        assertNull(QrCodes.parse("VGI1:X:3"));       // unknown kind
        assertNull(QrCodes.parse("VGI1:B:0"));       // no record 0
        assertNull(QrCodes.parse("VGI1:B:-4"));
        assertNull(QrCodes.parse("VGI1:B:12; DROP"));
        assertNull(QrCodes.parse("VGI2:B:12"));      // a future format
        assertTrue(QrCodes.looksLikeVgi("VGI2:B:12"));
        assertFalse(QrCodes.looksLikeVgi("hello"));
    }

    @Test
    public void encodedImageDecodesBack() {
        String p = QrCodes.payload(QrTarget.Kind.SEED_LOT, 1234567);
        BitMatrix m = QrCodes.encode(p, 300);
        int w = m.getWidth(), h = m.getHeight();
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = m.get(x, y) ? 0xFF000000 : 0xFFFFFFFF;
        assertEquals(p, QrCodes.decode(new RGBLuminanceSource(w, h, px)));
        // White on black, as from a dark label or a negative photo.
        for (int i = 0; i < px.length; i++) px[i] = ~px[i] | 0xFF000000;
        assertEquals(p, QrCodes.decode(new RGBLuminanceSource(w, h, px)));
        // A blank image has no code.
        java.util.Arrays.fill(px, 0xFFFFFFFF);
        assertNull(QrCodes.decode(new RGBLuminanceSource(w, h, px)));
    }
}
