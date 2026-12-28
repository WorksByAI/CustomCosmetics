// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.avatar;

import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/** Local photographs stay in memory. Only the re-encoded square can leave the editor. */
public final class AvatarImages {
    public static final int SIZE = 256;
    public static final int MAX_BYTES = 3 * 1024 * 1024;
    private static final int PREVIEW_SIZE = 1536;
    private static final long MAX_PIXELS = 32L * 1024 * 1024;

    private AvatarImages() {}

    public static BufferedImage read(Path path) throws IOException {
        if (!Files.isRegularFile(path)) throw new IOException("Select a local image file.");
        if (Files.size(path) > MAX_BYTES) throw new IOException("Image must not exceed 3 MiB.");
        try (var input = Files.newInputStream(path)) {
            return decode(input.readNBytes(MAX_BYTES + 1), false);
        }
    }

    public static BufferedImage decode(byte[] bytes, boolean approved) throws IOException {
        if (bytes.length > MAX_BYTES) throw new IOException("Image must not exceed 3 MiB.");
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IOException("Choose a PNG or JPEG image.");
            var reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("png") && (approved || !format.equals("jpeg")))
                    throw new IOException("Choose a PNG or JPEG image.");
                reader.setInput(input, true, true);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > 16384 || height > 16384 || (long) width * height > MAX_PIXELS
                        || approved && (width != height || width > SIZE))
                    throw new IOException("Invalid image dimensions.");
                var parameters = reader.getDefaultReadParam();
                int sample = Math.ceilDiv(Math.max(width, height), PREVIEW_SIZE);
                parameters.setSourceSubsampling(sample, sample, 0, 0);
                return reader.read(0, parameters);
            } finally {
                reader.dispose();
            }
        }
    }

    /** Coordinates are in preview pixels. The visible square always stays inside the photo. */
    public record Crop(int x, int y, int side) {
        public static Crop centered(BufferedImage image) {
            int side = Math.min(image.getWidth(), image.getHeight());
            return new Crop((image.getWidth() - side) / 2, (image.getHeight() - side) / 2, side);
        }

        public Crop move(BufferedImage image, double dx, double dy) {
            return new Crop(Math.clamp(Math.round(x + dx), 0, image.getWidth() - side),
                    Math.clamp(Math.round(y + dy), 0, image.getHeight() - side), side);
        }

        public Crop zoom(BufferedImage image, double factor, double pointerX, double pointerY) {
            int max = Math.min(image.getWidth(), image.getHeight());
            int size = Math.clamp(Math.round(side * factor), Math.min(max, 16), max);
            return new Crop(x, y, size).move(image, (side - size) * pointerX, (side - size) * pointerY);
        }
    }

    public static BufferedImage rotate(BufferedImage source) {
        var result = new BufferedImage(source.getHeight(), source.getWidth(), BufferedImage.TYPE_INT_ARGB);
        var g = result.createGraphics();
        try {
            g.translate(source.getHeight(), 0);
            g.rotate(Math.PI / 2);
            g.drawImage(source, 0, 0, null);
        } finally {
            g.dispose();
        }
        return result;
    }

    public static byte[] crop(BufferedImage source, Crop area) throws IOException {
        if (area.side <= 0 || area.x < 0 || area.y < 0
                || area.x > source.getWidth() - area.side || area.y > source.getHeight() - area.side)
            throw new IOException("Invalid crop.");
        var square = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        var g = square.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(source.getSubimage(area.x, area.y, area.side, area.side), 0, 0, SIZE, SIZE, null);
        } finally {
            g.dispose();
        }
        var bytes = new ByteArrayOutputStream();
        try (var output = new MemoryCacheImageOutputStream(bytes)) {
            if (!ImageIO.write(square, "png", output)) throw new IOException("Cannot encode PNG.");
        }
        if (bytes.size() > MAX_BYTES) throw new IOException("Image must not exceed 3 MiB.");
        return bytes.toByteArray();
    }
}
