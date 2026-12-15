/*
 * Copyright (C) 2026 Ruslan Feshchenko
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package NonLinearImageFilter;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.File;
import java.io.IOException;
import java.util.List;

import org.jcodec.api.awt.AWTSequenceEncoder;

/**
 * Encodes a sequence of grayscale pixel matrices into an MP4 video.
 *
 * <p>This replaces the previous Java Media Framework (JMF) based implementation,
 * which is obsolete and does not run on modern JDKs. JCodec's
 * {@link AWTSequenceEncoder} writes H.264 MP4 from {@link BufferedImage}
 * frames.</p>
 *
 * @author Ruslan Feshchenko
 * @version 4.0.1
 */
public final class ImagesToMovie {

    /**
     * Encodes the supplied images as an MP4 video.
     *
     * @param images    the frames to encode, as grayscale pixel matrices
     * @param output    destination file (an {@code .mp4} extension is appended if
     *                  missing)
     * @param frameRate frames per second
     * @param bitNumber the bit depth of the pixel values
     * @return true on success, false on failure
     */
    public boolean doIt(List<double[][]> images, File output, int frameRate, int bitNumber) {
        if (images == null || images.isEmpty()) {
            return false;
        }
        File target = ensureMp4Extension(output);
        double maxValue = (1L << bitNumber) - 1;
        AWTSequenceEncoder encoder = null;
        try {
            encoder = AWTSequenceEncoder.createSequenceEncoder(target, frameRate);
            for (double[][] data : images) {
                encoder.encodeImage(to8BitGray(data, maxValue));
            }
            return true;
        } catch (IOException e) {
            return false;
        } finally {
            if (encoder != null) {
                try {
                    encoder.finish();
                } catch (IOException ignored) {
                    // Finishing failed; the outcome is already reflected by the
                    // return value.
                }
            }
        }
    }

    /**
     * Ensures the destination file has an {@code .mp4} extension.
     */
    private static File ensureMp4Extension(File output) {
        String name = output.getName().toLowerCase();
        return name.endsWith(".mp4") ? output : new File(output.getAbsolutePath() + ".mp4");
    }

    /**
     * Converts a grayscale double matrix to an 8-bit RGB {@link BufferedImage},
     * scaling the values from {@code [0, maxValue]} to {@code [0, 1]} and
     * encoding them with the sRGB transfer function to match the on-screen
     * presentation.
     */
    private static BufferedImage to8BitGray(double[][] data, double maxValue) {
        int height = data.length;
        int width = data[0].length;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR);
        byte[] pixels = ((DataBufferByte) image.getRaster().getDataBuffer()).getData();
        double scale = maxValue > 0 ? 1.0 / maxValue : 0.0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double linear = Math.max(0.0, Math.min(1.0, data[y][x] * scale));
                int value = (int) Math.round(255.0 * ImageData.toSrgb(linear));
                int index = (y * width + x) * 3;
                pixels[index] = (byte) value;
                pixels[index + 1] = (byte) value;
                pixels[index + 2] = (byte) value;
            }
        }
        return image;
    }
}
