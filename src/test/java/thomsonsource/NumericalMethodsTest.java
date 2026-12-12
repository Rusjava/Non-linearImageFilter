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
package thomsonsource;

import ThomsonSourcePhysics.ElectronBunch;
import ThomsonSourcePhysics.ThompsonSource;
import ThomsonSourcePhysics.LaserPulse;
import org.ejml.simple.SimpleMatrix;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Compares the Monte-Carlo emittance averaging with the deterministic
 * Gauss-Legendre integration. Since the Monte-Carlo method carries a
 * statistical error, the two results are required to agree to within a few
 * percent, which is still tight enough to catch systematic errors such as a
 * missing normalization factor.
 */
public class NumericalMethodsTest {

    /**
     * Relative tolerance for the Monte-Carlo versus deterministic comparison.
     */
    private static final double RELATIVE_TOLERANCE = 0.05;

    private ThompsonSource newSource() {
        ThompsonSource source = new ThompsonSource(new LaserPulse(), new ElectronBunch());
        source.seteSpread(true);
        // Enough samples to keep the Monte-Carlo statistical error small.
        source.setNpEmittance(200000);
        return source;
    }

    private static SimpleMatrix vec(double x, double y, double z) {
        return new SimpleMatrix(3, 1, true, new double[]{x, y, z});
    }

    @Test
    public void monteCarloFluxMatchesDeterministicIntegration() {
        ThompsonSource source = newSource();
        SimpleMatrix n = vec(0.0, 0.0, 1.0);
        SimpleMatrix v0 = vec(0.0, 0.0, 1.0);
        // Evaluate on the resonance so the flux is not exponentially small.
        double e = source.directionEnergy(n, v0);

        source.setIsMonteCarlo(true);
        double monteCarlo = source.directionFrequencyFluxSpreadMonteCarlo(n, v0, e);
        source.setIsMonteCarlo(false);
        double deterministic = source.directionFrequencyFluxSpreadIntegral(n, v0, e);

        assertTrue(Double.isFinite(deterministic) && deterministic > 0,
                "Deterministic integration failed to produce a positive flux");
        assertEquals(deterministic, monteCarlo,
                RELATIVE_TOLERANCE * Math.abs(deterministic) + 1e-12);
    }

    @Test
    public void monteCarloPolarizationMatchesDeterministicIntegration() throws InterruptedException {
        ThompsonSource source = newSource();
        SimpleMatrix n = vec(0.0, 0.0, 1.0);
        SimpleMatrix v0 = vec(0.0, 0.0, 1.0);
        double e = source.directionEnergy(n, v0);

        source.setIsMonteCarlo(true);
        double[] monteCarlo = source.directionFrequencyPolarizationSpreadMonteCarlo(n, v0, e);
        source.setIsMonteCarlo(false);
        double[] deterministic = source.directionFrequencyPolarizationSpreadIntegral(n, v0, e);

        assertTrue(Double.isFinite(deterministic[0]) && deterministic[0] > 0,
                "Deterministic integration failed to produce a positive intensity");
        // All Stokes parameters share the intensity scale, so compare each one
        // against the intensity-scaled tolerance.
        double scale = Math.abs(deterministic[0]);
        for (int i = 0; i < ThompsonSource.NUMBER_OF_POL_PARAM; i++) {
            assertEquals(deterministic[i], monteCarlo[i],
                    RELATIVE_TOLERANCE * scale + 1e-12);
        }
    }
}
