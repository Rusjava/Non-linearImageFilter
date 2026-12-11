# Non-linearImageFilter

Demonstration project for the non-linear Gaussian filtering of images.

The application loads or generates a grayscale image, applies 2D non-linear
diffusion (an edge-preserving Gaussian filter based on a Crank-Nicolson
alternating-direction-implicit scheme with a gradient-dependent diffusion
coefficient), and then segments the result into intracellular and
intercellular regions with summary statistics. Segmentation can be performed by
brightness thresholding or by Sobel or Canny edge detection (followed by a
border flood-fill to close edges into regions).

The user interface is built with JavaFX and FXML (editable in Scene Builder);
the numerical core is plain Java and independent of the UI toolkit.

## Requirements

- Java 26 or newer.

## Building

The project is built with Maven:

```sh
mvnw clean package
```

This produces:

- `target/Non-linearImageFilter.jar` - the application,
- `target/lib/` - the runtime dependencies (JavaFX, JCodec), referenced from
  the manifest `Class-Path`.

On Windows use `mvnw.cmd` instead of `mvnw`.

## Running

```sh
java -jar target/Non-linearImageFilter.jar
```

For the Russian interface, pass `ru` as the first argument:

```sh
java -jar target/Non-linearImageFilter.jar ru
```

## Editing the interface

The main window is defined by
`src/main/resources/NonLinearImageFilter/NonLinearImageFilter.fxml` and driven
by `NonLinearImageFilterController`. Open the FXML file in Gluon Scene Builder
to edit the layout visually.

Two CSS themes are bundled: `theme-light.css` and `theme-dark.css`. They can be
switched at run time from the `Options -> Theme` menu.

## Notes

- Video export writes H.264 MP4 using JCodec, replacing the obsolete Java
  Media Framework (JMF).
- The in-application help is rendered with a Swing `JTextPane` embedded in a
  JavaFX `SwingNode`, so the original HTML help is reused unchanged.
- The non-linear coefficient is the scale `sigma` of the gradient in the
  diffusion coefficient `D0 * f(|grad u|^2 / sigma^2)`; the configured
  non-linear function `f` (Lorentz or exponential) is applied uniformly,
  including on the boundary columns.
