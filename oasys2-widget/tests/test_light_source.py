"""
Tests for :class:`compton.compton_light_source.ComptonLightSource`.

These require shadow4 (only available inside an OASYS 2.0 environment); they are
skipped otherwise. Run with ``python tests/test_light_source.py``.
"""

import os
import sys

import numpy

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))

try:
    from compton.compton_light_source import ComptonLightSource
    HAS_SHADOW4 = True
except ImportError:
    HAS_SHADOW4 = False


def test_light_source_beam():
    if not HAS_SHADOW4:
        print("SKIP: shadow4 not available in this environment")
        return
    src = ComptonLightSource(nrays=50, seed=1234567)
    beam = src.get_beam()
    rays = beam.get_rays()
    assert rays.shape == (50, 18)
    # positions in cm, wavenumber in cm^-1, ray index in column 11 (0-based).
    assert numpy.all(rays[:, 9] == 1.0)
    assert numpy.all(rays[:, 11] == numpy.arange(50) + 1)
    assert numpy.all(rays[:, 10] > 0)
    assert numpy.abs(numpy.linalg.norm(rays[:, 3:6], axis=1) - 1.0).max() < 1e-12


def test_to_python_code():
    if not HAS_SHADOW4:
        print("SKIP: shadow4 not available in this environment")
        return
    src = ComptonLightSource(nrays=50, seed=1234567)
    code = src.to_python_code()
    assert "ComptonLightSource" in code
    assert "get_beam" in code


if __name__ == "__main__":
    test_light_source_beam()
    test_to_python_code()
    print("OK: light-source tests passed")
