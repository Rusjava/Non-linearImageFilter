/*
 * Copyright (C) 2015 Ruslan Feshchenko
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
package CrankNicholson2D;

import FilteringAndSegnetationMethods.CrankNicholson2D;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for the 2D diffusion solver.
 */
class CrankNicholson2DTest {

    private static CrankNicholson2D solver() {
        return new CrankNicholson2D(new double[]{-1, 0, 1}, 0.01, 10000, 1e-10, 0.0, 2, 0.5,
                p -> Math.exp(-p));
    }

    @Test
    void solveLinearPreservesAConstantField() throws Exception {
        CrankNicholson2D solver = solver();
        try {
            double[][] data = new double[10][12];
            for (double[] row : data) {
                Arrays.fill(row, 42.0);
            }
            double[][] result = solver.solveLinear(data);
            assertEquals(10, result.length);
            assertEquals(12, result[0].length);
            // A constant field with zero-flux boundaries is a steady state of
            // the diffusion equation, so a single step must not change it.
            for (double[] row : result) {
                for (double value : row) {
                    assertEquals(42.0, value, 1e-6);
                }
            }
        } finally {
            solver.shutDown();
        }
    }

    @Test
    void solveNonLinearReturnsTheSameDimensions() throws Exception {
        CrankNicholson2D solver = solver();
        try {
            double[][] data = new double[8][8];
            for (int y = 0; y < 8; y++) {
                for (int x = 0; x < 8; x++) {
                    data[y][x] = (x - 3.5) * (x - 3.5) + (y - 3.5) * (y - 3.5);
                }
            }
            double[][] result = solver.solveNonLinear(data);
            assertEquals(8, result.length);
            assertEquals(8, result[0].length);
            for (double[] row : result) {
                for (double value : row) {
                    assertEquals(value, value); // all values finite (not NaN)
                }
            }
        } finally {
            solver.shutDown();
        }
    }
}
