"""
Compton (Thomson) laser-electron X-ray source physics, ported from the Java
ThomsonSource application.

This package is pure numpy/scipy and is independent of the OASYS/shadow4
runtime; the OASYS 2.0 integration lives in :mod:`compton.compton_light_source`
and the ``orangecontrib.compton`` widget package.
"""

from .electron_bunch import ElectronBunch, E, MC2
from .laser_pulse import LaserPulse, HC
from .integrator import AdaptiveLegendreGaussIntegrator, MaxCountExceeded
from .physics import ThompsonSource

__all__ = ["ElectronBunch", "LaserPulse", "ThompsonSource", "E", "MC2", "HC",
           "AdaptiveLegendreGaussIntegrator", "MaxCountExceeded"]
