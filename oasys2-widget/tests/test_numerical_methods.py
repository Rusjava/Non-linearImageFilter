"""
Regression tests ported from ``src/test/java/thomsonsource/NumericalMethodsTest.java``.

They compare the Monte-Carlo emittance averaging with the deterministic
Gauss-Legendre integration. Since the Monte-Carlo method carries a statistical
error, the two results are required to agree to within a few percent, which is
still tight enough to catch systematic errors such as a missing normalization
factor.

Run directly with ``python tests/test_numerical_methods.py`` (no pytest needed).
"""

import os
import sys

import numpy

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))

from compton import ElectronBunch, LaserPulse, ThompsonSource

RELATIVE_TOLERANCE = 0.05


def _new_source():
    source = ThompsonSource(LaserPulse(), ElectronBunch(), seed=1234567)
    source.set_e_spread(True)
    # Enough samples to keep the Monte-Carlo statistical error small.
    source.set_np_emittance(30000)
    return source


def test_monte_carlo_flux_matches_deterministic_integration():
    source = _new_source()
    n = numpy.array([0.0, 0.0, 1.0])
    v0 = numpy.array([0.0, 0.0, 1.0])
    # Evaluate on the resonance so the flux is not exponentially small.
    e = source.direction_energy(n, v0)

    source.set_is_monte_carlo(True)
    monte_carlo = source.direction_frequency_flux_spread_monte_carlo(n, v0, e)
    source.set_is_monte_carlo(False)
    deterministic = source.direction_frequency_flux_spread_integral(n, v0, e)

    assert numpy.isfinite(deterministic) and deterministic > 0, \
        "Deterministic integration failed to produce a positive flux"
    assert abs(deterministic - monte_carlo) <= RELATIVE_TOLERANCE * abs(deterministic) + 1e-12, \
        "MC flux %.6e differs from deterministic %.6e" % (monte_carlo, deterministic)


def test_monte_carlo_polarization_matches_deterministic_integration():
    source = _new_source()
    n = numpy.array([0.0, 0.0, 1.0])
    v0 = numpy.array([0.0, 0.0, 1.0])
    e = source.direction_energy(n, v0)

    source.set_is_monte_carlo(True)
    monte_carlo = source.direction_frequency_polarization_spread_monte_carlo(n, v0, e)
    source.set_is_monte_carlo(False)
    deterministic = source.direction_frequency_polarization_spread_integral(n, v0, e)

    assert numpy.isfinite(deterministic[0]) and deterministic[0] > 0, \
        "Deterministic integration failed to produce a positive intensity"
    # All Stokes parameters share the intensity scale, so compare each one
    # against the intensity-scaled tolerance.
    scale = abs(deterministic[0])
    for i in range(ThompsonSource.NUMBER_OF_POL_PARAM):
        assert abs(deterministic[i] - monte_carlo[i]) <= RELATIVE_TOLERANCE * scale + 1e-12, \
            "Stokes[%d]: MC %.6e vs deterministic %.6e" % (i, monte_carlo[i], deterministic[i])


if __name__ == "__main__":
    test_monte_carlo_flux_matches_deterministic_integration()
    test_monte_carlo_polarization_matches_deterministic_integration()
    print("OK: numerical-method regression tests passed")
