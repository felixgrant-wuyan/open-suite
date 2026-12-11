package opensuite.proxy;

import opensuite.core.LogEntry;

import javax.swing.JComponent;
import javax.swing.JTable;
import java.awt.Color;
import java.awt.Component;
import java.util.function.IntFunction;

/**
 * The palette and row painting shared by the HTTP history highlight menu and
 * the table renderer. A highlight is stored on the entry by name; the name is
 * turned into a colour only when the row is painted.
 */
final class HistoryHighlight {

    /** Menu order and stored value for each colour, including the clear choice. */
    static final String[][] OPTIONS = {
            {"", "none"}, {"#ff6b6b", "red"}, {"#ffa94d", "orange"}, {"#ffe066", "yellow"},
            {"#8ce99a", "green"}, {"#66d9e8", "cyan"}, {"#74c0fc", "blue"},
            {"#faa2c1", "pink"}, {"#e599f7", "magenta"}, {"#ced4da", "grey"}
    };

    private HistoryHighlight() { }

    /** The colour for a stored highlight name, or null for none or an unknown name. */
    static Color color(String name) {
        if (name == null || name.isBlank()) return null;
        for (String[] option : OPTIONS) {
            if (option[1].equals(name) && !option[0].isEmpty()) return Color.decode(option[0]);
        }
        return null;
    }

    /**
     * Tint one rendered cell from the entry behind its view row. Selection
     * keeps the table's own colours, and an unknown or absent highlight leaves
     * the renderer as it was. The resolver receives a model row, so a sorted
     * view still tints the entry the user clicked.
     */
    static void paint(Component cell, JTable table, int row, boolean selected, IntFunction<LogEntry> at) {
        if (!(cell instanceof JComponent j) || table == null || selected
                || row < 0 || row >= table.getRowCount()) return;
        int modelRow;
        try { modelRow = table.convertRowIndexToModel(row); }
        catch (IllegalArgumentException e) { return; }
        LogEntry entry = at.apply(modelRow);
        Color tint = entry == null ? null : color(entry.highlight());
        if (tint == null) return;
        j.setBackground(tint);
        j.setOpaque(true);
        j.setForeground(Color.BLACK);
    }
}
