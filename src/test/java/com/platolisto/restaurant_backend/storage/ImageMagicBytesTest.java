package com.platolisto.restaurant_backend.storage;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ImageMagicBytesTest {

    @Test
    void detectsJpeg() {
        byte[] header = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00};
        ImageMagicBytes.DetectedImage detected = ImageMagicBytes.detect(header);
        assertNotNull(detected);
        assertEquals("image/jpeg", detected.contentType());
    }

    @Test
    void detectsPng() {
        byte[] header = new byte[] {
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        };
        ImageMagicBytes.DetectedImage detected = ImageMagicBytes.detect(header);
        assertNotNull(detected);
        assertEquals("image/png", detected.contentType());
    }

    @Test
    void rejectsUnknown() {
        assertNull(ImageMagicBytes.detect(new byte[] {0x00, 0x01, 0x02, 0x03}));
    }

    @Test
    void readsPngDimensions() {
        byte[] header = new byte[24];
        header[0] = (byte) 0x89;
        header[1] = 0x50;
        header[2] = 0x4E;
        header[3] = 0x47;
        header[4] = 0x0D;
        header[5] = 0x0A;
        header[6] = 0x1A;
        header[7] = 0x0A;
        // IHDR "IHDR" en 12-15
        header[12] = 'I';
        header[13] = 'H';
        header[14] = 'D';
        header[15] = 'R';
        // width = 800 (big-endian en 16-19), height = 600 (20-23)
        header[16] = 0;
        header[17] = 0;
        header[18] = 3;
        header[19] = 32;
        header[20] = 0;
        header[21] = 0;
        header[22] = 2;
        header[23] = 88;
        ImageMagicBytes.ImageDimensions dims = ImageMagicBytes.readDimensions(header);
        assertEquals(800, dims.width());
        assertEquals(600, dims.height());
    }

    @Test
    void readsGifDimensions() {
        byte[] header = new byte[] {
                'G', 'I', 'F', '8', '9', 'a',
                0x20, 0x03, // width 800 LE
                0x58, 0x02  // height 600 LE
        };
        ImageMagicBytes.ImageDimensions dims = ImageMagicBytes.readDimensions(header);
        assertEquals(800, dims.width());
        assertEquals(600, dims.height());
    }

    @Test
    void readsJpegDimensions() {
        byte[] header = new byte[] {
                (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10,
                'J', 'F', 'I', 'F', 0x00, 0x01, 0x01, 0x00, 0x00, 0x01, 0x00, 0x01,
                0x00, 0x00,
                (byte) 0xFF, (byte) 0xC0, 0x00, 0x11, 0x08, // SOF0, length 17, precision 8
                0x02, 0x58, // height 600
                0x03, 0x20, // width 800
                0x03
        };
        ImageMagicBytes.ImageDimensions dims = ImageMagicBytes.readDimensions(header);
        assertEquals(800, dims.width());
        assertEquals(600, dims.height());
    }

    @Test
    void readsWebpVp8Dimensions() {
        byte[] header = new byte[30];
        header[0] = 'R';
        header[1] = 'I';
        header[2] = 'F';
        header[3] = 'F';
        header[8] = 'W';
        header[9] = 'E';
        header[10] = 'B';
        header[11] = 'P';
        header[12] = 'V';
        header[13] = 'P';
        header[14] = '8';
        header[15] = ' ';
        // start code 9D 01 2A
        header[23] = (byte) 0x9D;
        header[24] = 0x01;
        header[25] = 0x2A;
        // width 800 LE, height 600 LE
        header[26] = (byte) 0x20;
        header[27] = 0x03;
        header[28] = (byte) 0x58;
        header[29] = 0x02;
        ImageMagicBytes.ImageDimensions dims = ImageMagicBytes.readDimensions(header);
        assertEquals(800, dims.width());
        assertEquals(600, dims.height());
    }

    @Test
    void rejectsDimensionOverLimit() {
        byte[] header = new byte[24];
        header[0] = (byte) 0x89;
        header[1] = 0x50;
        header[2] = 0x4E;
        header[3] = 0x47;
        header[4] = 0x0D;
        header[5] = 0x0A;
        header[6] = 0x1A;
        header[7] = 0x0A;
        // width = 4000, height = 600
        header[16] = 0;
        header[17] = 0;
        header[18] = 15;
        header[19] = (byte) 160;
        header[20] = 0;
        header[21] = 0;
        header[22] = 2;
        header[23] = 88;
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> ImageMagicBytes.assertWithinLimits(header, 1000)
        );
        assertEquals(true, ex.getMessage().contains("4000x600"));
    }

    @Test
    void rejectsOversizedFile() {
        byte[] header = new byte[] {
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        };
        assertThrows(
                IllegalArgumentException.class,
                () -> ImageMagicBytes.assertWithinLimits(header, ImageMagicBytes.MAX_IMAGE_BYTES + 1)
        );
    }
}
