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
package FilteringAndSegnetationMethods;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Edge-detection based segmentation algorithms (Sobel and Canny) operating on
 * the same grayscale {@code double[][]} representation used by the rest of the
 * application.
 *
 * <p>Both detectors produce a <em>binary edge map</em> rather than an
 * inside/outside region split. {@link #insideRegions(boolean[][])} converts an
 * edge map into a region mask by flood-filling from the image border (treating
 * edge pixels as barriers), so the result is compatible with the existing
 * intracellular/intercellular classification.</p>
 *
 * <p>Gradient magnitudes are normalised to {@code [0, maxValue]} using the
 * largest observed magnitude, so a threshold expressed in the same
 * {@code 0..maxValue} range as the pixel values (the dialog slider) selects
 * edges consistently regardless of the raw gradient scale.</p>
 *
 * @author Ruslan Feshchenko
 */
public final class Segmentation2D {

    private Segmentation2D() {
    }

    /**
     * Computes the Sobel gradient magnitude, normalised to {@code [0, maxValue]}.
     * The image border is handled by replicating the nearest interior pixel.
     * @param data
     * @param maxValue
     * @return 
     */
    public static double[][] sobelMagnitude(double[][] data, double maxValue) {
        int height = data.length;
        int width = data[0].length;
        double[][] magnitude = new double[height][width];
        double maxMagnitude = 0.0;
        for (int y = 0; y < height; y++) {
            int ym = Math.max(0, y - 1);
            int yp = Math.min(height - 1, y + 1);
            for (int x = 0; x < width; x++) {
                int xm = Math.max(0, x - 1);
                int xp = Math.min(width - 1, x + 1);
                double gx = (data[ym][xp] - data[ym][xm])
                        + 2.0 * (data[y][xp] - data[y][xm])
                        + (data[yp][xp] - data[yp][xm]);
                double gy = (data[ym][xm] - data[yp][xm])
                        + 2.0 * (data[ym][x] - data[yp][x])
                        + (data[ym][xp] - data[yp][xp]);
                double value = Math.hypot(gx, gy);
                magnitude[y][x] = value;
                if (value > maxMagnitude) {
                    maxMagnitude = value;
                }
            }
        }
        if (maxMagnitude > 0.0) {
            double scale = maxValue / maxMagnitude;
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    magnitude[y][x] *= scale;
                }
            }
        }
        return magnitude;
    }

    /**
     * Produces a binary Sobel edge map: a pixel is an edge when its normalised
     * gradient magnitude exceeds {@code threshold}.
     * @param data
     * @param maxValue
     * @return 
     */
    public static boolean[][] sobelEdges(double[][] data, double threshold, double maxValue) {
        double[][] magnitude = sobelMagnitude(data, maxValue);
        int height = data.length;
        int width = data[0].length;
        boolean[][] edges = new boolean[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                edges[y][x] = magnitude[y][x] > threshold;
            }
        }
        return edges;
    }

    /**
     * Produces a binary Canny edge map. The pipeline is: Sobel gradients,
     * non-maximum suppression, double thresholding and hysteresis. There is no
     * Gaussian pre-smoothing: the application expects images to have already
     * been denoised by linear/nonlinear diffusion before segmentation, and an
     * isotropic blur would re-blur the edges that diffusion preserves.
     * {@code highThreshold} and {@code lowThreshold} are expressed in the same
     * normalised {@code [0, maxValue]} range as the Sobel magnitudes.
     * @param data
     * @param highThreshold
     * @param lowThreshold
     * @param maxValue
     * @return 
     */
    public static boolean[][] cannyEdges(double[][] data, double highThreshold,
            double lowThreshold, double maxValue) {
        int height = data.length;
        int width = data[0].length;
        double[][] gx = new double[height][width];
        double[][] gy = new double[height][width];
        double[][] magnitude = new double[height][width];
        double maxMagnitude = 0.0;
        for (int y = 0; y < height; y++) {
            int ym = Math.max(0, y - 1);
            int yp = Math.min(height - 1, y + 1);
            for (int x = 0; x < width; x++) {
                int xm = Math.max(0, x - 1);
                int xp = Math.min(width - 1, x + 1);
                double dx = (data[ym][xp] - data[ym][xm])
                        + 2.0 * (data[y][xp] - data[y][xm])
                        + (data[yp][xp] - data[yp][xm]);
                double dy = (data[ym][xm] - data[yp][xm])
                        + 2.0 * (data[ym][x] - data[yp][x])
                        + (data[ym][xp] - data[yp][xp]);
                gx[y][x] = dx;
                gy[y][x] = dy;
                double value = Math.hypot(dx, dy);
                magnitude[y][x] = value;
                if (value > maxMagnitude) {
                    maxMagnitude = value;
                }
            }
        }

        if (maxMagnitude > 0.0) {
            double scale = maxValue / maxMagnitude;
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    magnitude[y][x] *= scale;
                }
            }
        }

        double[][] suppressed = nonMaxSuppression(magnitude, gx, gy);
        return hysteresis(suppressed, highThreshold, lowThreshold);
    }

    /**
     * Converts a binary edge map into an inside/outside region mask. Edge pixels
     * act as barriers; the exterior is flood-filled from the image border and
     * every remaining non-edge pixel is considered interior.
     * @param edges
     * @return 
     */
    public static boolean[][] insideRegions(boolean[][] edges) {
        int height = edges.length;
        int width = edges[0].length;
        boolean[][] exterior = new boolean[height][width];
        Deque<int[]> queue = new ArrayDeque<>();
        for (int x = 0; x < width; x++) {
            if (!edges[0][x] && !exterior[0][x]) {
                exterior[0][x] = true;
                queue.add(new int[] {0, x});
            }
            if (!edges[height - 1][x] && !exterior[height - 1][x]) {
                exterior[height - 1][x] = true;
                queue.add(new int[] {height - 1, x});
            }
        }
        for (int y = 0; y < height; y++) {
            if (!edges[y][0] && !exterior[y][0]) {
                exterior[y][0] = true;
                queue.add(new int[] {y, 0});
            }
            if (!edges[y][width - 1] && !exterior[y][width - 1]) {
                exterior[y][width - 1] = true;
                queue.add(new int[] {y, width - 1});
            }
        }
        int[] dx = {1, -1, 0, 0};
        int[] dy = {0, 0, 1, -1};
        while (!queue.isEmpty()) {
            int[] pixel = queue.poll();
            for (int d = 0; d < 4; d++) {
                int nx = pixel[1] + dx[d];
                int ny = pixel[0] + dy[d];
                if (nx >= 0 && nx < width && ny >= 0 && ny < height
                        && !edges[ny][nx] && !exterior[ny][nx]) {
                    exterior[ny][nx] = true;
                    queue.add(new int[] {ny, nx});
                }
            }
        }
        boolean[][] inside = new boolean[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                inside[y][x] = !edges[y][x] && !exterior[y][x];
            }
        }
        return inside;
    }

    /** Thins edges by keeping only local gradient maxima along the edge normal. */
    private static double[][] nonMaxSuppression(double[][] magnitude,
            double[][] gx, double[][] gy) {
        int height = magnitude.length;
        int width = magnitude[0].length;
        double a,b;
        double[][] result = new double[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double angle = Math.toDegrees(Math.atan2(gy[y][x], gx[y][x]));
                int direction;
                if ((angle >= -22.5 && angle < 22.5) || angle >= 157.5 || angle < -157.5) {
                    direction = 0; // horizontal gradient: compare left/right
                } else if ((angle >= 22.5 && angle < 67.5)
                        || (angle >= -157.5 && angle < -112.5)) {
                    direction = 1; // diagonal '/'
                } else if ((angle >= 67.5 && angle < 112.5)
                        || (angle >= -112.5 && angle < -67.5)) {
                    direction = 2; // vertical gradient: compare up/down
                } else {
                    direction = 3; // diagonal '\'
                }
                switch (direction) {
                    case 0 -> {
                        a = at(magnitude, x - 1, y);
                        b = at(magnitude, x + 1, y);
                    }
                    case 1 -> {
                        a = at(magnitude, x + 1, y - 1);
                        b = at(magnitude, x - 1, y + 1);
                    }
                    case 2 -> {
                        a = at(magnitude, x, y - 1);
                        b = at(magnitude, x, y + 1);
                    }
                    default -> {
                        a = at(magnitude, x - 1, y - 1);
                        b = at(magnitude, x + 1, y + 1);
                    }
                }
                result[y][x] = (magnitude[y][x] >= a && magnitude[y][x] >= b)
                        ? magnitude[y][x] : 0.0;
            }
        }
        return result;
    }

    /** Returns the value at {@code (x, y)}, clamping out-of-bounds coordinates. */
    private static double at(double[][] matrix, int x, int y) {
        int height = matrix.length;
        int width = matrix[0].length;
        int nx = Math.max(0, Math.min(width - 1, x));
        int ny = Math.max(0, Math.min(height - 1, y));
        return matrix[ny][nx];
    }

    /** Double threshold with hysteresis: keeps weak edges connected to strong ones. */
    private static boolean[][] hysteresis(double[][] magnitude, double high,
            double low) {
        int height = magnitude.length;
        int width = magnitude[0].length;
        boolean[][] strong = new boolean[height][width];
        boolean[][] weak = new boolean[height][width];
        Deque<int[]> queue = new ArrayDeque<>();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double value = magnitude[y][x];
                if (value >= high) {
                    strong[y][x] = true;
                    queue.add(new int[] {y, x});
                } else if (value >= low) {
                    weak[y][x] = true;
                }
            }
        }
        boolean[][] edges = new boolean[height][width];
        int[] dx = {-1, 0, 1, -1, 1, -1, 0, 1};
        int[] dy = {-1, -1, -1, 0, 0, 1, 1, 1};
        while (!queue.isEmpty()) {
            int[] pixel = queue.poll();
            int y = pixel[0];
            int x = pixel[1];
            if (edges[y][x]) {
                continue;
            }
            edges[y][x] = true;
            for (int d = 0; d < 8; d++) {
                int nx = x + dx[d];
                int ny = y + dy[d];
                if (nx >= 0 && nx < width && ny >= 0 && ny < height
                        && weak[ny][nx] && !edges[ny][nx]) {
                    queue.add(new int[] {ny, nx});
                }
            }
        }
        return edges;
    }
}
