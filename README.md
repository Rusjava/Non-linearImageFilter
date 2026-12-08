# Non-linearImageFilter

Demonstration project for the non-linear Gaussian filtering of images.

The application loads or generates a grayscale image, applies 2D non-linear
diffusion (an edge-preserving Gaussian filter based on a Crank-Nicolson
alternating-direction-implicit scheme with a gradient-dependent diffusion
coefficient), and then segments the result by thresholding into intracellular
and intercellular regions with summary statistics.

## Requirements

- Java 17 or newer.

## Building

The project is built with Maven:

```sh
mvnw clean package
```

This produces:

- `target/Non-linearImageFilter.jar` - the application,
- `target/lib/` - the runtime dependencies (JCodec), referenced from the
  manifest `Class-Path`.

On Windows use `mvnw.cmd` instead of `mvnw`.

## Running

```sh
java -jar target/Non-linearImageFilter.jar
```

For the Russian interface, pass `ru` as the first argument:

```sh
java -jar target/Non-linearImageFilter.jar ru
```

## Notes

- Video export writes H.264 MP4 using JCodec, replacing the obsolete Java
  Media Framework (JMF).
- The non-linear coefficient is the scale `sigma` of the gradient in the
  diffusion coefficient `D0 * f(|grad u|^2 / sigma^2)`; the configured
  non-linear function `f` (Lorentz or exponential) is applied uniformly,
  including on the boundary columns.
