package com.marketwave.listing.application.port;

import java.util.Map;

/** Produces the display sizes of an uploaded photo. */
public interface ImageResizer {

    enum Variant {
        THUMB(400),
        MEDIUM(960),
        LARGE(1600);

        private final int maxWidth;

        Variant(int maxWidth) {
            this.maxWidth = maxWidth;
        }

        public int maxWidth() {
            return maxWidth;
        }
    }

    /** JPEG bytes per variant, plus the original dimensions. */
    record Resized(int width, int height, Map<Variant, byte[]> variants) {
    }

    /** @throws IllegalArgumentException if the bytes are not a readable image */
    Resized resize(byte[] original);
}
