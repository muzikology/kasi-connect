package za.co.kasiconnect.media;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Set;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import za.co.kasiconnect.common.error.ApiException;

/**
 * Re-encodes uploads from their pixels alone, which drops GPS and camera metadata and anything hidden in the
 * file.
 */
@Component
public class ImageProcessor {

    private static final int MAX_EDGE = 1280;
    private static final int THUMB_EDGE = 320;
    private static final long MAX_PIXELS = 40_000_000L;
    private static final Set<String> FORMATS = Set.of("jpeg", "png");

    public record Processed(byte[] image, byte[] thumbnail) {
    }

    public Processed process(byte[] upload) {
        try {
            BufferedImage source = read(upload);
            int orientation = ExifOrientation.of(upload);
            BufferedImage main = render(source, orientation, MAX_EDGE);
            return new Processed(jpeg(main), jpeg(render(main, 1, THUMB_EDGE)));
        } catch (IOException e) {
            throw invalid();
        }
    }

    private static BufferedImage read(byte[] upload) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(upload))) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw invalid();
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                // Dimensions are checked before decoding to refuse decompression bombs.
                if (!FORMATS.contains(reader.getFormatName().toLowerCase())
                        || (long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw invalid();
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    private static BufferedImage render(BufferedImage source, int orientation, int maxEdge) {
        double scale = Math.min(1.0, (double) maxEdge / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        boolean sideways = orientation == 6 || orientation == 8;

        var target = new BufferedImage(sideways ? height : width, sideways ? width : height,
                BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = target.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, target.getWidth(), target.getHeight());
        var transform = new AffineTransform();
        switch (orientation) {
            case 3 -> transform.rotate(Math.PI, width / 2.0, height / 2.0);
            case 6 -> {
                transform.translate(height, 0);
                transform.rotate(Math.PI / 2);
            }
            case 8 -> {
                transform.translate(0, width);
                transform.rotate(-Math.PI / 2);
            }
            default -> {
            }
        }
        graphics.transform(transform);
        graphics.drawImage(source, 0, 0, width, height, null);
        graphics.dispose();
        return target;
    }

    private static byte[] jpeg(BufferedImage image) throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpeg", out);
        return out.toByteArray();
    }

    private static ApiException invalid() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_IMAGE", "Upload a JPEG or PNG photo.");
    }
}
