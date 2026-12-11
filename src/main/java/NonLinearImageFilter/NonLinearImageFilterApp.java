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

import java.util.Locale;
import java.util.ResourceBundle;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * JavaFX user interface for the non-linear image filter.
 * @author Ruslan Feshchenko
 * @version 1.0
 *
 * <p>The window is described by {@code NonLinearImageFilter.fxml} and driven by
 * {@link NonLinearImageFilterController}; the numerical core is still the
 * Swing-independent {@link CrankNicholson2D.CrankNicholson2D} solver.</p>
 */
public final class NonLinearImageFilterApp extends Application {

    /** Name of the light theme stylesheet. */
    static final String LIGHT_THEME = "/NonLinearImageFilter/theme-light.css";
    /** Name of the dark theme stylesheet. */
    static final String DARK_THEME = "/NonLinearImageFilter/theme-dark.css";

    @Override
    public void start(Stage primaryStage) throws Exception {
        ResourceBundle bundle = ResourceBundle.getBundle("NonLinearImageFilter/Bundle");
        FXMLLoader loader = new FXMLLoader(
                NonLinearImageFilterApp.class.getResource("NonLinearImageFilter.fxml"), bundle);
        Parent root = loader.load();

        NonLinearImageFilterController controller = loader.getController();

        Scene scene = new Scene(root, 900, 660);
        scene.getStylesheets().add(LIGHT_THEME);
        controller.setScene(scene);

        primaryStage.setTitle(bundle.getString("NonLinearImageFilter.title"));
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    /**
     * Launches the application.
     *
     * @param args the first argument selects the locale (for example {@code ru})
     */
    public static void main(String[] args) {
        if (args.length > 0) {
            Locale.setDefault(new Locale(args[0], "US"));
        } else {
            Locale.setDefault(new Locale("en", "US"));
        }
        launch(args);
    }
}
