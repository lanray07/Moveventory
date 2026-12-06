package com.moveventory.app;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.moveventory.app.domain.QrSymbols;
import java.util.Arrays;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.Test;
import static org.junit.Assert.*;

public class QrSymbolsTest {
    private static final String FAILED_PAYLOAD = "MOVEVENTORY:V1:05906144-74fa-45e8-969e-a2ed5409c715";
    private static String decode(BitMatrix matrix, int scale) throws Exception {
        int width = matrix.getWidth() * scale;
        int[] pixels = new int[width * width];
        Arrays.fill(pixels, 0xffffffff);
        for (int y = 0; y < matrix.getHeight(); y++) for (int x = 0; x < matrix.getWidth(); x++) {
            if (matrix.get(x, y)) for (int row = 0; row < scale; row++) {
                int start = (y * scale + row) * width + x * scale;
                Arrays.fill(pixels, start, start + scale, 0xff000000);
            }
        }
        return new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(width, width, pixels))),
                Map.of(DecodeHintType.TRY_HARDER, true)).getText();
    }
    @Test public void retainedFailureRoundTripsThroughNormalDetection() throws Exception {
        for (int scale : new int[]{4, 8, 15}) assertEquals(FAILED_PAYLOAD, decode(QrSymbols.encode(FAILED_PAYLOAD), scale));
    }
    @Test public void seededIdentifiersRetainTheirPayloadAtMultipleScales() throws Exception {
        Random random = new Random(20261206L);
        for (int i = 0; i < 128; i++) {
            UUID id = new UUID((random.nextLong() & 0xffffffffffff0fffL) | 0x4000L,
                    (random.nextLong() & 0x3fffffffffffffffL) | 0x8000000000000000L);
            String payload = "MOVEVENTORY:V1:" + id;
            BitMatrix matrix = QrSymbols.encode(payload);
            for (int scale : new int[]{4, 8, 15}) assertEquals(payload, decode(matrix, scale));
        }
    }
    @Test public void cachedSymbolsCannotBeCorruptedByCallers() {
        BitMatrix first = QrSymbols.encode(FAILED_PAYLOAD);
        first.flip(0, 0);
        assertFalse(QrSymbols.encode(FAILED_PAYLOAD).get(0, 0));
    }
}
