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
package NonLinearImageFilter;

import FilteringAndSegnetationMethods.Segmentation2D;
import FilteringAndSegnetationMethods.CrankNicholson2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBuffer;
import java.io.BufferedReader;
import java.io.EOFException;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Formatter;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.ResourceBundle;
import java.util.Scanner;
import java.util.function.DoubleFunction;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.imageio.ImageIO;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.embed.swing.SwingNode;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.Separator;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.ImageView;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

/**
 * Controller for the JavaFX user interface.
 * @author Ruslan Feshchenko
 * @version 4.0.1
 */
public final class NonLinearImageFilterController {

    private static final Logger LOG = Logger.getLogger(NonLinearImageFilterController.class.getName());

    private static final int NUMPOINTS = 100;

    // Injected from the FXML file.
    @FXML private Spinner<Double> diffCoefSpinner;
    @FXML private Spinner<Double> nonlinearSpinner;
    @FXML private Spinner<Integer> nStepsSpinner;
    @FXML private Button imageButton;
    @FXML private Button filterButton;
    @FXML private ProgressBar progressBar;
    @FXML private CheckBox nonLinearCheckBox;
    @FXML private Button segmentButton;
    @FXML private MenuItem saveImageItem;
    @FXML private MenuItem saveImageDataItem;
    @FXML private MenuItem saveVideoItem;
    @FXML private MenuItem segmentMenuItem;
    @FXML private ImageView imageView;
    @FXML private BorderPane imagePane;
    @FXML private Slider imagesSlider;
    @FXML private Label bitNumberLabel;
    @FXML private Label processorsLabel;
    @FXML private Label threadsLabel;
    @FXML private Label excTimeLabel;
    @FXML private RadioMenuItem themeLightItem;
    @FXML private RadioMenuItem themeDarkItem;
    @FXML private ToggleGroup themeGroup;

    // Application state.
    private final ImageParam imageParam = new ImageParam();
    private final ResourceBundle bundle = ResourceBundle.getBundle("NonLinearImageFilter/Bundle");
    private final List<double[][]> dataList = new ArrayList<>();
    private double[][] maskdata;
    private Scene scene;

    private int threadNumber = Runtime.getRuntime().availableProcessors();
    private int columnNumber = 7;
    private final int segxsize = 480;
    private final int segysize = 320;
    private double precision = 1e-10;
    private double diffCoef = 0.3;
    private double nonLinearCoef = 500;
    private double anisotropy;
    private double iterationCoefficient = 0.5;
    private boolean working;
    private boolean adjustingSlider;
    private int funcIndex;
    private CrankNicholson2D comp;
    private Task<Void> worker;

    private int frameRate = 10;
    private final int[] bitnesses = {8, 16, 32};
    private final double[] nonLinearCoefs = {30, 1e4, 1e8};
    private File imageRFile;
    private File videoWFile;
    private File textRFile;

    private final DoubleFunction<Double>[] funcs =
            new DoubleFunction[]{p -> 1 / (1 + p), p -> Math.exp(-p)};

    @FXML
    private void initialize() {
        diffCoefSpinner.setValueFactory(new SpinnerValueFactory.DoubleSpinnerValueFactory(0.0, 10.0, 0.3, 0.1));
        nonlinearSpinner.setValueFactory(new SpinnerValueFactory.DoubleSpinnerValueFactory(
                1.0, Math.pow(2, 32) - 1, 500.0, 1.0));
        nStepsSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 1000, 10, 1));

        imagesSlider.setDisable(true);
        imageButton.setDisable(false);

        // Allow the slider to stretch vertically so it fills its pane (the
        // BorderPane center resizes it to match the image pane's height).
        imagesSlider.setMaxHeight(Double.MAX_VALUE);

        // Scale the image to fit its pane while preserving the aspect ratio.
        // A plain fitWidth/fitHeight binding creates a circular layout
        // dependency (the pane sizes to the image and vice versa), so the fit
        // size is computed explicitly from the pane size instead.
        imageView.setPreserveRatio(true);
        imageView.setSmooth(true);
        imagePane.setMinSize(0, 0);
        imagePane.widthProperty().addListener((obs, oldVal, newVal) -> fitImage());
        imagePane.heightProperty().addListener((obs, oldVal, newVal) -> fitImage());
        imageView.imageProperty().addListener((obs, oldVal, newVal) -> fitImage());

        imagesSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (!adjustingSlider && !dataList.isEmpty()) {
                updateImagePanel(newVal.intValue());
            }
        });

        themeLightItem.setSelected(true);

        processorsLabel.setText(bundle.getString("NonLinearImageFilter.jLabelProcessors.text") + threadNumber);
        threadsLabel.setText(bundle.getString("NonLinearImageFilter.jLabelThreads.text") + threadNumber);
        bitNumberLabel.setText(bundle.getString("NonLinearImageFilter.jLabelBitNumber.text") + imageParam.bitNumber);
        excTimeLabel.setText(bundle.getString("NonLinearImageFilter.jLabelExcTime.text"));
        disableElements();
    }

    /**
     * Stores the scene so that the CSS theme can be switched.
     *
     * @param scene the scene
     */
    void setScene(Scene scene) {
        this.scene = scene;
    }

    // ------------------------------------------------------------------
    // Menu handlers
    // ------------------------------------------------------------------

    @FXML
    private void onInitialize(ActionEvent event) {
        List<String> choices = List.of(
                bundle.getString("GENERATE OPTION"),
                bundle.getString("FROM FILE OPTION"),
                bundle.getString("FROM TEXT FILE OPTION"));
        ChoiceDialog<String> dialog = new ChoiceDialog<>(choices.get(0), choices);
        dialog.setTitle(bundle.getString("IMAGE SOURCE DIALOG TITLE"));
        dialog.setHeaderText(bundle.getString("IMAGE SOURCE DIALOG TITLE"));
        dialog.showAndWait().ifPresent(choice -> {
            double[][] data = null;
            if (choice.equals(choices.get(0))) {
                data = ImageData.generate(imageParam);
            } else if (choice.equals(choices.get(1))) {
                data = chooseAndLoadImage();
            } else {
                data = chooseAndLoadTextImage();
            }
            if (data != null) {
                dataList.clear();
                dataList.add(data);
                updateImagePanel(0);
                enableElements();
            }
        });
    }

    @FXML
    private void onFilter(ActionEvent event) {
        if (working) {
            if (worker != null) {
                worker.cancel(true);
            }
            return;
        }
        if (dataList.isEmpty()) {
            return;
        }
        int nSteps = nStepsSpinner.getValue();
        diffCoef = diffCoefSpinner.getValue();
        nonLinearCoef = nonlinearSpinner.getValue();
        boolean nonLinear = nonLinearCheckBox.isSelected();

        comp = new CrankNicholson2D(new double[]{-1, 0, 1}, diffCoef, nonLinearCoef,
                precision, anisotropy, threadNumber, iterationCoefficient,
                funcs[funcIndex]);

        progressBar.setProgress(0);
        working = true;
        filterButton.setText(bundle.getString("NonLinearImageFilter.jButtonStart.alttext"));
        imageButton.setDisable(true);

        worker = new Task<>() {
            @Override
            protected Void call() throws Exception {
                long t1 = System.nanoTime();
                for (int i = 0; i < nSteps; i++) {
                    if (isCancelled()) {
                        return null;
                    }
                    double[][] current = nonLinear
                            ? comp.solveNonLinear(dataList.get(dataList.size() - 1))
                            : comp.solveLinear(dataList.get(dataList.size() - 1));
                    dataList.add(current);
                    final int step = i;
                    Platform.runLater(() -> {
                        updateImagePanel(dataList.size() - 1);
                        progressBar.setProgress((step + 1.0) / nSteps);
                    });
                }
                long elapsed = System.nanoTime() - t1;
                Platform.runLater(() -> excTimeLabel.setText(
                        bundle.getString("NonLinearImageFilter.jLabelExcTime.text")
                        + String.format(Locale.US, " %.1f ms", elapsed / 1e6)));
                return null;
            }
        };
        worker.setOnSucceeded(e -> finishFiltering());
        worker.setOnCancelled(e -> finishFiltering());
        worker.setOnFailed(e -> {
            LOG.log(Level.SEVERE, "Filtering failed", worker.getException());
            showError(bundle.getString("ERROR DIALOG"), bundle.getString("ERROR DIALOG"));
            finishFiltering();
        });
        Thread thread = new Thread(worker, "image-filter");
        thread.setDaemon(true);
        thread.start();
    }

    private void finishFiltering() {
        working = false;
        filterButton.setText(bundle.getString("NonLinearImageFilter.jButtonStart.text"));
        imageButton.setDisable(false);
        if (comp != null) {
            comp.shutDown();
        }
        // Show the last image of the sequence.
        updateImagePanel(dataList.size() - 1);
    }

    @FXML
    private void onImageOptions(ActionEvent event) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(bundle.getString("IMAGE GENERATOR PARAMETERS DIALOG"));
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        Spinner<Integer> xsize = intSpinner(imageParam.xsize, 2, 10000);
        Spinner<Integer> ysize = intSpinner(imageParam.ysize, 2, 10000);
        Spinner<Integer> noise = intSpinner(imageParam.bitNumber - 2, 1, imageParam.bitNumber - 1);
        Spinner<Integer> signal = intSpinner(imageParam.bitNumber - 1, 1, imageParam.bitNumber);
        Spinner<Double> scale = doubleSpinner(imageParam.scale, 0.1, 1.0, 0.05);
        Spinner<Integer> column = intSpinner(columnNumber, 1, 15);
        ComboBox<Integer> bitMenu = new ComboBox<>();
        bitMenu.getItems().addAll(8, 16, 32);
        bitMenu.setValue(imageParam.bitNumber);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));
        grid.add(new Label(bundle.getString("IMAGE WIDTH")), 0, 0);
        grid.add(xsize, 1, 0);
        grid.add(new Label(bundle.getString("IMAGE HEIGHT")), 0, 1);
        grid.add(ysize, 1, 1);
        grid.add(new Label(bundle.getString("NOISE")), 0, 2);
        grid.add(noise, 1, 2);
        grid.add(new Label(bundle.getString("SIGNAL")), 0, 3);
        grid.add(signal, 1, 3);
        grid.add(new Label(bundle.getString("SCALE")), 0, 4);
        grid.add(scale, 1, 4);
        grid.add(new Label(bundle.getString("BIT_NUMBER")), 0, 5);
        grid.add(bitMenu, 1, 5);
        grid.add(new Label(bundle.getString("COLUMN_NUMBER")), 0, 6);
        grid.add(column, 1, 6);
        dialog.getDialogPane().setContent(grid);

        dialog.showAndWait().ifPresent(button -> {
            if (button == ButtonType.OK) {
                imageParam.xsize = xsize.getValue();
                imageParam.ysize = ysize.getValue();
                imageParam.noise = (long) Math.pow(2, noise.getValue());
                imageParam.signal = (long) Math.pow(2, signal.getValue());
                imageParam.scale = scale.getValue();
                imageParam.bitNumber = bitMenu.getValue();
                columnNumber = column.getValue();
                bitNumberLabel.setText(bundle.getString("NonLinearImageFilter.jLabelBitNumber.text")
                        + imageParam.bitNumber);
            }
        });
    }

    @FXML
    private void onFilterOptions(ActionEvent event) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(bundle.getString("NonLinearImageFilter.FilterOptions.title"));
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        Spinner<Double> precisionField = new Spinner<>(new SpinnerValueFactory.DoubleSpinnerValueFactory(
                1e-10, 1e-2, precision, 1e-10));
        precisionField.setEditable(true);
        Spinner<Double> anisotropyField = doubleSpinner(anisotropy, 0.0, 1.0, 0.05);
        Spinner<Integer> threadField = intSpinner(threadNumber, 1, 10);
        Spinner<Double> iterField = doubleSpinner(iterationCoefficient, 0.0, 1.0, 0.05);
        ComboBox<String> funcBox = new ComboBox<>();
        funcBox.getItems().addAll(bundle.getString("FUNCTION 1"), bundle.getString("FUNCTION 2"));
        funcBox.setValue(bundle.getString("FUNCTION 1"));

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jTextFieldPrecision.text")), 0, 0);
        grid.add(precisionField, 1, 0);
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jTextFieldAnisotropy.text")), 0, 1);
        grid.add(anisotropyField, 1, 1);
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jTextFieldThreadNumber.text")), 0, 2);
        grid.add(threadField, 1, 2);
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jTextFieldIterCoef.text")), 0, 3);
        grid.add(iterField, 1, 3);
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jComboBoxFunc.text")), 0, 4);
        grid.add(funcBox, 1, 4);
        dialog.getDialogPane().setContent(grid);

        dialog.showAndWait().ifPresent(button -> {
            if (button == ButtonType.OK) {
                precision = precisionField.getValue();
                anisotropy = anisotropyField.getValue();
                threadNumber = threadField.getValue();
                iterationCoefficient = iterField.getValue();
                funcIndex = funcBox.getSelectionModel().getSelectedIndex();
                threadsLabel.setText(bundle.getString("NonLinearImageFilter.jLabelThreads.text") + threadNumber);
            }
        });
    }

    @FXML
    private void onSegment(ActionEvent event) {
        if (dataList.isEmpty()) {
            return;
        }
        double[][] data0 = dataList.get(currentImageIndex());
        long maxImageValue = ImageData.maxValue(data0);
        showSegmentationDialog(data0, (double) Math.max(1, maxImageValue));
    }

    @FXML
    private void onLoadAndSegment(ActionEvent event) {
        if (maskdata == null) {
            showError(bundle.getString("NO MASK DIALOG TITLE"), bundle.getString("NO MASK DIALOG"));
            return;
        }
        File file = chooseFile(false, bundle.getString("IMAGE TEXT LOAD DIALOG TITLE"), textFilters(), textRFile);
        if (file == null) {
            return;
        }
        textRFile = file;
        double[][] pixelData = readDataImageFile(file, columnNumber, imageParam);
        if (pixelData == null) {
            return;
        }
        if (maskdata.length != pixelData.length || maskdata[0].length != pixelData[0].length) {
            showError(bundle.getString("NO MASK DIALOG TITLE"), bundle.getString("NO MASK DIALOG"));
            return;
        }
        showMaskStatistics(pixelData);
    }

    @FXML
    private void onSaveImage(ActionEvent event) {
        if (dataList.isEmpty()) {
            return;
        }
        saveImageWithDialog(dataList.get(currentImageIndex()));
    }

    @FXML
    private void onSaveImageData(ActionEvent event) {
        if (dataList.isEmpty()) {
            return;
        }
        File file = chooseFile(true, bundle.getString("TEXT SAVE DIALOG TITLE"), textFilters(), textRFile);
        if (file == null) {
            return;
        }
        textRFile = file;
        saveDataFile(file, dataList.get(currentImageIndex()));
    }

    @FXML
    private void onSaveVideo(ActionEvent event) {
        if (dataList.isEmpty()) {
            return;
        }
        TextInputDialog rateDialog = new TextInputDialog(Integer.toString(frameRate));
        rateDialog.setTitle(bundle.getString("VIDEO SAVE DIALOG TITLE"));
        rateDialog.setHeaderText(bundle.getString("FRAME RATE LABEL"));
        rateDialog.setContentText(bundle.getString("FRAME RATE LABEL"));
        int rate = frameRate;
        try {
            String value = rateDialog.showAndWait().orElse(null);
            if (value == null) {
                return;
            }
            rate = Math.max(1, Math.min(100, Integer.parseInt(value.trim())));
        } catch (NumberFormatException ex) {
            rate = frameRate;
        }

        File file = chooseFile(true, bundle.getString("VIDEO SAVE DIALOG TITLE"), videoFilters(), videoWFile);
        if (file == null) {
            return;
        }
        videoWFile = file;
        frameRate = rate;

        Task<Boolean> task = new Task<>() {
            @Override
            protected Boolean call() {
                return new ImagesToMovie().doIt(dataList, videoWFile, frameRate, imageParam.bitNumber);
            }
        };
        task.setOnFailed(e -> showError(bundle.getString("IO SAVE ERROR DIALOG TITLE"),
                bundle.getString("IO ERROR DIALOG")));
        task.setOnSucceeded(e -> {
            if (!Boolean.TRUE.equals(task.getValue())) {
                showError(bundle.getString("IO SAVE ERROR DIALOG TITLE"), bundle.getString("IO ERROR DIALOG"));
            }
        });
        Thread thread = new Thread(task, "video-export");
        thread.setDaemon(true);
        thread.start();
    }

    @FXML
    private void onLoadImageData(ActionEvent event) {
        double[][] data = chooseAndLoadTextImage();
        if (data != null) {
            dataList.clear();
            dataList.add(data);
            updateImagePanel(0);
            enableElements();
        }
    }

    @FXML
    private void onExit(ActionEvent event) {
        Platform.exit();
    }

    @FXML
    private void onThemeLight(ActionEvent event) {
        if (scene != null) {
            scene.getStylesheets().remove(NonLinearImageFilterApp.DARK_THEME);
            scene.getStylesheets().add(NonLinearImageFilterApp.LIGHT_THEME);
        }
    }

    @FXML
    private void onThemeDark(ActionEvent event) {
        if (scene != null) {
            scene.getStylesheets().remove(NonLinearImageFilterApp.LIGHT_THEME);
            scene.getStylesheets().add(NonLinearImageFilterApp.DARK_THEME);
        }
    }

    @FXML
    private void onHelp(ActionEvent event) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle(bundle.getString("HELP TITLE"));
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        SwingNode swingNode = new SwingNode();
        SwingUtilities.invokeLater(() -> {
            JTextPane textPane = new JTextPane();
            textPane.setEditable(false);
            try {
                textPane.setPage(NonLinearImageFilterController.class.getResource(
                        "/nonlinearimagefilterhelp/NonLinearImageFilterHelp.html"));
            } catch (IOException ex) {
                textPane.setText(bundle.getString("IO HELP ERROR DIALOG"));
            }
            swingNode.setContent(new JScrollPane(textPane));
        });

        dialog.getDialogPane().setContent(swingNode);
        dialog.getDialogPane().setPrefSize(620, 480);
        dialog.showAndWait();
    }

    @FXML
    private void onAbout(ActionEvent event) {
        String version = getClass().getPackage().getImplementationVersion();
        if (version == null) {
            version = "4.0.1";
        }

        Label nameLabel = new Label(bundle.getString("NonLinearImageFilter.title"));
        nameLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 15px;");
        Label versionLabel = new Label(bundle.getString("ABOUT VERSION") + " " + version);
        Label authorLabel = new Label(bundle.getString("ABOUT AUTHOR") + " Ruslan Feshchenko");
        Label licenseLabel = new Label(bundle.getString("ABOUT LICENSE"));
        licenseLabel.setWrapText(true);
        Hyperlink licenseLink = new Hyperlink("https://www.gnu.org/licenses/");
        licenseLink.setOnAction(e -> {
            try {
                java.awt.Desktop.getDesktop().browse(new java.net.URI("https://www.gnu.org/licenses/"));
            } catch (Exception ex) {
                // The link text is still shown if the browser cannot be opened.
            }
        });

        VBox content = new VBox(8, nameLabel, versionLabel, authorLabel,
                new Separator(), licenseLabel, licenseLink);
        content.setPadding(new Insets(16));

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(bundle.getString("ABOUT"));
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait();
    }

    // ------------------------------------------------------------------
    // Image loading / saving
    // ------------------------------------------------------------------

    private double[][] chooseAndLoadImage() {
        File file = chooseFile(false, bundle.getString("IMAGE LOAD DIALOG TITLE"), imageFilters(), imageRFile);
        if (file == null) {
            return null;
        }
        try {
            imageRFile = file;
            BufferedImage image = ImageIO.read(file);
            if (image == null) {
                showError(bundle.getString("IO ERROR DIALOG TITLE"), bundle.getString("IO ERROR DIALOG"));
                return null;
            }
            int type = image.getColorModel().getColorSpace().getType();
            if (type != java.awt.color.ColorSpace.TYPE_GRAY && type != java.awt.color.ColorSpace.TYPE_RGB) {
                showError(bundle.getString("NOTGRAYSCALE DIALOG TITLE"), bundle.getString("NOTGRAYSCALE DIALOG"));
                return null;
            }
            return ImageData.fromBufferedImage(image, imageParam.bitNumber);
        } catch (IOException ex) {
            showError(bundle.getString("IO ERROR DIALOG TITLE"), bundle.getString("IO ERROR DIALOG"));
            return null;
        }
    }

    private double[][] chooseAndLoadTextImage() {
        File file = chooseFile(false, bundle.getString("IMAGE TEXT LOAD DIALOG TITLE"), textFilters(), textRFile);
        if (file == null) {
            return null;
        }
        textRFile = file;
        return readDataImageFile(file, columnNumber, imageParam);
    }

    /**
     * Reads a text image file produced by MICA.
     *
     * <p>If the file's dimensions do not match the requested size, the user is
     * asked whether to adjust the size; on confirmation the dimensions are
     * updated and the file is read again.</p>
     */
    private double[][] readDataImageFile(File file, int column, ImageParam ipar) {
        int maxrow = 0;
        int maxcolumn = 0;
        while (true) {
            double[][] pixelData = new double[ipar.ysize][ipar.xsize];
            try (BufferedReader stream = new BufferedReader(new FileReader(file))) {
                String line = stream.readLine();
                if (line == null || line.isEmpty()) {
                    throw new EOFException("The line is empty or null");
                }
                for (int i = 0; i < ipar.ysize; i++) {
                    for (int j = 0; j < ipar.xsize; j++) {
                        line = stream.readLine();
                        if (line == null || line.isEmpty()) {
                            throw new EOFException("The line is empty or null");
                        }
                        try (Scanner scan = new Scanner(line)) {
                            scan.useLocale(Locale.US);
                            int row = scan.nextInt();
                            maxrow = Math.max(maxrow, row);
                            int col = scan.nextInt();
                            maxcolumn = Math.max(maxcolumn, col);
                            for (int k = 0; k < column; k++) {
                                pixelData[i][j] = scan.nextDouble();
                            }
                        } catch (NoSuchElementException e) {
                            throw new IOException(e);
                        }
                    }
                }
                // The file may be larger than the requested image size.
                if (maxrow + 1 > ipar.ysize || maxcolumn + 1 > ipar.xsize) {
                    throw new EOFException("The image size is larger than specified");
                }
                return pixelData;
            } catch (EOFException ex) {
                if (!showConfirm(bundle.getString("EOF ERROR DIALOG"),
                        bundle.getString("EOF ERROR DIALOG TITLE"))) {
                    return null;
                }
                ipar.ysize = maxrow + 1;
                ipar.xsize = maxcolumn + 1;
            } catch (IOException ex) {
                showError(bundle.getString("IO ERROR DIALOG TITLE"), bundle.getString("IO ERROR DIALOG"));
                return null;
            }
        }
    }

    private void saveImageFile(File file, double[][] data, int bitNumber) {
        try {
            BufferedImage image = ImageData.toBufferedImage(data, bitNumber);
            if (bitNumber == 32) {
                image = toFloatImage(image);
            }
            String type = extension(file);
            ImageIO.write(image, type, file);
        } catch (IOException ex) {
            showError(bundle.getString("IO SAVE ERROR DIALOG TITLE"), bundle.getString("IO ERROR DIALOG"));
        }
    }

    /**
     * Prompts for a destination and saves the pixel matrix as an image file.
     */
    private void saveImageWithDialog(double[][] data) {
        File file = chooseFile(true, bundle.getString("IMAGE SAVE DIALOG TITLE"), imageFilters(), imageRFile);
        if (file == null) {
            return;
        }
        imageRFile = file;
        saveImageFile(file, data, imageParam.bitNumber);
    }

    /**
     * Converts a 32-bit image to a float-transfer-type image that the TIFF
     * writer accepts.
     */
    private static BufferedImage toFloatImage(BufferedImage image) {
        int xsize = image.getWidth();
        int ysize = image.getHeight();
        java.awt.image.ColorModel cm = new ImageData.Int32ComponentColorModel(
                image.getColorModel().getColorSpace(), new int[]{32},
                false, true, java.awt.Transparency.OPAQUE, DataBuffer.TYPE_FLOAT);
        java.awt.image.WritableRaster raster = cm.createCompatibleWritableRaster(xsize, ysize);
        double[] pixels = new double[xsize * ysize];
        image.getData().getPixels(0, 0, xsize, ysize, pixels);
        raster.setPixels(0, 0, xsize, ysize, pixels);
        return new BufferedImage(cm, raster, true, null);
    }

    private void saveDataFile(File file, double[][] data) {
        try (PrintWriter writer = new PrintWriter(new FileWriter(file, false))) {
            Formatter formatter = new Formatter();
            for (int i = 0; i < data.length; i++) {
                for (int j = 0; j < data[0].length; j++) {
                    formatter.format(Locale.US, "%d %d %.10f%n", i, j, data[i][j]);
                }
            }
            writer.print(formatter);
        } catch (IOException ex) {
            showError(bundle.getString("IO ERROR DIALOG TITLE"), bundle.getString("IO ERROR DIALOG"));
        }
    }

    // ------------------------------------------------------------------
    // Image display
    // ------------------------------------------------------------------

    private int currentImageIndex() {
        return dataList.isEmpty() ? 0 : (int) imagesSlider.getValue();
    }

    /**
     * Scales the displayed image to fit the pane, preserving the aspect ratio.
     */
    private void fitImage() {
        Image image = imageView.getImage();
        double width = imagePane.getWidth();
        double height = imagePane.getHeight();
        if (image == null || width <= 0 || height <= 0) {
            return;
        }
        double scale = Math.min(width / image.getWidth(), height / image.getHeight());
        imageView.setFitWidth(image.getWidth() * scale);
        imageView.setFitHeight(image.getHeight() * scale);
    }

    private void updateImagePanel(int index) {
        if (dataList.isEmpty()) {
            return;
        }
        double[][] data = dataList.get(index);
        double maxValue = Math.pow(2, imageParam.bitNumber) - 1;
        WritableImage image = ImageData.toWritableImage(data, maxValue);
        imageView.setImage(image);
        adjustingSlider = true;
        imagesSlider.setMin(0);
        imagesSlider.setMax(Math.max(0, dataList.size() - 1));
        imagesSlider.setValue(index);
        adjustingSlider = false;
    }

    private void enableElements() {
        if (!dataList.isEmpty()) {
            filterButton.setDisable(false);
            imagesSlider.setDisable(false);
            segmentButton.setDisable(false);
            saveImageItem.setDisable(false);
            saveImageDataItem.setDisable(false);
            saveVideoItem.setDisable(false);
            segmentMenuItem.setDisable(false);
        }
        imageButton.setDisable(false);
    }

    private void disableElements() {
        filterButton.setDisable(true);
        segmentButton.setDisable(true);
        imagesSlider.setDisable(true);
        saveImageItem.setDisable(true);
        saveImageDataItem.setDisable(true);
        saveVideoItem.setDisable(true);
        segmentMenuItem.setDisable(true);
    }

    // ------------------------------------------------------------------
    // Segmentation
    // ------------------------------------------------------------------

    private void showSegmentationDialog(double[][] data0, double posmax) {
        Slider maskSlider = new Slider(0, posmax, posmax / 2);
        maskSlider.setShowTickMarks(true);
        maskSlider.setShowTickLabels(true);

        final double[][][] segmented = new double[3][][];

        ImageView maskImage = new ImageView();
        ImageView intraImage = new ImageView();
        ImageView interImage = new ImageView();
        maskImage.setFitWidth(segxsize);
        maskImage.setFitHeight(segysize);
        intraImage.setFitWidth(segxsize);
        intraImage.setFitHeight(segysize);
        interImage.setFitWidth(segxsize);
        interImage.setFitHeight(segysize);
        maskImage.setPreserveRatio(true);
        intraImage.setPreserveRatio(true);
        interImage.setPreserveRatio(true);

        Label thresholdLabel = new Label();
        Label outsideLabel = new Label();
        Label insideLabel = new Label();

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(bundle.getString("NonLinearImageFilter.MaskOptions.title"));
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        ComboBox<String> methodBox = new ComboBox<>();
        methodBox.getItems().addAll(
                bundle.getString("SEGMENTATION_THRESHOLD"),
                bundle.getString("SEGMENTATION_SOBEL"),
                bundle.getString("SEGMENTATION_CANNY"));
        methodBox.getSelectionModel().select(0);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));
        int row = 0;
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jComboSegmentMethod.text")), 0, row);
        grid.add(methodBox, 1, row);
        row++;
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jMaskSlider.text")), 0, row);
        grid.add(maskSlider, 1, row);
        row++;
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jThresholdLable.text")), 0, row);
        grid.add(thresholdLabel, 1, row);
        row++;
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jMaskPanel.text")), 0, row);
        grid.add(maskImage, 1, row);
        row++;
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jMaskPanel1.text")), 0, row);
        grid.add(intraImage, 1, row);
        row++;
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jMaskPanel2.text")), 0, row);
        grid.add(interImage, 1, row);
        row++;
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jMaskStatLabel1.text")), 0, row);
        grid.add(insideLabel, 1, row);
        row++;
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jMaskStatLabel2.text")), 0, row);
        grid.add(outsideLabel, 1, row);
        dialog.getDialogPane().setContent(grid);

        Runnable refresh = () -> {
            double pos = maskSlider.getValue();
            thresholdLabel.setText(Double.toString(pos));
            List<double[][]> result;
            switch (methodBox.getSelectionModel().getSelectedIndex()) {
                case 1 -> result = updateSobelPanel(data0, pos, posmax, maskImage, intraImage,
                        interImage, insideLabel, outsideLabel);
                case 2 -> result = updateCannyPanel(data0, pos, posmax, maskImage, intraImage,
                        interImage, insideLabel, outsideLabel);
                default -> result = updateMaskPanel(data0, pos, maskImage, intraImage, interImage,
                        insideLabel, outsideLabel);
            }
            segmented[0] = result.get(0);
            segmented[1] = result.get(1);
            segmented[2] = result.get(2);
            maskdata = segmented[0];
        };
        maskSlider.valueProperty().addListener((obs, oldVal, newVal) -> refresh.run());
        methodBox.valueProperty().addListener((obs, oldVal, newVal) -> refresh.run());
        refresh.run();

        // Compute the suggested threshold in the background (threshold mode only).
        Task<Double> task = new Task<>() {
            @Override
            protected Double call() {
                return findOptimalThreshold(data0, posmax);
            }
        };
        task.setOnSucceeded(e -> {
            if (methodBox.getSelectionModel().getSelectedIndex() == 0) {
                double suggested = task.getValue();
                maskSlider.setValue(suggested);
                refresh.run();
            }
        });
        Thread thread = new Thread(task, "threshold-search");
        thread.setDaemon(true);
        thread.start();

        dialog.showAndWait().ifPresent(button -> {
            if (button == ButtonType.OK && segmented[0] != null) {
                // Saving the mask and the two segmented images.
                saveImageWithDialog(segmented[0]);
                saveImageWithDialog(segmented[1]);
                saveImageWithDialog(segmented[2]);
            }
        });
    }

    private List<double[][]> updateMaskPanel(double[][] data0, double pos, ImageView maskImage,
            ImageView intraImage, ImageView interImage, Label insideLabel, Label outsideLabel) {
        int height = data0.length;
        int width = data0[0].length;
        boolean[][] inside = new boolean[height][width];
        for (int i = 0; i < height; i++) {
            for (int j = 0; j < width; j++) {
                inside[i][j] = data0[i][j] > pos;
            }
        }
        return buildSegmentationPanels(data0, inside, maskImage, intraImage, interImage,
                insideLabel, outsideLabel);
    }

    private List<double[][]> updateSobelPanel(double[][] data0, double pos, double posmax,
            ImageView maskImage, ImageView intraImage, ImageView interImage,
            Label insideLabel, Label outsideLabel) {
        boolean[][] edges = Segmentation2D.sobelEdges(data0, pos, posmax);
        boolean[][] inside = Segmentation2D.insideRegions(edges);
        return buildSegmentationPanels(data0, inside, maskImage, intraImage, interImage,
                insideLabel, outsideLabel);
    }

    private List<double[][]> updateCannyPanel(double[][] data0, double pos, double posmax,
            ImageView maskImage, ImageView intraImage, ImageView interImage,
            Label insideLabel, Label outsideLabel) {
        boolean[][] edges = Segmentation2D.cannyEdges(data0, pos, 0.4 * pos, posmax);
        boolean[][] inside = Segmentation2D.insideRegions(edges);
        return buildSegmentationPanels(data0, inside, maskImage, intraImage, interImage,
                insideLabel, outsideLabel);
    }

    private List<double[][]> buildSegmentationPanels(double[][] data0, boolean[][] inside,
            ImageView maskImage, ImageView intraImage, ImageView interImage,
            Label insideLabel, Label outsideLabel) {
        double average1 = 0;
        double average2 = 0;
        double averagesq1 = 0;
        double averagesq2 = 0;
        int counter = 0;
        int height = data0.length;
        int width = data0[0].length;
        int size = height * width;
        double maxImageValue = Math.pow(2, imageParam.bitNumber) - 1;
        double[][] mask = new double[height][width];
        double[][] intra = new double[height][width];
        double[][] inter = new double[height][width];
        for (int i = 0; i < height; i++) {
            for (int j = 0; j < width; j++) {
                double tmp = data0[i][j];
                if (inside[i][j]) {
                    mask[i][j] = maxImageValue;
                    intra[i][j] = tmp;
                    inter[i][j] = maxImageValue;
                    average1 += tmp;
                    averagesq1 += tmp * tmp;
                    counter++;
                } else {
                    mask[i][j] = 0;
                    intra[i][j] = 0;
                    inter[i][j] = tmp;
                    average2 += tmp;
                    averagesq2 += tmp * tmp;
                }
            }
        }
        double n1 = Math.max(1, counter);
        double n2 = Math.max(1, size - counter);
        average1 /= n1;
        average2 /= n2;
        averagesq1 /= n1;
        averagesq2 /= n2;
        maskImage.setImage(ImageData.toWritableImage(mask, maxImageValue));
        intraImage.setImage(ImageData.toWritableImage(intra, maxImageValue));
        interImage.setImage(ImageData.toWritableImage(inter, maxImageValue));
        insideLabel.setText(Math.round(average1) + " \u00B1 "
                + Math.round(Math.sqrt(Math.max(0, averagesq1 - average1 * average1))));
        outsideLabel.setText(Math.round(average2) + " \u00B1 "
                + Math.round(Math.sqrt(Math.max(0, averagesq2 - average2 * average2))));
        return List.of(mask, intra, inter);
    }

    private void showMaskStatistics(double[][] pixelData) {
        double average1 = 0;
        double average2 = 0;
        double averagesq1 = 0;
        double averagesq2 = 0;
        int counter = 0;
        int size = pixelData.length * pixelData[0].length;
        double maxImageValue = Math.pow(2, imageParam.bitNumber) - 1;
        double[][] data1 = new double[pixelData.length][pixelData[0].length];
        double[][] data2 = new double[pixelData.length][pixelData[0].length];
        for (int i = 0; i < pixelData.length; i++) {
            for (int j = 0; j < pixelData[0].length; j++) {
                double tmp = pixelData[i][j];
                if (maskdata[i][j] > 0) {
                    data1[i][j] = tmp;
                    data2[i][j] = maxImageValue;
                    average1 += tmp;
                    averagesq1 += tmp * tmp;
                    counter++;
                } else {
                    data1[i][j] = 0;
                    data2[i][j] = tmp;
                    average2 += tmp;
                    averagesq2 += tmp * tmp;
                }
            }
        }
        average1 /= Math.max(1, counter);
        average2 /= Math.max(1, size - counter);
        averagesq1 /= Math.max(1, counter);
        averagesq2 /= Math.max(1, size - counter);

        ImageView intraImage = new ImageView(ImageData.toWritableImage(data1, maxImageValue));
        ImageView interImage = new ImageView(ImageData.toWritableImage(data2, maxImageValue));
        intraImage.setFitWidth(segxsize);
        intraImage.setFitHeight(segysize);
        interImage.setFitWidth(segxsize);
        interImage.setFitHeight(segysize);
        intraImage.setPreserveRatio(true);
        interImage.setPreserveRatio(true);

        Label insideLabel = new Label(Math.round(average1) + " \u00B1 "
                + Math.round(Math.sqrt(Math.max(0, averagesq1 - average1 * average1))));
        Label outsideLabel = new Label(Math.round(average2) + " \u00B1 "
                + Math.round(Math.sqrt(Math.max(0, averagesq2 - average2 * average2))));

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(bundle.getString("NonLinearImageFilter.MaskOptions.title"));
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jMaskPanel1.text")), 0, 0);
        grid.add(intraImage, 1, 0);
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jMaskPanel2.text")), 0, 1);
        grid.add(interImage, 1, 1);
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jMaskStatLabel1.text")), 0, 2);
        grid.add(insideLabel, 1, 2);
        grid.add(new Label(bundle.getString("NonLinearImageFilter.jMaskStatLabel2.text")), 0, 3);
        grid.add(outsideLabel, 1, 3);
        dialog.getDialogPane().setContent(grid);
        dialog.showAndWait().ifPresent(button -> {
            if (button == ButtonType.OK) {
                saveImageWithDialog(data1);
                saveImageWithDialog(data2);
            }
        });
    }

    /**
     * Finds the threshold that minimises the sum of the two within-class
     * standard deviations.
     */
    private double findOptimalThreshold(double[][] data0, double posmax) {
        int size = data0.length * data0[0].length;
        double delta = posmax / (NUMPOINTS - 1);
        double[] results = new double[NUMPOINTS];
        for (int k = 0; k < NUMPOINTS; k++) {
            double pos = k * delta;
            double sum1 = 0;
            double sum2 = 0;
            double sumsq1 = 0;
            double sumsq2 = 0;
            int counter = 0;
            for (double[] row : data0) {
                for (double tmp : row) {
                    if (tmp > pos) {
                        sum1 += tmp;
                        sumsq1 += tmp * tmp;
                        counter++;
                    } else {
                        sum2 += tmp;
                        sumsq2 += tmp * tmp;
                    }
                }
            }
            double sigma1 = counter > 0
                    ? Math.sqrt(Math.max(0.0, sumsq1 / counter - Math.pow(sum1 / counter, 2)))
                    : 0.0;
            double sigma2 = size - counter > 0
                    ? Math.sqrt(Math.max(0.0, sumsq2 / (size - counter) - Math.pow(sum2 / (size - counter), 2)))
                    : 0.0;
            results[k] = sigma1 + sigma2;
        }
        int minIndex = 0;
        for (int i = 1; i < NUMPOINTS; i++) {
            if (results[i] < results[minIndex]) {
                minIndex = i;
            }
        }
        return minIndex * delta;
    }

    // ------------------------------------------------------------------
    // Dialogs and helpers
    // ------------------------------------------------------------------

    private File chooseFile(boolean save, String title, FileChooser.ExtensionFilter[] filters, File initial) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().addAll(filters);
        if (initial != null) {
            chooser.setInitialDirectory(initial.getParentFile() != null ? initial.getParentFile() : initial);
        }
        return save ? chooser.showSaveDialog(scene.getWindow()) : chooser.showOpenDialog(scene.getWindow());
    }

    private static Spinner<Integer> intSpinner(int value, int min, int max) {
        Spinner<Integer> spinner = new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(min, max, value));
        spinner.setEditable(true);
        spinner.setPrefWidth(90);
        return spinner;
    }

    private static Spinner<Double> doubleSpinner(double value, double min, double max, double step) {
        Spinner<Double> spinner = new Spinner<>(new SpinnerValueFactory.DoubleSpinnerValueFactory(min, max, value, step));
        spinner.setEditable(true);
        spinner.setPrefWidth(90);
        return spinner;
    }

    private FileChooser.ExtensionFilter[] imageFilters() {
        return new FileChooser.ExtensionFilter[]{
            new FileChooser.ExtensionFilter("tif/tiff", "*.tif", "*.tiff"),
            new FileChooser.ExtensionFilter("png", "*.png"),
            new FileChooser.ExtensionFilter("gif", "*.gif"),
            new FileChooser.ExtensionFilter("jpg/jpeg", "*.jpg", "*.jpeg")
        };
    }

    private FileChooser.ExtensionFilter[] textFilters() {
        return new FileChooser.ExtensionFilter[]{
            new FileChooser.ExtensionFilter("dat/data", "*.dat", "*.data"),
            new FileChooser.ExtensionFilter("txt/text", "*.txt", "*.text")
        };
    }

    private FileChooser.ExtensionFilter[] videoFilters() {
        return new FileChooser.ExtensionFilter[]{
            new FileChooser.ExtensionFilter("MP4 video", "*.mp4")
        };
    }

    private static String extension(File file) {
        String name = file.getName().toLowerCase();
        if (name.endsWith(".tif") || name.endsWith(".tiff")) {
            return "tiff";
        }
        if (name.endsWith(".png")) {
            return "png";
        }
        if (name.endsWith(".gif")) {
            return "gif";
        }
        return "png";
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, stripHtml(message), ButtonType.OK);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    private boolean showConfirm(String message, String title) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, stripHtml(message), ButtonType.YES, ButtonType.NO);
        alert.setTitle(title);
        alert.setHeaderText(null);
        return alert.showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

    /**
     * Removes HTML markup from a message so it can be shown as plain text in a
     * dialog. Line breaks are converted to newlines and common entities are
     * decoded; strings without markup are returned unchanged apart from
     * trimming.
     */
    private static String stripHtml(String text) {
        if (text == null) {
            return "";
        }
        String result = text.replaceAll("(?i)</?br\\s*/?>", "\n");
        result = result.replaceAll("<[^>]+>", "");
        result = result.replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&amp;", "&")
                .replace("&nbsp;", " ")
                .replace("&quot;", "\"");
        return result.trim();
    }
}
