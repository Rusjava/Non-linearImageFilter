# OASYS 2.0 Compton Source

A laser-electron Compton (Thomson) X-ray source widget for
[OASYS 2.0](https://github.com/oasys-kit/oasys2), backed by
[shadow4](https://github.com/oasys-kit/shadow4).

This is a Python port of the Java `ThomsonSource` physics application
(`ThompsonSource.java`, `ElectronBunch.java`, `LaserPulse.java`,
`AdaptiveLegendreGaussIntegrator.java`). The physics is a faithful
transcription of the Java implementation, using

* `numpy` in place of EJML `SimpleMatrix`,
* `scipy.stats.qmc.Sobol` in place of `SobolSequenceGenerator`,
* `scipy.special.erfinv` in place of `Erf.erfInv`,
* a hand-ported adaptive 15-point Gauss-Legendre integrator.

The Monte-Carlo source uses a seeded `numpy.random.Generator` (instead of the
unseeded Java `ThreadLocalRandom`), so the rays are statistically, not
bitwise, equivalent to the Java output.

## Layout

```
compton/                         physics engine (pure numpy/scipy, no shadow4)
  electron_bunch.py              ElectronBunch (SI units)
  laser_pulse.py                 LaserPulse (SI units)
  integrator.py                  AdaptiveLegendreGaussIntegrator
  physics.py                     ThompsonSource (flux, Stokes, ray generation)
  compton_light_source.py        ComptonLightSource(S4LightSourceBase)
orangecontrib/compton/widgets/   the OWCompton OASYS 2.0 widget
tests/                           standalone regression tests
```

## Installation

Requires an OASYS 2.0 environment (Python 3.14, `oasys2`, `shadow4`).

```bash
pip install -e .
```

The widget then appears in the OASYS 2.0 canvas toolbox under
**Compton ⏵ Sources**.

## Usage

1. Drag the **Compton Source** widget onto the canvas.
2. Set the electron-bunch and laser-pulse parameters (General, Electron Beam,
   Laser tabs).
3. In the Ray Generation tab, set the photon-energy window around the on-axis
   scattered energy (the source is a peaked, quasi-monochromatic emitter, so
   the rejection sampler is only efficient inside a narrow window).
4. Click **Run Shadow4/Source**.

The output is a `ShadowData` carrying an `S4Beam`; connect it to a
**Shadow4 File Writer** widget to write HDF5 rays (`S4Beam.write_h5`), or to any
shadow4 optical element.

## Notes

* Ray generation uses the same rejection sampling as the Java app. With the
  emittance spread enabled (`Emittance spread = 1`) generation is much slower;
  for large ray counts prefer `0` (the default).
* The default electron energy (50 MeV) and laser photon energy (1.204 eV)
  produce an on-axis X-ray energy of about 46 keV; adjust the photon-energy
  window in the Ray Generation tab if you change these.

## License

GPL-3.0-or-later (same as the original Java sources).
