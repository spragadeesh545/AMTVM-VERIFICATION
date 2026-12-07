package com.amtvm.extraction;

import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.NotFoundException;
import com.google.zxing.Result;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;

/**
 * Decodes QR codes from an image using ZXing.
 *
 * <p>Two binarizers are tried because they fail on different images:
 * {@link HybridBinarizer} copes well with uneven lighting, while
 * {@link GlobalHistogramBinarizer} handles some flat scans that the hybrid
 * approach misses. Trying both costs little and noticeably improves the hit rate
 * on real-world scans.</p>
 *
 * <p>Returns an empty list when no QR code is present. A missing QR code is a
 * normal state, not an error.</p>
 */
@Service
public class QrCodeReader {

    private static final Logger log = LoggerFactory.getLogger(QrCodeReader.class);

    public List<String> decode(BufferedImage image) {
        if (image == null) {
            return List.of();
        }

        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        hints.put(DecodeHintType.POSSIBLE_FORMATS, List.of(BarcodeFormat.QR_CODE));

        var source = new BufferedImageLuminanceSource(image);

        Result result = tryDecode(new HybridBinarizer(source), hints);
        if (result == null) {
            result = tryDecode(new GlobalHistogramBinarizer(source), hints);
        }
        return result == null ? List.of() : List.of(result.getText());
    }

    private Result tryDecode(com.google.zxing.Binarizer binarizer, Map<DecodeHintType, Object> hints) {
        try {
            return new MultiFormatReader().decode(new BinaryBitmap(binarizer), hints);
        } catch (NotFoundException ex) {
            return null;
        } catch (RuntimeException ex) {
            log.debug("QR decoding failed: {}", ex.getMessage());
            return null;
        }
    }
}
