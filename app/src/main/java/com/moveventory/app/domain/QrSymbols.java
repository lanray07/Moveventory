package com.moveventory.app.domain;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.EncodeHintType;
import com.google.zxing.ReaderException;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.util.EnumMap;
import java.util.Map;
import java.util.Arrays;
import java.util.LinkedHashMap;

/** Platform-independent QR symbol production; protocol validation stays in BoxQr. */
public final class QrSymbols {
    private static final Map<String, BitMatrix> CACHE = new LinkedHashMap<String, BitMatrix>(128, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, BitMatrix> eldest) { return size() > 128; }
    };
    private QrSymbols() { }
    public static synchronized BitMatrix encode(String payload) {
        BitMatrix cached = CACHE.get(payload);
        if (cached != null) return cached.clone();
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, 4);
        try {
            // A valid symbol can still defeat the normal finder-pattern detector under its
            // lowest-penalty mask. Keep the default when readable, then try standard masks.
            for (int mask = -1; mask < 8; mask++) {
                if (mask >= 0) hints.put(EncodeHintType.QR_MASK_PATTERN, mask);
                BitMatrix symbol = new QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, hints);
                if (readable(symbol, payload)) {
                    CACHE.put(payload, symbol);
                    return symbol.clone();
                }
            }
            throw new IllegalArgumentException("Unable to produce a readable QR symbol");
        } catch (WriterException error) {
            throw new IllegalArgumentException("Unable to encode QR symbol", error);
        }
    }

    private static boolean readable(BitMatrix symbol, String payload) {
        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.TRY_HARDER, true);
        for (int scale : new int[]{4, 8, 15}) {
            int width = symbol.getWidth() * scale;
            int[] pixels = new int[width * width];
            Arrays.fill(pixels, 0xffffffff);
            for (int y = 0; y < symbol.getHeight(); y++) for (int x = 0; x < symbol.getWidth(); x++) {
                if (symbol.get(x, y)) for (int row = 0; row < scale; row++) {
                    int start = (y * scale + row) * width + x * scale;
                    Arrays.fill(pixels, start, start + scale, 0xff000000);
                }
            }
            try {
                String decoded = new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(
                        new RGBLuminanceSource(width, width, pixels))), hints).getText();
                if (!payload.equals(decoded)) return false;
            } catch (ReaderException error) { return false; }
        }
        return true;
    }
}
