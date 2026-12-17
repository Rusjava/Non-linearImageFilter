"""
numba-accelerated faithful ray sampler tests.

The numba path is an optional accelerator (numba may not be installed); it
reproduces the faithful *uniform-rejection* sampler (same as the Java
``getRay``) at ~10^3 rays/s, and is used to cross-check the vectorized
importance sampler in ``get_rays`` against the exact target distribution.

Run with ``python tests/test_numba.py``.
"""

import os
import sys

import numpy

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))

from compton import ElectronBunch, LaserPulse, ThompsonSource, E

try:
    from compton.physics import _HAS_NUMBA
except ImportError:
    _HAS_NUMBA = False


def _make_source(seed, e_spread=False):
    source = ThompsonSource(LaserPulse(), ElectronBunch(), seed=seed)
    n_axis = numpy.array([0.0, 0.0, 1.0])
    e_res = source.direction_energy(n_axis, n_axis)
    source.set_ray_ranges(0.0005, 0.0005, 0.9 * e_res, 1.1 * e_res)
    source.set_e_spread(e_spread)
    return source


def test_numba_ray_valid():
    if not _HAS_NUMBA:
        print("SKIP: numba not available")
        return
    source = _make_source(7)
    r = source.get_ray_numba()
    assert r.shape == (18,)
    assert numpy.abs(numpy.linalg.norm(r[3:6]) - 1.0) < 1e-12
    assert numpy.all(r[9] == 1.0)
    v = r[3:6]
    assert numpy.abs(numpy.dot(r[6:9], v)) < 1e-9
    assert numpy.abs(numpy.dot(r[15:18], v)) < 1e-9


def test_numba_matches_importance_sampler():
    if not _HAS_NUMBA:
        print("SKIP: numba not available")
        return
    # Cross-check: the numba uniform-rejection sampler (exact target) and the
    # vectorized importance sampler must produce the same energy distribution.
    n_numba = 2000
    source = _make_source(1)
    numba_rays = numpy.array([source.get_ray_numba() for _ in range(n_numba)])
    ek_n = numba_rays[:, 10] / (1e3 * E)

    vec_rays = _make_source(1).get_rays(20000)
    ek_v = vec_rays[:, 10] / (1e3 * E)

    assert abs(ek_n.mean() - ek_v.mean()) < 0.01 * ek_v.mean()
    # std within ~10% (importance sampler uses a Gaussian-in-energy proposal;
    # its envelope is kept conservative by the rejection reference).
    assert abs(ek_n.std() - ek_v.std()) < 0.10 * ek_v.std()


def test_numba_matches_importance_sampler_spread():
    if not _HAS_NUMBA:
        print("SKIP: numba not available")
        return
    # Same cross-check with the emittance spread enabled.  The spread broadens
    # and red-shifts the spectrum via the electron transverse-velocity angles;
    # the importance sampler must track the angle-dependent scattered energy
    # (and truncate those angles as the Java uniform rejection does) to
    # reproduce the faithful distribution.
    n_numba = 2000
    source = _make_source(1, e_spread=True)
    numba_rays = numpy.array([source.get_ray_numba() for _ in range(n_numba)])
    ek_n = numba_rays[:, 10] / (1e3 * E)

    vec_rays = _make_source(1, e_spread=True).get_rays(20000)
    ek_v = vec_rays[:, 10] / (1e3 * E)

    assert abs(ek_n.mean() - ek_v.mean()) < 0.01 * ek_v.mean()
    assert abs(ek_n.std() - ek_v.std()) < 0.10 * ek_v.std()


if __name__ == "__main__":
    test_numba_ray_valid()
    test_numba_matches_importance_sampler()
    test_numba_matches_importance_sampler_spread()
    print("OK: numba ray-sampler tests passed")
