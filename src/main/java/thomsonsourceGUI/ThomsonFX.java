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
package thomsonsourceGUI;

import ThomsonSourcePhysics.ElectronBunch;
import ThomsonSourcePhysics.LaserPulse;
import ThomsonSourcePhysics.ThompsonSource;
import java.awt.Dimension;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import com.lpi.shadowfileconverter.ShadowFiles;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Slider;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import org.ejml.simple.SimpleMatrix;
import org.jfree.chart.fx.ChartViewer;

/**
 * JavaFX user interface for the Thomson-source application.
 *
 * @author Ruslan Feshchenko
 * @version 1.0
 */
public class ThomsonFX extends Application {

    // Physics objects
    private final ElectronBunch ebunch = new ElectronBunch();
    private final LaserPulse lpulse = new LaserPulse();
    private final ThompsonSource tsource = new ThompsonSource(lpulse, ebunch);
    private ThompsonSource tsourceRayClone;

    // Display parameters
    private int xsize = 300, ysize = 200, sliderposition = 50;
    private double xstep = 20.0 / 300, ystep = 20.0 / 200, estep = 2000 / 300, hoffset = 0;
    private int orderofmagnitude = 10;
    private double normfactor = Math.pow(10, -15 - 10);

    // Chart data
    private final ColorChartParam fluxdata = new ColorChartParam() {
        @Override
        public double func(double thetax, double thetay) {
            SimpleMatrix v = new SimpleMatrix(3, 1, true, new double[]{0.0, 0.0, 1.0});
            SimpleMatrix n = new SimpleMatrix(3, 1, true, new double[]{thetax * 1e-3, thetay * 1e-3, 1.0});
            n = n.divide(n.normF());
            return 1e-6 * 1e-7 * tsource.directionFlux(n, v);
        }
    };
    private final ColorChartParam fluxcrossdata = new ColorChartParam() {
        @Override
        public double func(double e, double theta) {
            SimpleMatrix v = new SimpleMatrix(3, 1, true, new double[]{0.0, 0.0, 1.0});
            SimpleMatrix n = new SimpleMatrix(3, 1, true, new double[]{hoffset * 1e-3, theta * 1e-3, 1.0});
            n = n.divide(n.normF());
            return 1e-9 * 1e-7 * tsource.getGeometricFactor() * tsource.directionFrequencyFlux(n, v, e * ElectronBunch.E);
        }
    };
    private final ColorChartParam xenergydata = new ColorChartParam() {
        @Override
        public double func(double thetax, double thetay) {
            SimpleMatrix v = new SimpleMatrix(3, 1, true, new double[]{0.0, 0.0, 1.0});
            SimpleMatrix n = new SimpleMatrix(3, 1, true, new double[]{thetax * 1e-3, thetay * 1e-3, 1.0});
            n = n.divide(n.normF());
            return tsource.directionEnergy(n, v) / ElectronBunch.E * 1e-3;
        }
    };
    private final LinearChartParam xenergycrossdata = new LinearChartParam();

    // Main-window numeric fields
    private final TextField energyField = NumericField.create(50, 0, 3000);
    private final TextField chargeField = NumericField.create(0.2, 0, 10);
    private final TextField spreadField = NumericField.create(0.25, 0.0001, 2);
    private final TextField elengthField = NumericField.create(10, 0, 1000);
    private final TextField eemitxField = NumericField.create(1, 0.01, 1000);
    private final TextField ebetaxField = NumericField.create(20, 0.1, 100000);
    private final TextField eemityField = NumericField.create(1, 0.01, 1000);
    private final TextField ebetayField = NumericField.create(20, 0.1, 100000);
    private final TextField phenergyField = NumericField.create(1.204, 0, 10);
    private final TextField pulseenergyField = NumericField.create(100, 0, 100000);
    private final TextField pulselengthField = NumericField.create(10, 0, 1000);
    private final TextField pulserelField = NumericField.create(0.35, 0.01, 1000);
    private final TextField pulsefreqField = NumericField.create(1000, 0, 100000000);
    private final TextField pulsedelayField = NumericField.create(0, 0, 1000);
    private final TextField eshiftxField = NumericField.create(0, 0, 10);
    private final TextField eshiftyField = NumericField.create(0, 0, 10);
    private final TextField eshiftzField = NumericField.create(0, 0, 1000);
    private final TextField pulseangleField = NumericField.create(52, 0, 300);

    // Chart viewers and controls
    private ChartViewer fluxViewer;
    private ChartViewer fluxCrossViewer;
    private ChartViewer energyViewer;
    private ChartViewer energyCrossViewer;
    private ChartViewer fluxColorBar;
    private ChartViewer fluxCrossColorBar;
    private ChartViewer energyColorBar;
    private Slider pickupSlider;
    private Label totalFluxLabel = new Label("Total flux:");
    private Label totalFluxAngleLabel = new Label("Within limits: ");
    private Label energyTitle = new Label("X-ray photon energy");
    private ProgressBar mainProgressBar = new ProgressBar(0);
    private Button startButton = new Button("Start");
    private Task<Void> mainTask;
    private Task<Void> crossSectionTask;

    // Ray generation state
    private int numberOfRays = 1000;
    private double rayXAnglerange = 0.0005;
    private double rayYAnglerange = 0.0005;
    private double rayMinEnergy = 25e3 * ElectronBunch.E;
    private double rayMaxEnergy = 35e3 * ElectronBunch.E;
    private File bFile = null;
    private boolean rayWorking = false;
    private Stage primaryStage;

    private final String[] paramNames = new String[]{"Electron_energy_MeV", "Electron_bunch_charge_nQ",
        "Electron_bunch_relative_energy_spread_%", "Electron_bunch_length_ps",
        "X-emittance_mm*mrad", "Y-emittance_mm*mrad", "Beta-x_function_mm", "Beta-y_function_mm", "Photon_energy_eV",
        "Pulse_energy_mJ", "Laser_pulse_length_ps", "Rayleigh_length_mm",
        "Pulse_frequency_MHz", "Delay_ps", "X-shift_mm",
        "Y-shift_mm", "Z-shift_mm", "Laser-electron_angle_mrad"};

    public ThomsonFX() {
        tsource.setPolarization(new double[]{0, 0, 0});
    }

    @Override
    public void start(Stage stage) {
        primaryStage = stage;
        stage.setTitle("TSourceXG");
        stage.setMinWidth(750);

        BorderPane root = new BorderPane();
        root.setTop(buildMenuBar());
        root.setCenter(buildMainContent());
        root.setBottom(buildStatusBar());

        Scene scene = new Scene(root);
        stage.setScene(scene);
        stage.show();
    }

    private MenuBar buildMenuBar() {
        Menu fileMenu = new Menu("File");
        MenuItem saveItem = new MenuItem("Save parameters");
        saveItem.setOnAction(e -> saveParameters());
        MenuItem loadItem = new MenuItem("Load parameters");
        loadItem.setOnAction(e -> loadParameters());
        MenuItem exitItem = new MenuItem("Exit");
        exitItem.setOnAction(e -> Platform.exit());
        fileMenu.getItems().addAll(saveItem, loadItem, new SeparatorMenuItem(), exitItem);

        Menu calcMenu = new Menu("Calculation");
        MenuItem brilItem = new MenuItem("Brilliance...");
        brilItem.setOnAction(e -> openCalcBox(CalcKind.BRILLIANCE));
        MenuItem gfItem = new MenuItem("Geometric factor...");
        gfItem.setOnAction(e -> openCalcBox(CalcKind.GEOMETRIC_FACTOR));
        MenuItem polItem = new MenuItem("Polarization...");
        polItem.setOnAction(e -> openCalcBox(CalcKind.POLARIZATION));
        calcMenu.getItems().addAll(brilItem, gfItem, polItem);

        Menu shadowMenu = new Menu("Shadow");
        MenuItem sourceItem = new MenuItem("Source...");
        sourceItem.setOnAction(e -> generateRays());
        MenuItem paramItem = new MenuItem("Parameters...");
        paramItem.setOnAction(e -> showRayParameters());
        shadowMenu.getItems().addAll(sourceItem, paramItem);

        Menu optionsMenu = new Menu("Options");
        MenuItem laserPolItem = new MenuItem("Laser polarization...");
        laserPolItem.setOnAction(e -> showLaserPolarization());
        MenuItem graphItem = new MenuItem("Graph parameters...");
        graphItem.setOnAction(e -> showGraphParameters());
        MenuItem numericalItem = new MenuItem("Numerical parameters...");
        numericalItem.setOnAction(e -> showNumericalParameters());
        CustomMenuItem spreadItem = checkMenuItem("Velocity spread", true, tsource::seteSpread);
        CustomMenuItem monteCarloItem = checkMenuItem("Monte-Carlo", true, tsource::setIsMonteCarlo);
        CustomMenuItem comptonItem = checkMenuItem("Compton", true, tsource::setIsCompton);
        optionsMenu.getItems().addAll(laserPolItem, graphItem, numericalItem,
                new SeparatorMenuItem(), spreadItem, monteCarloItem, comptonItem);

        Menu helpMenu = new Menu("Help");
        MenuItem helpItem = new MenuItem("Help topics...");
        helpItem.setOnAction(e -> showHelp());
        MenuItem aboutItem = new MenuItem("About...");
        aboutItem.setOnAction(e -> showAbout());
        helpMenu.getItems().addAll(helpItem, aboutItem);

        return new MenuBar(fileMenu, calcMenu, shadowMenu, optionsMenu, helpMenu);
    }

    private static CustomMenuItem checkMenuItem(String label, boolean initial, java.util.function.Consumer<Boolean> action) {
        CheckBox box = new CheckBox(label);
        box.setSelected(initial);
        box.setOnAction(e -> action.accept(box.isSelected()));
        CustomMenuItem item = new CustomMenuItem(box);
        item.setHideOnClick(false);
        return item;
    }

    private VBox buildMainContent() {
        // Parameter panels side by side
        HBox paramBox = new HBox(8,
                buildParameterPanel("Electron bunch", electronGrid()),
                buildParameterPanel("Laser pulse", laserGrid()),
                buildParameterPanel("Relative position", positionGrid()));
        paramBox.setPadding(new Insets(6));
        paramBox.setAlignment(Pos.TOP_LEFT);

        // Flux and energy tabs
        Tab fluxTab = new Tab("Flux", buildChartTab("flux"));
        Tab energyTab = new Tab("Energy", buildChartTab("energy"));
        TabPane tabs = new TabPane(fluxTab, energyTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        // Slider and status row
        pickupSlider = new Slider(0, 100, sliderposition);
        pickupSlider.setBlockIncrement(1);
        pickupSlider.valueProperty().addListener((obs, oldV, newV) -> {
            sliderposition = newV.intValue();
            if (!pickupSlider.isValueChanging()) {
                recomputeCrossSection();
            }
        });
        // The value property no longer fires when the user releases the thumb,
        // so trigger the recompute from the value-changing property instead.
        pickupSlider.valueChangingProperty().addListener((obs, wasChanging, isChanging) -> {
            if (!isChanging) {
                recomputeCrossSection();
            }
        });

        VBox bottom = new VBox(4, pickupSlider, new HBox(8, totalFluxLabel, totalFluxAngleLabel));
        bottom.setPadding(new Insets(6));

        VBox content = new VBox(6, paramBox, tabs, bottom);
        return content;
    }

    private TitledPane buildParameterPanel(String title, GridPane grid) {
        TitledPane pane = new TitledPane(title, grid);
        pane.setAnimated(false);
        return pane;
    }

    private GridPane electronGrid() {
        GridPane grid = parameterGrid();
        addRow(grid, 0, "Energy, MeV", energyField);
        addRow(grid, 1, "Charge, nC", chargeField);
        addRow(grid, 2, "Gamma-spread", spreadField);
        addRow(grid, 3, "Length, ps", elengthField);
        addRow(grid, 4, "X-emittance, mm*mrad", eemitxField);
        addRow(grid, 5, "Beta x, mm", ebetaxField);
        addRow(grid, 6, "Y-emittance, mm*mrad", eemityField);
        addRow(grid, 7, "Beta y, mm", ebetayField);
        return grid;
    }

    private GridPane laserGrid() {
        GridPane grid = parameterGrid();
        addRow(grid, 0, "Photon energy, eV", phenergyField);
        addRow(grid, 1, "Pulse energy, mJ", pulseenergyField);
        addRow(grid, 2, "Length, ps", pulselengthField);
        addRow(grid, 3, "Rayleigh length, mm", pulserelField);
        addRow(grid, 4, "Pulse frequency, Hz", pulsefreqField);
        addRow(grid, 5, "Delay, ps", pulsedelayField);
        return grid;
    }

    private GridPane positionGrid() {
        GridPane grid = parameterGrid();
        addRow(grid, 0, "X-shift, mm", eshiftxField);
        addRow(grid, 1, "Y-shift, mm", eshiftyField);
        addRow(grid, 2, "Z-shift, mm", eshiftzField);
        addRow(grid, 3, "Angle, mrad", pulseangleField);
        return grid;
    }

    private static GridPane parameterGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(4);
        grid.setVgap(2);
        ColumnConstraints col0 = new ColumnConstraints();
        col0.setMinWidth(130);
        ColumnConstraints col1 = new ColumnConstraints();
        col1.setPrefWidth(80);
        grid.getColumnConstraints().addAll(col0, col1);
        return grid;
    }

    private static void addRow(GridPane grid, int row, String label, TextField field) {
        grid.add(new Label(label), 0, row);
        grid.add(field, 1, row);
    }

    private BorderPane buildChartTab(String kind) {
        BorderPane pane = new BorderPane();
        if ("flux".equals(kind)) {
            fluxViewer = new ChartViewer();
            fluxColorBar = colorBarViewer();
            fluxCrossViewer = new ChartViewer();
            fluxCrossColorBar = colorBarViewer();
            HBox left = colorChartWithBar(fluxViewer, fluxColorBar);
            HBox right = colorChartWithBar(fluxCrossViewer, fluxCrossColorBar);
            HBox box = new HBox(4, left, right);
            HBox.setHgrow(left, Priority.ALWAYS);
            HBox.setHgrow(right, Priority.ALWAYS);
            pane.setCenter(box);
        } else {
            energyViewer = new ChartViewer();
            energyColorBar = colorBarViewer();
            energyCrossViewer = new ChartViewer();
            HBox left = colorChartWithBar(energyViewer, energyColorBar);
            HBox box = new HBox(4, left, energyCrossViewer);
            HBox.setHgrow(left, Priority.ALWAYS);
            HBox.setHgrow(energyCrossViewer, Priority.ALWAYS);
            energyTitle.setPadding(new Insets(0, 0, 4, 0));
            pane.setTop(energyTitle);
            pane.setCenter(box);
        }
        return pane;
    }

    private static ChartViewer colorBarViewer() {
        ChartViewer viewer = new ChartViewer();
        viewer.setMinWidth(50);
        viewer.setPrefWidth(60);
        viewer.setMaxWidth(70);
        return viewer;
    }

    private static HBox colorChartWithBar(ChartViewer chart, ChartViewer colorBar) {
        chart.setMinSize(200, 200);
        HBox box = new HBox(0, chart, colorBar);
        HBox.setHgrow(chart, Priority.ALWAYS);
        return box;
    }

    private HBox buildStatusBar() {
        mainProgressBar.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(mainProgressBar, Priority.ALWAYS);
        HBox box = new HBox(8, startButton, mainProgressBar);
        box.setPadding(new Insets(6));
        box.setAlignment(Pos.CENTER_LEFT);
        startButton.setOnAction(e -> toggleComputation());
        return box;
    }

    private void toggleComputation() {
        if ("Start".equals(startButton.getText())) {
            startButton.setText("Stop");
            pickupSlider.setDisable(true);
            applyParameters();
            computeMaps();
        } else if (mainTask != null) {
            mainTask.cancel(true);
        }
    }

    private void finishMainTask() {
        startButton.setText("Start");
        pickupSlider.setDisable(false);
        mainTask = null;
    }

    private void applyParameters() {
        ebunch.setGamma(NumericField.read(energyField, 0, 3000, 50) / ElectronBunch.MC2);
        ebunch.setNumber(NumericField.read(chargeField, 0, 10, 0.2) / ElectronBunch.E * 1e-9);
        ebunch.setDelgamma(NumericField.read(spreadField, 0.0001, 2, 0.25) / 200);
        ebunch.setLength(NumericField.read(elengthField, 0, 1000, 10) * 3e-4 / 2);
        ebunch.setEpsx(NumericField.read(eemitxField, 0.01, 1000, 1) * 1e-6);
        ebunch.setBetax(NumericField.read(ebetaxField, 0.1, 100000, 20) * 1e-3);
        ebunch.setEpsy(NumericField.read(eemityField, 0.01, 1000, 1) * 1e-6);
        ebunch.setBetay(NumericField.read(ebetayField, 0.1, 100000, 20) * 1e-3);
        lpulse.setPhotonEnergy(NumericField.read(phenergyField, 0, 10, 1.204) * ElectronBunch.E);
        lpulse.setPulseEnergy(NumericField.read(pulseenergyField, 0, 100000, 100) * 1e-3);
        lpulse.setLength(NumericField.read(pulselengthField, 0, 1000, 10) * 3e-4 / 2);
        lpulse.setRlength(NumericField.read(pulserelField, 0.01, 1000, 0.35) * 1e-3);
        lpulse.setFq(NumericField.read(pulsefreqField, 0, 100000000, 1000));
        lpulse.setDelay(NumericField.read(pulsedelayField, 0, 1000, 0) * 3e-4);
        ebunch.getShift().set(0, NumericField.read(eshiftxField, 0, 10, 0) * 1e-3);
        ebunch.getShift().set(1, NumericField.read(eshiftyField, 0, 10, 0) * 1e-3);
        ebunch.getShift().set(2, NumericField.read(eshiftzField, 0, 1000, 0) * 1e-3);
        double angle = NumericField.read(pulseangleField, 0, 300, 52) * 1e-3;
        lpulse.getDirection().set(2, Math.cos(angle));
        lpulse.getDirection().set(1, Math.sin(angle));
    }

    private void computeMaps() {
        mainTask = new Task<Void>() {
            @Override
            protected Void call() throws Exception {
                tsource.calculateTotalFlux();
                tsource.calculateGeometricFactor();
                fluxdata.setup(xsize, ysize, xstep, ystep, 0, 0);
                updateProgress(1, 4);
                xenergydata.setup(xsize, ysize, xstep, ystep, 0, 0);
                updateProgress(2, 4);
                fluxcrossdata.setup(xsize, ysize, estep, ystep, xenergydata.func(hoffset, 0.0) * 1e3, 0.0);
                updateProgress(3, 4);
                xenergycrossdata.setup(xenergydata.getudata(),
                        (int) (xenergydata.getxsize() - 1) * sliderposition / 100,
                        false, ysize, ystep, -ystep * ysize / 2);
                updateProgress(4, 4);
                return null;
            }
        };
        mainProgressBar.progressProperty().bind(mainTask.progressProperty());
        mainTask.setOnSucceeded(e -> {
            refreshFluxCharts();
            refreshEnergyCharts();
            totalFluxLabel.setText("Total flux: "
                    + new DecimalFormat("##.#####").format(tsource.getTotalFlux() * tsource.getGeometricFactor() * 1e-10)
                    + "\u00B710\u00B9\u2070\u00B7ph\u00B7s\u207B\u00B9");
            totalFluxAngleLabel.setText("Within limits: "
                    + new DecimalFormat("##.#####").format(tsource.calculateAngleTotalFlux(Math.max(xsize * xstep, ysize * ystep) * 1e-3 / 2) * 1e-10)
                    + "\u00B710\u00B9\u2070\u00B7ph\u00B7s\u207B\u00B9");
            finishMainTask();
        });
        mainTask.setOnCancelled(e -> finishMainTask());
        mainTask.setOnFailed(e -> finishMainTask());
        new Thread(mainTask).start();
    }

    private void refreshFluxCharts() {
        fluxViewer.setChart(ChartUtils.createChart(ChartUtils.createDataset(fluxdata, false, 0), fluxdata,
                "theta_x, mrad", "theta_y, mrad"));
        fluxColorBar.setChart(ChartUtils.createColorBar(fluxdata, "mrad\u207B\u00B2\u00B7s\u207B\u00B9\u00B710\u2077"));
        fluxCrossViewer.setChart(ChartUtils.createChart(ChartUtils.createDataset(fluxcrossdata, true, sliderposition), fluxcrossdata,
                "X-ray energy, eV", "theta_y, mrad"));
        fluxCrossColorBar.setChart(ChartUtils.createColorBar(fluxcrossdata, "mrad\u207B\u00B2\u00B7s\u207B\u00B9\u00B70.1%\u00B710\u2077"));
    }

    private void refreshEnergyCharts() {
        energyViewer.setChart(ChartUtils.createChart(ChartUtils.createDataset(xenergydata, false, 0), xenergydata,
                "theta_x, mrad", "theta_y, mrad"));
        energyColorBar.setChart(ChartUtils.createColorBar(xenergydata, "keV"));
        energyCrossViewer.setChart(ChartUtils.createLineChart(
                ChartUtils.createLineDataset(xenergycrossdata, new String[]{"Energy cross section"}),
                "theta_y, mrad", "Energy, keV"));
        energyTitle.setText("X-ray photon energy. Max: "
                + new DecimalFormat("######.##").format(xenergydata.getumax()) + " keV");
    }

    private void recomputeCrossSection() {
        if (xenergydata.getudata() == null) {
            return;
        }
        if (crossSectionTask != null && crossSectionTask.isRunning()) {
            crossSectionTask.cancel(true);
        }
        hoffset = xsize * xstep * (sliderposition - 50) / 100;
        crossSectionTask = new Task<Void>() {
            @Override
            protected Void call() throws Exception {
                fluxcrossdata.setup(xsize, ysize, estep, ystep, xenergydata.func(hoffset, 0.0) * 1e3, 0.0);
                xenergycrossdata.setup(xenergydata.getudata(),
                        (int) (xenergydata.getxsize() - 1) * sliderposition / 100,
                        false, ysize, ystep, -ystep * ysize / 2);
                return null;
            }
        };
        crossSectionTask.setOnSucceeded(e -> {
            fluxCrossViewer.setChart(ChartUtils.createChart(ChartUtils.createDataset(fluxcrossdata, true, sliderposition), fluxcrossdata,
                    "X-ray energy, eV", "theta_y, mrad"));
            fluxCrossColorBar.setChart(ChartUtils.createColorBar(fluxcrossdata, "mrad\u207B\u00B2\u00B7s\u207B\u00B9\u00B70.1%\u00B710\u2077"));
            energyCrossViewer.setChart(ChartUtils.createLineChart(
                    ChartUtils.createLineDataset(xenergycrossdata, new String[]{"Energy cross section"}),
                    "theta_y, mrad", "Energy, keV"));
        });
        new Thread(crossSectionTask).start();
    }

    // ---- Calculation boxes ----

    private enum CalcKind { BRILLIANCE, GEOMETRIC_FACTOR, POLARIZATION }

    private void openCalcBox(CalcKind kind) {
        Stage box = new Stage();
        box.setTitle(kind == CalcKind.BRILLIANCE ? "Brilliance box"
                : kind == CalcKind.GEOMETRIC_FACTOR ? "Full flux box" : "Polarization box");
        box.setMinWidth(800);
        box.setMinHeight(500);
        CalcBox calc = new CalcBox(kind, box);
        box.setScene(new Scene(calc.build()));
        box.show();
    }

    /**
     * A single calculation box (brilliance / geometric factor / polarization).
     */
    private final class CalcBox {
        private final CalcKind kind;
        private final Stage stage;
        private final ComboBox<String> paramBox = new ComboBox<>();
        private final TextField minField = new TextField("0");
        private final TextField maxField = new TextField("100");
        private final CheckBox spreadCheck = new CheckBox("Spread");
        private final TextField angleField = NumericField.create(0, 0, 100);
        private final TextField energyField = NumericField.create(46, 0, 100000);
        private final ComboBox<String> gfModeBox = new ComboBox<>();
        private final Label minUnit = new Label();
        private final Label maxUnit = new Label();
        private final Button calcButton = new Button("Calculate");
        private final Button saveButton = new Button("Save");
        private final ProgressBar progress = new ProgressBar(0);
        private final ChartViewer viewer;
        private final LinearChartParam chartParam = new LinearChartParam();
        private ThompsonSource clone;
        private Task<Void> worker;

        private final String[] labels;
        private final String[] units;
        private final double[] conversion;
        private final String[] minValues;
        private final String[] maxValues;

        CalcBox(CalcKind kind, Stage stage) {
            this.kind = kind;
            this.stage = stage;
            if (kind == CalcKind.BRILLIANCE) {
                labels = new String[]{"Laser-electron angle, mrad", "Delay, ps", "Z-shift, mm", "beta, mm",
                    "eps, mm mrad", "X-eps, mm mrad", "Y-eps, mm mrad", "Reyleigh length, mm", "Waist semi-width, \u03BCm",
                    "\u0394\u03B3/\u03B3", "X-ray energy, keV", "Observation angle, mrad"};
                units = new String[]{"mrad", "ps", "mm", "mm", "mm mrad", "mm mrad", "mm mrad", "mm",
                    "\u03BCm", "", "keV", "mrad"};
                conversion = new double[]{1e-3, 3e-4, 1e-3, 1e-3, 1e-6, 1e-6, 1e-6, 1e-3, 1e-6, 0.01, ElectronBunch.E * 1e3, 1e-3};
                minValues = new String[]{"0", "0", "0", "10", "0.5", "0.5", "0.5", "0.3", "5", "0.1", "0", "0"};
                maxValues = new String[]{"50", "100", "10", "50", "5", "5", "5", "3", "50", "1", "100", "5"};
            } else if (kind == CalcKind.GEOMETRIC_FACTOR) {
                labels = new String[]{"Angle, mrad", "Delay, ps", "Z-shift, mm", "beta, mm", "eps, mm mrad",
                    "Reyleigh length, mm", "Waist semi-width, \u03BCm"};
                units = new String[]{"mrad", "ps", "mm", "mm", "mm mrad", "mm", "\u03BCm"};
                conversion = new double[]{1e-3, 3e-4, 1e-3, 1e-3, 1e-6, 1e-3, 1e-6};
                minValues = new String[]{"0", "0", "0", "10", "0.5", "0.3", "5"};
                maxValues = new String[]{"50", "100", "10", "50", "5", "3", "50"};
            } else {
                labels = new String[]{"Laser-electron angle, mrad", "Delay, ps", "Z-shift, mm", "beta, mm",
                    "eps, mm mrad", "X-eps, mm mrad", "Y-eps, mm mrad", "Reyleigh length, mm", "Waist semi-width, \u03BCm",
                    "\u0394\u03B3/\u03B3", "X-ray energy, keV", "Observation angle, mrad"};
                units = new String[]{"mrad", "ps", "mm", "mm", "mm mrad", "mm mrad", "mm mrad", "mm",
                    "\u03BCm", "", "keV", "mrad"};
                conversion = new double[]{1e-3, 3e-4, 1e-3, 1e-3, 1e-6, 1e-6, 1e-6, 1e-3, 1e-6, 0.01, ElectronBunch.E * 1e3, 1e-3};
                minValues = new String[]{"0", "0", "0", "10", "0.5", "0.5", "0.5", "0.3", "5", "0.1", "0", "0"};
                maxValues = new String[]{"50", "100", "10", "50", "5", "5", "5", "3", "50", "1", "100", "5"};
            }
            this.viewer = new ChartViewer();
            paramBox.getItems().addAll(labels);
            paramBox.getSelectionModel().select(0);
            minField.setText(minValues[0]);
            maxField.setText(maxValues[0]);
            minUnit.setText(units[0]);
            maxUnit.setText(units[0]);
            if (kind == CalcKind.GEOMETRIC_FACTOR) {
                gfModeBox.getItems().addAll("Full flux", "Geometric factor");
                gfModeBox.getSelectionModel().select(0);
            }
            paramBox.setOnAction(e -> {
                int i = paramBox.getSelectionModel().getSelectedIndex();
                minUnit.setText(units[i]);
                maxUnit.setText(units[i]);
                minField.setText(minValues[i]);
                maxField.setText(maxValues[i]);
            });
        }

        private String[] keys() {
            if (kind == CalcKind.GEOMETRIC_FACTOR) {
                return gfModeBox.getSelectionModel().getSelectedIndex() == 1
                        ? new String[]{"Geometric factor", "Approximate geometric factor"}
                        : new String[]{"Full flux", "Approximate full flux"};
            } else if (kind == CalcKind.POLARIZATION) {
                return new String[]{"\u03BE1", "\u03BE2", "\u03BE3", "polarization degree"};
            }
            return new String[]{"Spectral brilliance"};
        }

        private String rangeLabel() {
            return switch (kind) {
                case BRILLIANCE ->
                    "mm\u207B\u00B2\u00B7mrad\u207B\u00B2\u00B7s\u207B\u00B9\u00B70.1%\u00B710\u00B9\u2070";
                case GEOMETRIC_FACTOR ->
                    gfModeBox.getSelectionModel().getSelectedIndex() == 1 ? " " : "ph/s\u00B710\u00B9\u00B2";
                default -> "Polarization parameters";
            };
        }

        private BorderPane build() {
            GridPane param = new GridPane();
            param.setHgap(6);
            param.setVgap(6);
            param.setPadding(new Insets(6));
            param.add(new Label("Parameter:"), 0, 0);
            param.add(paramBox, 1, 0, 3, 1);
            param.add(new Label("Min:"), 0, 1);
            param.add(minField, 1, 1);
            param.add(minUnit, 2, 1);
            param.add(new Label("Max:"), 0, 2);
            param.add(maxField, 1, 2);
            param.add(maxUnit, 2, 2);
            if (kind != CalcKind.GEOMETRIC_FACTOR) {
                param.add(spreadCheck, 0, 3);
                param.add(new Label("Angle, mrad:"), 0, 4);
                param.add(angleField, 1, 4);
                param.add(new Label("Energy, keV:"), 0, 5);
                param.add(energyField, 1, 5);
            } else {
                param.add(new Label("Value:"), 0, 3);
                param.add(gfModeBox, 1, 3);
            }

            HBox buttons = new HBox(8, calcButton, saveButton);
            HBox.setHgrow(progress, Priority.ALWAYS);
            HBox top = new HBox(8, param, buttons, progress);
            top.setAlignment(Pos.CENTER_LEFT);

            BorderPane pane = new BorderPane();
            pane.setTop(top);
            pane.setCenter(viewer);

            calcButton.setOnAction(e -> run());
            saveButton.setDisable(true);
            saveButton.setOnAction(e -> save());
            return pane;
        }

        private void run() {
            if (worker != null && worker.isRunning()) {
                worker.cancel(true);
                return;
            }
            try {
                clone = (ThompsonSource) tsource.clone();
            } catch (CloneNotSupportedException ex) {
                Logger.getLogger(ThomsonFX.class.getName()).log(Level.SEVERE, null, ex);
                return;
            }
            clone.seteSpread(spreadCheck.isSelected());
            final int index = paramBox.getSelectionModel().getSelectedIndex();
            final double min = Double.parseDouble(minField.getText());
            final double max = Double.parseDouble(maxField.getText());
            final double angle = NumericField.read(angleField, 0, 100, 0);
            final double energy = NumericField.read(energyField, 0, 100000, 46);
            final int gfMode = kind == CalcKind.GEOMETRIC_FACTOR
                    ? gfModeBox.getSelectionModel().getSelectedIndex() : 0;

            worker = new Task<Void>() {
                @Override
                protected Void call() throws Exception {
                    double step = (max - min) / (xsize - 1);
                    double offset = min;
                    List<Function<Double, Double>> func = new ArrayList<>();
                    switch (kind) {
                        case BRILLIANCE ->
                            func.add(xp -> brilliance(xp, index, angle, energy, clone));
                        case GEOMETRIC_FACTOR -> {
                            func.add(xp -> geometricFactor(xp, index, gfMode, clone));
                            func.add(xp -> approxGeometricFactor(xp, index, gfMode, clone));
                        }
                        case POLARIZATION -> {
                            final double[] rescash = new double[]{1, 0, 0, 0};
                            final double[] xpcash = new double[]{-1};
                            for (int i = 0; i < ThompsonSource.NUMBER_OF_POL_PARAM; i++) {
                                final int comp = i;
                                func.add(xp -> polarization(xp, index, comp, angle, energy, clone, rescash, xpcash));
                            }
                        }
                    }
                    chartParam.setup(func, xsize, step, offset);
                    return null;
                }
            };
            progress.progressProperty().bind(worker.progressProperty());
            worker.setOnSucceeded(e -> {
                viewer.setChart(ChartUtils.createLineChart(
                        ChartUtils.createLineDataset(chartParam, keys()),
                        labels[index], rangeLabel()));
                saveButton.setDisable(false);
                calcButton.setText("Calculate");
                worker = null;
            });
            worker.setOnCancelled(e -> {
                calcButton.setText("Calculate");
                saveButton.setDisable(true);
                worker = null;
            });
            worker.setOnFailed(e -> {
                calcButton.setText("Calculate");
                worker = null;
            });
            calcButton.setText("Terminate");
            saveButton.setDisable(true);
            new Thread(worker).start();
        }

        private void save() {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Save data");
            File file = chooser.showSaveDialog(stage);
            if (file == null) {
                return;
            }
            try (FileWriter writer = new FileWriter(file)) {
                for (int i = 0; i < chartParam.getSize(); i++) {
                    StringBuilder line = new StringBuilder(String.format("%10.3f", i * chartParam.getStep() + chartParam.getOffset()));
                    for (double[] data : chartParam.getData()) {
                        line.append(String.format(" %10.3f", data[i]));
                    }
                    writer.write(line.toString());
                    writer.write(System.lineSeparator());
                }
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(null, "Error while writing to the file", "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private double brilliance(double xp, int index, double angle, double energy, ThompsonSource ts) {
        double x = xp * conversionValue(index);
        applyParameter(ts, index, x);
        double ang = angle * 1e-3;
        double e = energy * ElectronBunch.E * 1e3;
        switch (index) {
            case 10 -> e = x;
            case 11 -> ang = x;
            default -> {
            }
        }
        if (index != 1) {
            ts.calculateTotalFlux();
        }
        double factor = (index == 0 || index == 1) ? 1e-15 * normfactor : normfactor;
        return ts.directionFrequencyBrilliance(
                new SimpleMatrix(3, 1, true, new double[]{0, 0, 0}),
                new SimpleMatrix(3, 1, true, new double[]{Math.sin(ang), 0, Math.cos(ang)}),
                new SimpleMatrix(3, 1, true, new double[]{0, 0, 1}), e) * factor;
    }

    private double geometricFactor(double xp, int index, int gfMode, ThompsonSource ts) {
        double x = xp * gfConversion(index);
        applyGfParameter(ts, index, x);
        ts.calculateGeometricFactor();
        ts.calculateTotalFlux();
        return gfMode == 1 ? ts.getGeometricFactor()
                : ts.getGeometricFactor() * ts.getTotalFlux() * 1e-15;
    }

    private double approxGeometricFactor(double xp, int index, int gfMode, ThompsonSource ts) {
        double x = xp * gfConversion(index);
        applyGfParameter(ts, index, x);
        ts.calculateTotalFlux();
        return gfMode == 1 ? ts.getApproxGeometricFactor()
                : ts.getApproxGeometricFactor() * ts.getTotalFlux() * 1e-12;
    }

    private double polarization(double xp, int index, int component, double angle, double energy,
            ThompsonSource ts, double[] rescash, double[] xpcash) {
        double x = xp * conversionValue(index);
        applyParameter(ts, index, x);
        double ang = angle * 1e-3;
        double e = energy * ElectronBunch.E * 1e3;
        switch (index) {
            case 10 -> e = x;
            case 11 -> ang = x;
            default -> {
            }
        }
        ts.calculateTotalFlux();
        // Reuse the previously computed Stokes parameters for the same point.
        if (xpcash[0] != xp) {
            double[] res;
            try {
                res = ts.directionFrequencyPolarization(
                        new SimpleMatrix(3, 1, true, new double[]{Math.sin(ang), 0, Math.cos(ang)}),
                        new SimpleMatrix(3, 1, true, new double[]{0, 0, 1}), e);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return stokesComponent(rescash, component);
            }
            if (res[0] == 0 || !Double.isFinite(res[0]) || !Double.isFinite(res[1])
                    || !Double.isFinite(res[2]) || !Double.isFinite(res[3])) {
                return stokesComponent(rescash, component);
            }
            xpcash[0] = xp;
            System.arraycopy(res, 0, rescash, 0, 4);
            return stokesComponent(res, component);
        }
        return stokesComponent(rescash, component);
    }

    private static double stokesComponent(double[] res, int component) {
        return switch (component) {
            case 0 -> res[0] == 0 ? 0 : res[1] / res[0];
            case 1 -> res[0] == 0 ? 0 : res[2] / res[0];
            case 2 -> res[0] == 0 ? 0 : res[3] / res[0];
            default -> res[0] == 0 ? 0 : Math.sqrt(res[1] * res[1] + res[2] * res[2] + res[3] * res[3]) / res[0];
        };
    }

    private double conversionValue(int index) {
        if (index == 10) {
            return ElectronBunch.E * 1e3;
        }
        return switch (index) {
            case 0, 2, 3, 7 -> 1e-3;
            case 1 -> 3e-4;
            case 4, 5, 6, 8 -> 1e-6;
            case 9 -> 0.01;
            case 11 -> 1e-3;
            default -> 1e-3;
        };
    }

    private double gfConversion(int index) {
        return switch (index) {
            case 0, 2, 3, 5 -> 1e-3;
            case 1 -> 3e-4;
            case 4, 6 -> 1e-6;
            default -> 1e-3;
        };
    }

    private void applyParameter(ThompsonSource ts, int index, double x) {
        switch (index) {
            case 0 -> {
                ts.getLaserPulse().getDirection().set(2, Math.cos(x));
                ts.getLaserPulse().getDirection().set(1, Math.sin(x));
            }
            case 1 -> ts.getLaserPulse().setDelay(x);
            case 2 -> ts.getElectronBunch().getShift().set(2, x);
            case 3 -> {
                ts.getElectronBunch().setBetax(x);
                ts.getElectronBunch().setBetay(x);
            }
            case 4 -> {
                ts.getElectronBunch().setEpsx(x);
                ts.getElectronBunch().setEpsy(x);
            }
            case 5 -> ts.getElectronBunch().setEpsx(x);
            case 6 -> ts.getElectronBunch().setEpsy(x);
            case 7 -> ts.getLaserPulse().setRlength(x);
            case 8 -> {
                ts.getLaserPulse().setWidth(x);
                ts.getElectronBunch().setxWidth(x);
                ts.getElectronBunch().setyWidth(x);
            }
            case 9 -> ts.getElectronBunch().setDelgamma(x);
            default -> {
                // cases 10 (X-ray energy) and 11 (observation angle) do not
                // change the source; handled in the value functions.
            }
        }
    }

    private void applyGfParameter(ThompsonSource ts, int index, double x) {
        switch (index) {
            case 0 -> {
                ts.getLaserPulse().getDirection().set(2, Math.cos(x));
                ts.getLaserPulse().getDirection().set(1, Math.sin(x));
            }
            case 1 -> ts.getLaserPulse().setDelay(x);
            case 2 -> ts.getElectronBunch().getShift().set(2, x);
            case 3 -> {
                ts.getElectronBunch().setBetax(x);
                ts.getElectronBunch().setBetay(x);
            }
            case 4 -> {
                ts.getElectronBunch().setEpsx(x);
                ts.getElectronBunch().setEpsy(x);
            }
            case 5 -> ts.getLaserPulse().setRlength(x);
            case 6 -> {
                ts.getLaserPulse().setWidth(x);
                ts.getElectronBunch().setxWidth(x);
                ts.getElectronBunch().setyWidth(x);
            }
            default -> {
            }
        }
    }

    // ---- Ray generation ----

    private void generateRays() {
        if (rayWorking) {
            return;
        }
        try {
            tsourceRayClone = (ThompsonSource) tsource.clone();
        } catch (CloneNotSupportedException ex) {
            Logger.getLogger(ThomsonFX.class.getName()).log(Level.SEVERE, null, ex);
            return;
        }
        applyParameters();
        tsourceRayClone.calculateTotalFlux();
        tsourceRayClone.setRayRanges(rayXAnglerange, rayYAnglerange, rayMinEnergy, rayMaxEnergy);
        final int threads = tsource.getThreadNumber();
        final int rayNumber = threads * (numberOfRays / threads);
        rayWorking = true;

        Stage progress = new Stage();
        progress.setTitle("Ray generation");
        progress.setAlwaysOnTop(true);
        progress.setResizable(false);
        ProgressBar bar = new ProgressBar(0);
        Button stop = new Button("Stop");
        Label flux = new Label("Flux:");
        VBox box = new VBox(8, bar, new HBox(8, stop, flux));
        box.setPadding(new Insets(10));
        progress.setScene(new Scene(box));
        progress.show();

        Task<Void> task = new Task<Void>() {
            @Override
            protected Void call() throws Exception {
                ExecutorService execs = Executors.newFixedThreadPool(threads);
                try {
                    CountDownLatch lt = new CountDownLatch(threads);
                    AtomicInteger raycounter = new AtomicInteger();
                    try (ShadowFiles shadowFile = new ShadowFiles(true, true, ThompsonSource.NUMBER_OF_COLUMNS, rayNumber, bFile,
                            new JavaFxFileInteraction(primaryStage))) {
                        bFile = shadowFile.getFile();
                        for (int th = 0; th < threads; th++) {
                            execs.execute(() -> {
                                for (int i = 0; i < rayNumber / threads; i++) {
                                    if (Thread.currentThread().isInterrupted()) {
                                        break;
                                    }
                                    try {
                                        double[] ray = tsourceRayClone.getRay();
                                        ray[0] *= 1e2;
                                        ray[1] *= 1e2;
                                        ray[2] *= 1e2;
                                        ray[10] *= 1e-2 / LaserPulse.HC;
                                        ray[11] = raycounter.getAndIncrement();
                                        shadowFile.write(ray);
                                        updateProgress(raycounter.get(), rayNumber);
                                    } catch (IOException | InterruptedException ex) {
                                        break;
                                    }
                                }
                                lt.countDown();
                            });
                        }
                        lt.await();
                        shadowFile.commit();
                    }
                } finally {
                    execs.shutdownNow();
                }
                return null;
            }
        };
        bar.progressProperty().bind(task.progressProperty());
        stop.setOnAction(e -> task.cancel(true));
        task.setOnSucceeded(e -> {
            flux.setText("Flux: " + new DecimalFormat("##.######")
                    .format(tsourceRayClone.getPartialFlux() / tsourceRayClone.getMonteCarloCounter() * 1e-10)
                    + " 10\u00B9\u2070 s\u207B\u00B9");
            progress.close();
            rayWorking = false;
        });
        task.setOnCancelled(e -> {
            progress.close();
            rayWorking = false;
        });
        task.setOnFailed(e -> {
            progress.close();
            rayWorking = false;
        });
        new Thread(task).start();
    }

    private void showRayParameters() {
        TextField numberField = NumericField.create(numberOfRays, 1, 1000000);
        TextField xAngleField = NumericField.create(rayXAnglerange * 1e3, 0, 100);
        TextField yAngleField = NumericField.create(rayYAnglerange * 1e3, 0, 100);
        TextField minEnergyField = NumericField.create(rayMinEnergy / ElectronBunch.E * 1e-3, 0, 100000);
        TextField maxEnergyField = NumericField.create(rayMaxEnergy / ElectronBunch.E * 1e-3, 0, 100000);
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(10));
        grid.add(new Label("Number of rays:"), 0, 0);
        grid.add(numberField, 1, 0);
        grid.add(new Label("X angular range, mrad:"), 0, 1);
        grid.add(xAngleField, 1, 1);
        grid.add(new Label("Y angular range, mrad:"), 0, 2);
        grid.add(yAngleField, 1, 2);
        grid.add(new Label("Min energy, keV:"), 0, 3);
        grid.add(minEnergyField, 1, 3);
        grid.add(new Label("Max energy, keV:"), 0, 4);
        grid.add(maxEnergyField, 1, 4);

        javafx.scene.control.Dialog<Button> dialog = new javafx.scene.control.Dialog<>();
        dialog.setTitle("Shadow parameters");
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(javafx.scene.control.ButtonType.OK, javafx.scene.control.ButtonType.CANCEL);
        dialog.setResultConverter(b -> b == javafx.scene.control.ButtonType.OK ? new Button() : null);
        dialog.showAndWait().ifPresent(r -> {
            numberOfRays = (int) NumericField.read(numberField, 1, 1000000, 1000);
            rayXAnglerange = NumericField.read(xAngleField, 0, 100, 0.5) * 1e-3;
            rayYAnglerange = NumericField.read(yAngleField, 0, 100, 0.5) * 1e-3;
            rayMinEnergy = NumericField.read(minEnergyField, 0, 100000, 25) * 1e3 * ElectronBunch.E;
            rayMaxEnergy = NumericField.read(maxEnergyField, 0, 100000, 35) * 1e3 * ElectronBunch.E;
        });
    }

    // ---- Options dialogs ----

    private void showLaserPolarization() {
        TextField ksi1 = NumericField.create(lpulse.getPolarization()[0], -1, 1);
        TextField ksi2 = NumericField.create(lpulse.getPolarization()[1], -1, 1);
        TextField ksi3 = NumericField.create(lpulse.getPolarization()[2], -1, 1);
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(10));
        grid.add(new Label("ksi1:"), 0, 0);
        grid.add(ksi1, 1, 0);
        grid.add(new Label("ksi2:"), 0, 1);
        grid.add(ksi2, 1, 1);
        grid.add(new Label("ksi3:"), 0, 2);
        grid.add(ksi3, 1, 2);

        javafx.scene.control.Dialog<Void> dialog = new javafx.scene.control.Dialog<>();
        dialog.setTitle("Laser light polarization");
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(javafx.scene.control.ButtonType.OK, javafx.scene.control.ButtonType.CANCEL);
        dialog.showAndWait().ifPresent(r -> {
            double k1 = NumericField.read(ksi1, -1, 1, 0);
            double k2 = NumericField.read(ksi2, -1, 1, 0);
            double k3 = NumericField.read(ksi3, -1, 1, 0);
            if (k1 * k1 + k2 * k2 + k3 * k3 <= 1) {
                lpulse.setPolarization(k1, k2, k3);
            } else {
                JOptionPane.showMessageDialog(null, "The sum of squares of ksi1, ksi2 and ksi3 must not exceed unity!", "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    private void showGraphParameters() {
        TextField xs = NumericField.create(xsize, 1, 10000);
        TextField ys = NumericField.create(ysize, 1, 10000);
        TextField xr = NumericField.create(xsize * xstep, 0, 100);
        TextField yr = NumericField.create(ysize * ystep, 0, 100);
        TextField er = NumericField.create(xsize * estep, 0, 20000000);
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(10));
        grid.add(new Label("x-size:"), 0, 0);
        grid.add(xs, 1, 0);
        grid.add(new Label("y-size:"), 0, 1);
        grid.add(ys, 1, 1);
        grid.add(new Label("x-range, mrad:"), 0, 2);
        grid.add(xr, 1, 2);
        grid.add(new Label("y-range, mrad:"), 0, 3);
        grid.add(yr, 1, 3);
        grid.add(new Label("xenergy-range, eV:"), 0, 4);
        grid.add(er, 1, 4);

        javafx.scene.control.Dialog<Void> dialog = new javafx.scene.control.Dialog<>();
        dialog.setTitle("Graphical parameters");
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(javafx.scene.control.ButtonType.OK, javafx.scene.control.ButtonType.CANCEL);
        dialog.showAndWait().ifPresent(r -> {
            xsize = (int) NumericField.read(xs, 1, 10000, 300);
            ysize = (int) NumericField.read(ys, 1, 10000, 200);
            xstep = NumericField.read(xr, 0, 100, 20) / xsize;
            ystep = NumericField.read(yr, 0, 100, 20) / ysize;
            estep = NumericField.read(er, 0, 20000000, 2000) / xsize;
        });
    }

    private void showNumericalParameters() {
        TextField gfN = NumericField.create(tsource.getNpGeometricFactor(), 1, 100000000);
        TextField emN = NumericField.create(tsource.getNpEmittance(), 1, 100000000);
        TextField prec = NumericField.create(tsource.getPrecision(), 1e-10, 0.1);
        TextField threads = NumericField.create(tsource.getThreadNumber(), 1, 100);
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(10));
        grid.add(new Label("Geometric factor Monte-Carlo points:"), 0, 0);
        grid.add(gfN, 1, 0);
        grid.add(new Label("Emittance Monte-Carlo points:"), 0, 1);
        grid.add(emN, 1, 1);
        grid.add(new Label("Integration precision:"), 0, 2);
        grid.add(prec, 1, 2);
        grid.add(new Label("Threads:"), 0, 3);
        grid.add(threads, 1, 3);

        javafx.scene.control.Dialog<Void> dialog = new javafx.scene.control.Dialog<>();
        dialog.setTitle("Numerical parameters");
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(javafx.scene.control.ButtonType.OK, javafx.scene.control.ButtonType.CANCEL);
        dialog.showAndWait().ifPresent(r -> {
            tsource.setNpGeometricFactor((int) NumericField.read(gfN, 1, 100000000, 50000));
            tsource.setNpEmittance((int) NumericField.read(emN, 1, 100000000, 30000));
            tsource.setPrecision(NumericField.read(prec, 1e-10, 0.1, 1e-4));
            tsource.setThreadNumber((int) NumericField.read(threads, 1, 100, Runtime.getRuntime().availableProcessors()));
        });
    }

    // ---- Save / load parameters ----

    private void saveParameters() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose a file to save Thompson source parameters");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("ini file", "*.ini"));
        File file = chooser.showSaveDialog(null);
        if (file == null) {
            return;
        }
        applyParameters();
        Properties prop = new Properties();
        prop.setProperty(paramNames[0], Double.toString(ebunch.getGamma() * ElectronBunch.MC2));
        prop.setProperty(paramNames[1], Double.toString(ebunch.getNumber() * ElectronBunch.E * 1e9));
        prop.setProperty(paramNames[2], Double.toString(ebunch.getDelgamma() * 200));
        prop.setProperty(paramNames[3], Double.toString(ebunch.getLength() * 2 / 3e-4));
        prop.setProperty(paramNames[4], Double.toString(ebunch.getEpsx() * 1e6));
        prop.setProperty(paramNames[5], Double.toString(ebunch.getEpsy() * 1e6));
        prop.setProperty(paramNames[6], Double.toString(ebunch.getBetax() * 1e3));
        prop.setProperty(paramNames[7], Double.toString(ebunch.getBetay() * 1e3));
        prop.setProperty(paramNames[8], Double.toString(lpulse.getPhotonEnergy() / ElectronBunch.E));
        prop.setProperty(paramNames[9], Double.toString(lpulse.getPulseEnergy() * 1e3));
        prop.setProperty(paramNames[10], Double.toString(lpulse.getLength() * 2 / 3e-4));
        prop.setProperty(paramNames[11], Double.toString(lpulse.getRlength() * 1e3));
        prop.setProperty(paramNames[12], Double.toString(lpulse.getFq() * 1e-6));
        prop.setProperty(paramNames[13], Double.toString(lpulse.getDelay() / 3e-4));
        prop.setProperty(paramNames[14], Double.toString(ebunch.getShift().get(0) * 1e3));
        prop.setProperty(paramNames[15], Double.toString(ebunch.getShift().get(1) * 1e3));
        prop.setProperty(paramNames[16], Double.toString(ebunch.getShift().get(2) * 1e3));
        prop.setProperty(paramNames[17], Double.toString(Math.acos(lpulse.getDirection().get(2)) * 1e3));
        try (FileWriter writer = new FileWriter(file)) {
            prop.store(writer, "Thomson source parameters");
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, "Error while writing to the file", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void loadParameters() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose a file to load Thompson source parameters from");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("ini file", "*.ini"));
        File file = chooser.showOpenDialog(null);
        if (file == null) {
            return;
        }
        Properties prop = new Properties();
        try (java.io.FileReader reader = new java.io.FileReader(file)) {
            prop.load(reader);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, "Error while reading the file", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        energyField.setText(prop.getProperty(paramNames[0], "50"));
        chargeField.setText(prop.getProperty(paramNames[1], "0.2"));
        spreadField.setText(prop.getProperty(paramNames[2], "0.25"));
        elengthField.setText(prop.getProperty(paramNames[3], "10"));
        eemitxField.setText(prop.getProperty(paramNames[4], "1"));
        eemityField.setText(prop.getProperty(paramNames[5], "1"));
        ebetaxField.setText(prop.getProperty(paramNames[6], "20"));
        ebetayField.setText(prop.getProperty(paramNames[7], "20"));
        phenergyField.setText(prop.getProperty(paramNames[8], "1.204"));
        pulseenergyField.setText(prop.getProperty(paramNames[9], "100"));
        pulselengthField.setText(prop.getProperty(paramNames[10], "10"));
        pulserelField.setText(prop.getProperty(paramNames[11], "0.35"));
        // The stored value is in MHz while the field is in Hz.
        pulsefreqField.setText(Double.toString(
                Double.parseDouble(prop.getProperty(paramNames[12], "0.001")) * 1e6));
        pulsedelayField.setText(prop.getProperty(paramNames[13], "0"));
        eshiftxField.setText(prop.getProperty(paramNames[14], "0"));
        eshiftyField.setText(prop.getProperty(paramNames[15], "0"));
        eshiftzField.setText(prop.getProperty(paramNames[16], "0"));
        pulseangleField.setText(prop.getProperty(paramNames[17], "52"));
        applyParameters();
    }

    // ---- Help (kept as a Swing JTextPane viewer) ----

    private void showHelp() {
        JTextPane textArea = new JTextPane();
        try {
            textArea.setPage(ThomsonFX.class.getResource("/thomsonsourcehelp/thomsonsourcehelp.html"));
        } catch (IOException e) {
            JOptionPane.showMessageDialog(null, "The help file does not exist!", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        textArea.addHyperlinkListener(e -> {
            if (e.getEventType() == javax.swing.event.HyperlinkEvent.EventType.ACTIVATED) {
                String ref = e.getDescription();
                if (ref != null && ref.startsWith("#")) {
                    textArea.scrollToReference(ref.substring(1));
                }
            }
        });
        textArea.setPreferredSize(new Dimension(600, 400));
        textArea.setEditable(false);
        JScrollPane scrollPane = new JScrollPane();
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setViewportView(textArea);
        JOptionPane.showMessageDialog(null, new Object[]{"Program description", scrollPane}, "Help", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showAbout() {
        String title = "Thomson source simulations";
        String version = getClass().getPackage() == null ? "" : getClass().getPackage().getImplementationVersion();
        if (version == null) {
            version = "";
        }
        JOptionPane.showMessageDialog(null, title + "\nVersion: " + version
                + "\nAuthor: Ruslan Feshchenko", "About TSourceXG", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
