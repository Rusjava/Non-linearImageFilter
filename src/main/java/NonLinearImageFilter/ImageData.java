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

import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.WritableRaster;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import javax.imageio.ImageIO;

import javafx.scene.image.WritableImage;
import javafx.scene.image.PixelWriter;

/**
 * Conversion helpers between grayscale pixel matrices and images.
 *
 * <p>The application stores every image as a {@code double[][]} matrix of
 * unsigned pixel values (the source of truth for the numerical core). This
 * class converts such matrices to JavaFX {@link WritableImage}s for display
 * and to AWT {@link BufferedImage}s for saving at the original bit depth, and
 * back from files for loading.</p>
 *
 * @author Ruslan Feshchenko
 * @version 1.0
 */
public final class ImageData {

    /** Gray color space. */
    public static final ColorSpace CS = ColorSpace.getInstance(ColorSpace.CS_GRAY);

    private ImageData() {
    }

    /**
     * Generates a test image: a bright square on a dark background with added
     * noise.
     *
     * @param param image parameters
     * @return the generated pixel matrix
     */
    public static double[][] generate(ImageParam param) {
        int xsize = param.xsize;
        int ysize = param.ysize;
        double[][] data = new double[ysize][xsize];
        for (int i = 0; i < ysize; i++) {
            boolean inside = Math.abs(i - ysize / 2 + 1) < param.scale * ysize / 2;
            for (int k = 0; k < xsize; k++) {
                double value = (inside && Math.abs(k - xsize / 2 + 1) < param.scale * xsize / 2)
                        ? 0.0
                        : param.signal;
                data[i][k] = value + Math.round(Math.random() * param.noise);
            }
        }
        return data;
    }

    /**
     * Loads a grayscale or RGB image from a file, converting it to a grayscale
     * pixel matrix normalised to the requested bit depth.
     *
     * @param file      the image file
     * @param bitNumber the target bit depth
     * @return the pixel matrix
     * @throws IOException when the image cannot be read
     */
    public static double[][] load(File file, int bitNumber) throws IOException {
        BufferedImage image = ImageIO.read(file);
        if (image == null) {
            throw new IOException("Unsupported image format: " + file);
        }
        return fromBufferedImage(image, bitNumber);
    }

    /**
     * Converts an AWT image to a grayscale pixel matrix normalised to the
     * requested bit depth.
     *
     * @param image     the source image
     * @param bitNumber the target bit depth
     * @return the pixel matrix
     */
    public static double[][] fromBufferedImage(BufferedImage image, int bitNumber) {
        int xsize = image.getWidth();
        int ysize = image.getHeight();
        int[] sampleSizes = image.getSampleModel().getSampleSize();
        int numSamples = sampleSizes.length;
        int numColorComp = image.getColorModel().getNumColorComponents();
        int size = xsize * ysize;

        // Use the larger of the requested bit depth and the actual sample size.
        for (int i = 0; i < numColorComp; i++) {
            bitNumber = Math.max(bitNumber, sampleSizes[i]);
        }
        int shift = bitNumber - Collections.max(Arrays.stream(sampleSizes).boxed().collect(Collectors.toList()));

        double[] dpix = new double[size * numSamples];
        image.getData().getPixels(0, 0, xsize, ysize, dpix);

        double[][] result = new double[ysize][xsize];
        if (image.getColorModel().getTransferType() == DataBuffer.TYPE_FLOAT
                || image.getColorModel().getTransferType() == DataBuffer.TYPE_INT) {
            double[] c = new double[numColorComp];
            double[] min = new double[numColorComp];
            double[] max = new double[numColorComp];
            for (int ia = 0; ia < numColorComp; ia++) {
                final int comp = ia;
                c[ia] = ((1L << sampleSizes[ia]) - 1);
                min[ia] = IntStream.range(0, dpix.length)
                        .filter(n -> n % numSamples == 0)
                        .mapToObj(n -> dpix[n + comp])
                        .min(Double::compare).orElse(0.0);
                max[ia] = IntStream.range(0, dpix.length)
                        .filter(n -> n % numSamples == 0)
                        .mapToObj(n -> dpix[n + comp])
                        .max(Double::compare).orElse(1.0);
                c[ia] = c[ia] / Math.max(max[ia] - min[ia], 1e-9);
            }
            for (int i = 0; i < size; i++) {
                double sum = 0;
                for (int j = 0; j < numColorComp; j++) {
                    sum += c[j] * (dpix[i * numSamples + j] - min[j]);
                }
                result[i / xsize][i % xsize] = Integer.divideUnsigned((int) Math.round(sum), numColorComp);
            }
        } else {
            for (int i = 0; i < size; i++) {
                long sum = 0;
                for (int j = 0; j < numColorComp; j++) {
                    sum += dpix[i * numSamples + j];
                }
                result[i / xsize][i % xsize] = (sum / numColorComp) << shift;
            }
        }
        return result;
    }

    /**
     * Converts a pixel matrix to an 8-bit {@link WritableImage} for display,
     * scaling the values from {@code [0, maxValue]} to {@code [0, 1]} and
     * encoding them with the sRGB transfer function so that linear-light
     * midtones are brightened to match the legacy Swing renderer.
     *
     * @param data     the pixel matrix
     * @param maxValue the value that maps to white
     * @return the displayable image
     */
    public static WritableImage toWritableImage(double[][] data, double maxValue) {
        int height = data.length;
        int width = data[0].length;
        WritableImage image = new WritableImage(width, height);
        PixelWriter writer = image.getPixelWriter();
        double scale = maxValue > 0 ? 1.0 / maxValue : 0.0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double linear = Math.max(0.0, Math.min(1.0, data[y][x] * scale));
                int v = (int) Math.round(255.0 * toSrgb(linear));
                int argb = 0xff000000 | (v << 16) | (v << 8) | v;
                writer.setArgb(x, y, argb);
            }
        }
        return image;
    }

    /**
     * Encodes a linear-light value in {@code [0, 1]} with the sRGB transfer
     * function defined by IEC 61966-2-1, matching the implicit gray-to-sRGB
     * conversion that Java2D applied when the legacy Swing renderer painted a
     * linear {@code CS_GRAY} image.
     *
     * @param linear the linear-light value in {@code [0, 1]}
     * @return the sRGB-encoded value in {@code [0, 1]}
     */
    static double toSrgb(double linear) {
        return linear <= 0.0031308
                ? 12.92 * linear
                : 1.055 * Math.pow(linear, 1.0 / 2.4) - 0.055;
    }

    /**
     * Returns the maximum (unsigned) pixel value in the matrix.
     *
     * @param data the pixel matrix
     * @return the maximum pixel value
     */
    public static long maxValue(double[][] data) {
        double max = 0;
        for (double[] row : data) {
            for (double value : row) {
                if (value > max) {
                    max = value;
                }
            }
        }
        return (long) max;
    }

    /**
     * Converts a pixel matrix to a grayscale {@link BufferedImage} at the given
     * bit depth, suitable for saving with {@link ImageIO}.
     *
     * @param data      the pixel matrix
     * @param bitNumber the bit depth
     * @return the image
     */
    public static BufferedImage toBufferedImage(double[][] data, int bitNumber) {
        int xsize = data[0].length;
        int ysize = data.length;
        ColorModel colorModel = new Int32ComponentColorModel(CS, new int[]{bitNumber},
                false, true, Transparency.OPAQUE, initializeDataBufferType(bitNumber));
        WritableRaster raster = colorModel.createCompatibleWritableRaster(xsize, ysize);
        int[] pixels = new int[xsize * ysize];
        for (int y = 0; y < ysize; y++) {
            for (int x = 0; x < xsize; x++) {
                pixels[y * xsize + x] = (int) Math.round(data[y][x]);
            }
        }
        raster.setPixels(0, 0, xsize, ysize, pixels);
        return new BufferedImage(colorModel, raster, true, null);
    }

    /**
     * Returns the AWT data-buffer type matching the given bit depth.
     *
     * @param bitNum the bit depth
     * @return the data-buffer type
     */
    public static int initializeDataBufferType(int bitNum) {
        switch (bitNum) {
            case 8:
                return DataBuffer.TYPE_BYTE;
            case 32:
                return DataBuffer.TYPE_INT;
            default:
                return DataBuffer.TYPE_USHORT;
        }
    }

    /**
     * A {@link ComponentColorModel} that fixes the handling of 32-bits-per-
     * sample images.
     */
    public static class Int32ComponentColorModel extends ComponentColorModel {

        public Int32ComponentColorModel(ColorSpace cs, int[] bits, boolean hasAlpha,
                boolean isAlphaPremultiplied, int transparency, int transferType) {
            super(cs, bits, hasAlpha, isAlphaPremultiplied, transparency, transferType);
        }

        @Override
        public float[] getNormalizedComponents(Object pixel, float[] normComponents, int normOffset) {
            int numComponents = getNumComponents();
            if (normComponents == null || normComponents.length < numComponents + normOffset) {
                normComponents = new float[numComponents + normOffset];
            }
            switch (transferType) {
                case DataBuffer.TYPE_INT:
                    int[] ipixel = (int[]) pixel;
                    for (int c = 0, nc = normOffset; c < numComponents; c++, nc++) {
                        normComponents[nc] = (float) ((ipixel[c] & 0xffffffffL)
                                / (double) ((1L << getComponentSize(c)) - 1));
                    }
                    break;
                default:
                    normComponents = super.getNormalizedComponents(pixel, normComponents, normOffset);
            }
            return normComponents;
        }

        @Override
        public int[] getUnnormalizedComponents(float[] normComponents, int normOffset,
                int[] components, int offset) {
            int numComponents = getNumComponents();
            if (components == null) {
                components = new int[offset + numComponents];
            }
            switch (transferType) {
                case DataBuffer.TYPE_INT:
                    if (hasAlpha() && isAlphaPremultiplied()) {
                        double normAlpha = normComponents[normOffset + getNumColorComponents()];
                        for (int i = 0; i < getNumColorComponents(); i++) {
                            components[offset + i] = (int) (normComponents[normOffset + i]
                                    * ((1L << getComponentSize(i)) - 1) * normAlpha + 0.5);
                        }
                        components[offset + getNumColorComponents()] = (int) (normAlpha
                                * ((1L << getComponentSize(getNumColorComponents())) - 1) + 0.5);
                    } else {
                        for (int i = 0; i < numComponents; i++) {
                            components[offset + i] = (int) (normComponents[normOffset + i]
                                    * ((1L << getComponentSize(i)) - 1) + 0.5);
                        }
                    }
                    break;
                default:
                    components = super.getUnnormalizedComponents(normComponents, normOffset, components, offset);
            }
            return components;
        }

        @Override
        public Object getDataElements(float[] normComponents, int normOffset, Object obj) {
            switch (transferType) {
                case DataBuffer.TYPE_INT:
                    int[] ipixel = (obj == null) ? new int[getNumComponents()] : (int[]) obj;
                    if (hasAlpha() && isAlphaPremultiplied()) {
                        double alpha = normComponents[getNumColorComponents() + normOffset];
                        for (int c = 0, nc = normOffset; c < getNumColorComponents(); c++, nc++) {
                            ipixel[c] = (int) (normComponents[nc] * alpha * ((1L << getComponentSize(c)) - 1) + 0.5);
                        }
                        ipixel[getNumColorComponents()] = (int) (alpha
                                * ((1L << getComponentSize(getNumColorComponents())) - 1) + 0.5);
                    } else {
                        for (int c = 0, nc = normOffset; c < getNumComponents(); c++, nc++) {
                            ipixel[c] = (int) (normComponents[nc] * ((1L << getComponentSize(c)) - 1) + 0.5);
                        }
                    }
                    return ipixel;
                default:
                    return super.getDataElements(normComponents, normOffset, obj);
            }
        }

        private int getRgbComponent(Object inData, int idx) {
            float[] norm = getNormalizedComponents(inData, null, 0);
            ColorSpace cs = getColorSpace();
            if (cs.getType() == ColorSpace.TYPE_GRAY) {
                return (int) (norm[0] * 255.0f + 0.5f);
            }
            float[] rgb = cs.toRGB(norm);
            return (int) (rgb[idx] * 255.0f + 0.5f);
        }

        @Override
        public int getRed(Object inData) {
            return transferType == DataBuffer.TYPE_INT ? getRgbComponent(inData, 0) : super.getRed(inData);
        }

        @Override
        public int getGreen(Object inData) {
            return transferType == DataBuffer.TYPE_INT ? getRgbComponent(inData, 1) : super.getGreen(inData);
        }

        @Override
        public int getBlue(Object inData) {
            return transferType == DataBuffer.TYPE_INT ? getRgbComponent(inData, 2) : super.getBlue(inData);
        }
    }
}
