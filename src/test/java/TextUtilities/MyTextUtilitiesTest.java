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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Locale;

import javax.swing.JFormattedTextField;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for the formatted text field helpers.
 */
class MyTextUtilitiesTest {

    @BeforeEach
    void useDotDecimalSeparator() {
        // The application calls Locale.setDefault(new Locale("en", "US")) in
        // main(), so the decimal separator is a dot. Reproduce that here so
        // "5.5" parses as 5.5 rather than being truncated at the dot.
        Locale.setDefault(Locale.US);
    }

    @Test
    void integerFieldAcceptsInRangeValue() throws Exception {
        JFormattedTextField field = new JFormattedTextField();
        MyTextUtilities.changeIntegerFormattedTextField(field, 10, 1, 1000);
        assertEquals(10L, ((Number) field.getValue()).longValue());

        field.setText("500");
        field.commitEdit(); // must not throw
        assertEquals(500L, ((Number) field.getValue()).longValue());
    }

    @Test
    void integerFieldRejectsOutOfRangeValue() throws Exception {
        JFormattedTextField field = new JFormattedTextField();
        MyTextUtilities.changeIntegerFormattedTextField(field, 10, 1, 1000);

        field.setText("5000");
        assertThrows(Exception.class, field::commitEdit);
    }

    @Test
    void doubleFieldAcceptsInRangeValue() throws Exception {
        JFormattedTextField field = new JFormattedTextField();
        MyTextUtilities.changeDoubleFormattedTextField(field, 0.3, 0.0, 10.0, false);
        assertEquals(0.3, ((Number) field.getValue()).doubleValue(), 1e-9);

        field.setText("5.5");
        field.commitEdit(); // must not throw
        assertEquals(5.5, ((Number) field.getValue()).doubleValue(), 1e-9);
    }

    @Test
    void doubleFieldRejectsOutOfRangeValue() throws Exception {
        JFormattedTextField field = new JFormattedTextField();
        MyTextUtilities.changeDoubleFormattedTextField(field, 0.3, 0.0, 10.0, false);

        field.setText("20.0");
        assertThrows(Exception.class, field::commitEdit);
    }
}
