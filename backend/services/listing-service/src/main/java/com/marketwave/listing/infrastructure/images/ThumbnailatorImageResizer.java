package com.marketwave.listing.infrastructure.images;

import com.marketwave.listing.application.port.ImageResizer;
import net.coobird.thumbnailator.Thumbnails;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.Map;

/**
 * JPEG variants with Thumbnailator. Reads JPEG, PNG and (via TwelveMonkeys) WebP, applies
 * the EXIF orientation phones write, flattens transparency onto white, and refuses
 * gigantic images before decoding them (decompression-bomb guard).
 */
public class ThumbnailatorImageResizer implements ImageResizer {

    private static final int MAX_SIDE = 12_000;
    private static final long MAX_PIXELS = 60_000_000L;
    private static final double QUALITY = 0.82;

    public ThumbnailatorImageResizer() {
        // Register image plugins (WebP) that ImageIO may not have seen inside a fat jar.
        ImageIO.scanForPlugins();
    }

    @Override
    public Resized resize(byte[] original) {
        checkDimensions(original);
        try {
            BufferedImage oriented = Thumbnails.of(new ByteArrayInputStream(original)).scale(1.0).asBufferedImage();
            BufferedImage image = flatten(oriented);
            Map<Variant, byte[]> variants = new EnumMap<>(Variant.class);
            for (Variant variant : Variant.values()) {
                int width = Math.min(variant.maxWidth(), image.getWidth());
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                Thumbnails.of(image).width(width).keepAspectRatio(true).outputFormat("jpg").outputQuality(QUALITY)
                        .toOutputStream(out);
                variants.put(variant, out.toByteArray());
            }
            return new Resized(image.getWidth(), image.getHeight(), variants);
        } catch (IOException e) {
            throw new IllegalArgumentException("Unreadable image", e);
        }
    }

    private static void checkDimensions(byte[] original) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(original))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("Not a supported image");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width > MAX_SIDE || height > MAX_SIDE || (long) width * height > MAX_PIXELS) {
                    throw new IllegalArgumentException("Image is too large (" + width + "x" + height + ")");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static BufferedImage flatten(BufferedImage image) {
        if (!image.getColorModel().hasAlpha()) {
            return image;
        }
        BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = rgb.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
            graphics.drawImage(image, 0, 0, null);
        } finally {
            graphics.dispose();
        }
        return rgb;
    }
}
