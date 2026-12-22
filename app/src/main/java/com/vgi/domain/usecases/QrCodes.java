package com.vgi.domain.usecases;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.EncodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.NotFoundException;
import com.google.zxing.Result;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.vgi.domain.models.QrTarget;

import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * FR-033 QR labels. A label holds only a short reference such as {@code VGI1:B:12} (planting batch 12),
 * never names or amounts, so a printed label shows nothing private. The number is the record's id in
 * this phone's database: a label opens its record on this phone, or on a phone restored from its backup.
 */
public final class QrCodes {

    public static final String PREFIX = "VGI1";
    private static final Pattern FORMAT = Pattern.compile("^VGI1:([A-Z]):([1-9][0-9]{0,17})$");

    private QrCodes() { }

    public static String payload(QrTarget.Kind kind, long id) {
        if (kind == null || id <= 0) throw new IllegalArgumentException("A label needs a kind and a saved record.");
        return PREFIX + ":" + kind.code + ":" + id;
    }

    /** The kind and id in a scanned text, or null when the text is not a VGI label. */
    public static QrTarget parse(String text) {
        if (text == null) return null;
        Matcher m = FORMAT.matcher(text.trim());
        if (!m.matches()) return null;
        QrTarget.Kind kind = QrTarget.Kind.fromCode(m.group(1));
        if (kind == null) return null;
        try {
            QrTarget t = new QrTarget();
            t.kind = kind;
            t.id = Long.parseLong(m.group(2));
            return t;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** True for text that looks like a VGI label but cannot be read (a newer version, a damaged code). */
    public static boolean looksLikeVgi(String text) {
        return text != null && text.trim().startsWith("VGI");
    }

    /** The QR modules for {@code text}, with error correction M (about 15 % may be damaged) and a 2-module margin. */
    public static BitMatrix encode(String text, int size) {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, 2);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        try {
            return new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints);
        } catch (WriterException e) {
            throw new IllegalArgumentException("The text cannot be put in a QR code.", e);
        }
    }

    /** Reads one QR code from an image, or returns null when none is found. */
    public static String decode(LuminanceSource source) {
        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        QRCodeReader reader = new QRCodeReader();
        try {
            Result r = reader.decode(new BinaryBitmap(new HybridBinarizer(source)), hints);
            return r.getText();
        } catch (NotFoundException e) {
            // A dark label on a light background, or the reverse: try the inverted image once.
            try {
                Result r = reader.decode(new BinaryBitmap(new HybridBinarizer(source.invert())), hints);
                return r.getText();
            } catch (Exception ignored) {
                return null;
            }
        } catch (Exception e) {
            return null;
        }
    }
}
