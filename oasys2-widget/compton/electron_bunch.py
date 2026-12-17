"""
Electron bunch properties (SI units), ported from the Java `ElectronBunch`.

This module is pure Python/numpy and does not depend on the OASYS or shadow4
runtime, so it can be unit-tested standalone.
"""

import numpy

__all__ = ["ElectronBunch", "E", "MC2"]

# Elementary charge, C (CODATA 2019 exact value).
E = 1.602176634e-19

# Electron rest-mass energy, MeV.
MC2 = 0.5109989461


class ElectronBunch:
    """Electron bunch parameters and derived transverse quantities.

    All lengths are in metres, emittances in m*rad, and gamma is the
    relativistic factor.
    """

    def __init__(self, gamma=50 / MC2, number=0.2 / E * 1e-9, delgamma=1.25e-3,
                 length=0.0015, epsx=1e-6, epsy=1e-6, betax=0.02, betay=0.02,
                 shift=None):
        self.gamma = gamma
        self.number = number
        self.delgamma = delgamma
        self.length = length
        self.epsx = epsx
        self.epsy = epsy
        self.betax = betax
        self.betay = betay
        self.shift = numpy.zeros(3) if shift is None else numpy.array(shift, dtype=float)

    def clone(self):
        return ElectronBunch(self.gamma, self.number, self.delgamma, self.length,
                             self.epsx, self.epsy, self.betax, self.betay,
                             self.shift.copy())

    # ---- widths and angular spreads ----

    def get_x_width(self, z):
        return numpy.sqrt((self.betax + z * z / self.betax) * self.epsx / self.gamma)

    def get_x_width2(self, z):
        return (self.betax + z * z / self.betax) * self.epsx / self.gamma

    def get_x_spread(self):
        return numpy.sqrt(self.epsx / self.gamma / self.betax)

    def get_y_width(self, z):
        return numpy.sqrt((self.betay + z * z / self.betay) * self.epsy / self.gamma)

    def get_y_width2(self, z):
        return (self.betay + z * z / self.betay) * self.epsy / self.gamma

    def get_y_spread(self):
        return numpy.sqrt(self.epsy / self.gamma / self.betay)

    def get_width(self, z):
        return numpy.sqrt(self.get_x_width(z) * self.get_y_width(z))

    def get_width2(self, z):
        return numpy.sqrt(self.get_x_width2(z) * self.get_y_width2(z))

    def get_spread(self):
        return numpy.sqrt(self.get_x_spread() * self.get_y_spread())

    # ---- Gaussian angular distributions ----

    def angle_x_distribution(self, thetax):
        dpx = self.get_x_spread()
        return numpy.exp(-(thetax / dpx) ** 2) / dpx / numpy.sqrt(numpy.pi)

    def angle_y_distribution(self, thetay):
        dpy = self.get_y_spread()
        return numpy.exp(-(thetay / dpy) ** 2) / dpy / numpy.sqrt(numpy.pi)

    def angle_distribution(self, thetax, thetay):
        dpx = self.get_x_spread()
        dpy = self.get_y_spread()
        return numpy.exp(-(thetax / dpx) ** 2 - (thetay / dpy) ** 2) / dpx / dpy / numpy.pi
