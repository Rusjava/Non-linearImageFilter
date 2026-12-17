"""
Adaptive Gauss-Legendre integrator, ported from the Java
`AdaptiveLegendreGaussIntegrator`.

It recursively subdivides an interval only where the whole-interval and
two-half estimates disagree, so quadrature points concentrate around sharp
peaks. Pure numpy; no OASYS/shadow4 dependency.
"""

import numpy

__all__ = ["AdaptiveLegendreGaussIntegrator", "MaxCountExceeded"]


class MaxCountExceeded(Exception):
    """Raised when the maximum number of function evaluations is exceeded."""


# 15-point Gauss-Legendre nodes and weights on [-1, 1], computed once.
_GL_X, _GL_W = numpy.polynomial.legendre.leggauss(15)


class AdaptiveLegendreGaussIntegrator:
    """Adaptive 15-point Gauss-Legendre integrator.

    Parameters
    ----------
    relative_accuracy : float
        Relative accuracy of the result (default 1e-3, matching the Java app).
    absolute_accuracy : float
        Absolute accuracy of the result (default 1e-10).
    max_depth : int
        Maximum recursion depth (default 64).
    """

    def __init__(self, relative_accuracy=1e-3, absolute_accuracy=1e-15, max_depth=64):
        self.relative_accuracy = relative_accuracy
        self.absolute_accuracy = absolute_accuracy
        self.max_depth = max_depth

    def integrate(self, max_eval, func, a, b):
        """Integrates ``func`` over ``[a, b]``.

        ``max_eval`` bounds the total number of function evaluations, matching
        the Java ``MAXIMAL_NUMBER_OF_EVALUATIONS`` semantics.
        """
        self._eval_count = 0
        self._max_eval = max_eval
        self._func = func
        result = self._adaptive(a, b, 0)
        return result

    def _eval(self, x):
        if self._eval_count >= self._max_eval:
            raise MaxCountExceeded()
        self._eval_count += 1
        return self._func(x)

    def _gauss(self, a, b):
        """15-point Gauss-Legendre integral over [a, b]."""
        mid = 0.5 * (a + b)
        half = 0.5 * (b - a)
        s = 0.0
        for x_node, w in zip(_GL_X, _GL_W):
            s += w * self._eval(mid + half * x_node)
        return half * s

    def _adaptive(self, a, b, depth):
        if depth > self.max_depth:
            raise MaxCountExceeded()
        mid = 0.5 * (a + b)
        whole = self._gauss(a, b)
        half_sum = self._gauss(a, mid) + self._gauss(mid, b)
        error = abs(whole - half_sum)
        limit = max(self.absolute_accuracy, self.relative_accuracy * abs(half_sum))
        if error <= limit:
            return half_sum
        return self._adaptive(a, mid, depth + 1) + self._adaptive(mid, b, depth + 1)
