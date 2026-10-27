package com.marketwave.listing.infrastructure;

import com.marketwave.listing.application.port.ImageResizer;
import com.marketwave.listing.application.port.ImageResizer.Variant;
import com.marketwave.listing.infrastructure.images.ThumbnailatorImageResizer;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class ThumbnailatorImageResizerTest {

    private final ThumbnailatorImageResizer resizer = new ThumbnailatorImageResizer();

    public static byte[] png(int width, int height, boolean transparent) throws IOException {
        BufferedImage image = new BufferedImage(width, height,
                transparent ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(new Color(30, 90, 200, transparent ? 0 : 255));
        graphics.fillRect(0, 0, width, height);
        graphics.setColor(Color.ORANGE);
        graphics.fillOval(width / 4, height / 4, width / 2, height / 2);
        graphics.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    @Test
    void producesJpegVariantsCappedToTheirWidth() throws IOException {
        ImageResizer.Resized resized = resizer.resize(png(2000, 1500, true));

        assertThat(resized.width()).isEqualTo(2000);
        assertThat(resized.height()).isEqualTo(1500);
        for (Variant variant : Variant.values()) {
            BufferedImage output = ImageIO.read(new ByteArrayInputStream(resized.variants().get(variant)));
            assertThat(output.getWidth()).isEqualTo(variant.maxWidth());
            assertThat(output.getHeight()).isEqualTo(variant.maxWidth() * 3 / 4);
            assertThat(output.getColorModel().hasAlpha()).isFalse();
            // Transparent background was flattened to white, not black.
            assertThat(new Color(output.getRGB(2, 2)).getRed()).isGreaterThan(240);
        }
    }

    @Test
    void neverUpscalesSmallPhotos() throws IOException {
        ImageResizer.Resized resized = resizer.resize(png(300, 200, false));

        BufferedImage large = ImageIO.read(new ByteArrayInputStream(resized.variants().get(Variant.LARGE)));
        assertThat(large.getWidth()).isEqualTo(300);
    }

    @Test
    void rejectsBytesThatAreNotAnImage() {
        assertThatThrownBy(() -> resizer.resize("definitely not an image".getBytes()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
