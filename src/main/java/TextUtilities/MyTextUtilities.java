/*
 * Copyright (C) 2015 Ruslan Feshchenko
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
package TextUtilities;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.Map;

import javax.swing.JFormattedTextField;
import javax.swing.JTextField;
import javax.swing.text.DefaultFormatterFactory;
import javax.swing.text.InternationalFormatter;
import javax.swing.text.NumberFormatter;

/**
 * Small helpers for numeric text fields used by the image filter UI.
 *
 * <p>This is a self-contained reimplementation of the subset of the original
 * {@code TextUtilities} library that the application uses, so the project no
 * longer depends on an external {@code TextUtilities.jar}.</p>
 *
 * @author Ruslan Feshchenko
 */
public final class MyTextUtilities {

    private MyTextUtilities() {
    }

    /**
     * Validates the value typed into a text field against the supplied bounds
     * and parses it as a double. On an empty, non-numeric, or out-of-bounds
     * value the previous (or default) text is restored and returned.
     *
     * @param min        minimal accepted value
     * @param max        maximal accepted value
     * @param field      the text field
     * @param str        default value shown on the first use
     * @param oldStrings map remembering the last valid text per field
     * @return the entered value, or the remembered/default value on error
     */
    public static Double TestValueWithMemory(double min, double max, JTextField field,
            String str, Map<JTextField, String> oldStrings) {
        String newStr = field.getText();
        if (newStr.isEmpty()) {
            return 0.0;
        }
        String oldStr = oldStrings.get(field);
        if (oldStr == null) {
            oldStr = str;
            oldStrings.put(field, str);
        }
        double value;
        try {
            value = Double.parseDouble(newStr);
        } catch (NumberFormatException e) {
            field.setText(oldStr);
            return Double.valueOf(oldStr);
        }
        if (value < min || value > max) {
            field.setText(oldStr);
            return Double.valueOf(oldStr);
        }
        oldStrings.replace(field, newStr);
        return value;
    }

    /**
     * Returns an integer {@link JFormattedTextField} with its edit, display and
     * default formatters clamped to the given range.
     *
     * @param initValue initial value
     * @param minValue  minimal value
     * @param maxValue  maximal value
     * @return the configured text field
     */
    public static JFormattedTextField getIntegerFormattedTextField(Integer initValue,
            Integer minValue, Integer maxValue) {
        JFormattedTextField box = new JFormattedTextField(initValue);
        configure(box, minValue, maxValue);
        return box;
    }

    /**
     * Updates the value and the bounds of an integer {@link JFormattedTextField}.
     *
     * @param box       the text field
     * @param initValue new value
     * @param minValue  new minimal value
     * @param maxValue  new maximal value
     */
    public static void changeIntegerFormattedTextField(JFormattedTextField box, Integer initValue,
            Integer minValue, Integer maxValue) {
        NumberFormatter formatter = new NumberFormatter(new DecimalFormat("#0"));
        box.setFormatterFactory(new DefaultFormatterFactory(formatter, formatter, formatter));
        configure(box, minValue, maxValue);
        box.setValue(initValue);
    }

    /**
     * Returns a double {@link JFormattedTextField} with its formatters clamped
     * to the given range, optionally using scientific notation.
     *
     * @param initValue  initial value
     * @param minValue   minimal value
     * @param maxValue   maximal value
     * @param scientific whether to use scientific notation
     * @return the configured text field
     */
    public static JFormattedTextField getDoubleFormattedTextField(Double initValue,
            Double minValue, Double maxValue, boolean scientific) {
        DecimalFormat format = scientific
                ? new DecimalFormat("0.####E00")
                : new DecimalFormat("0.####");
        NumberFormat edit = format, display = format, deflt = format;
        DefaultFormatterFactory factory = new DefaultFormatterFactory(
                new NumberFormatter(edit), new NumberFormatter(display), new NumberFormatter(deflt));
        JFormattedTextField box = new JFormattedTextField(factory, initValue);
        configure(box, minValue, maxValue);
        return box;
    }

    /**
     * Updates an existing double {@link JFormattedTextField} with a decimal
     * formatter clamped to the given range, optionally using scientific
     * notation.
     *
     * @param box        the text field
     * @param initValue  new value
     * @param minValue   new minimal value
     * @param maxValue   new maximal value
     * @param scientific whether to use scientific notation
     */
    public static void changeDoubleFormattedTextField(JFormattedTextField box, Double initValue,
            Double minValue, Double maxValue, boolean scientific) {
        DecimalFormat format = scientific
                ? new DecimalFormat("0.####E00")
                : new DecimalFormat("0.####");
        NumberFormatter formatter = new NumberFormatter(format);
        box.setFormatterFactory(new DefaultFormatterFactory(formatter, formatter, formatter));
        configure(box, minValue, maxValue);
        box.setValue(initValue);
    }

    /**
     * Clamps the edit, display and default formatters of a text field to the
     * supplied range and allows invalid intermediate input.
     */
    private static void configure(JFormattedTextField box, Comparable<?> minValue,
            Comparable<?> maxValue) {
        DefaultFormatterFactory factory = (DefaultFormatterFactory) box.getFormatterFactory();
        configure(factory.getEditFormatter(), minValue, maxValue);
        configure(factory.getDisplayFormatter(), minValue, maxValue);
        configure(factory.getDefaultFormatter(), minValue, maxValue);
    }

    private static void configure(javax.swing.JFormattedTextField.AbstractFormatter formatter,
            Comparable<?> minValue, Comparable<?> maxValue) {
        if (formatter instanceof InternationalFormatter f) {
            f.setMinimum(minValue);
            f.setMaximum(maxValue);
            f.setAllowsInvalid(true);
            f.setCommitsOnValidEdit(false);
        }
    }
}
