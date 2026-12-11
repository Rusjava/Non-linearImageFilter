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

/**
 * Entry point for the JavaFX application.
 * @author Ruslan Feshchenko
 * @version 1.0
 *
 * <p>When the main class itself extends {@code Application}, the JavaFX
 * runtime prints "JavaFX runtime components are missing" if the application is
 * started from the class path. Keeping the JVM entry point in this small class
 * and starting the application from here avoids that check, so the packaged
 * JAR continues to work with the manifest class path.</p>
 */
public final class Launcher {

    private Launcher() {
    }

    /**
     * Starts the application.
     *
     * @param args command-line arguments; the first argument selects the
     *        locale (for example {@code ru} for Russian)
     */
    public static void main(String[] args) {
        NonLinearImageFilterApp.main(args);
    }
}
