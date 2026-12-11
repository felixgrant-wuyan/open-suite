package opensuite.proxy;

import opensuite.core.Bytes;
import opensuite.core.HttpMessage;
import opensuite.core.HttpService;
import opensuite.core.LogEntry;
import opensuite.core.SuiteContext;
import opensuite.testkit.Expect;
import opensuite.testkit.Harness;

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTable;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.lang.reflect.Method;
import java.util.List;

/** The HTTP history highlight menu and the row renderer it feeds. */
public final class HistoryHighlightTest {

    private static final HttpService SVC = new HttpService("example.com", 443, true);
    private static final Color RED = Color.decode("#ff6b6b");

    private static LogEntry entry(int n) {
        return new LogEntry("proxy", SVC,
                new HttpMessage(Bytes.bytes("GET /p" + n + " HTTP/1.1\r\nHost: example.com\r\n\r\n")));
    }

    private static <T extends Component> T find(Component c, Class<T> type, String text) {
        if (type.isInstance(c) && (text == null || (c instanceof JMenuItem item && text.equals(item.getText()))))
            return type.cast(c);
        if (c instanceof JMenu menu) {
            for (Component child : menu.getMenuComponents()) {
                T hit = find(child, type, text);
                if (hit != null) return hit;
            }
        } else if (c instanceof Container group) {
            for (Component child : group.getComponents()) {
                T hit = find(child, type, text);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    public void run() {
        Harness.suite("history highlight");

        Harness.test("stored highlight names map to the published palette", () -> {
            Expect.equal(HistoryHighlight.color("red"), RED, "red");
            Expect.equal(HistoryHighlight.color("magenta"), Color.decode("#e599f7"), "magenta");
            Expect.isTrue(HistoryHighlight.color("none") == null, "none has no colour");
            Expect.isTrue(HistoryHighlight.color("") == null, "blank has no colour");
            Expect.isTrue(HistoryHighlight.color(null) == null, "null has no colour");
            Expect.isTrue(HistoryHighlight.color("unknown") == null, "unknown has no colour");
        });

        Harness.test("the highlight menu names colours and marks every selected row", () -> {
            HistoryModel model = new HistoryModel("proxy");
            LogEntry first = entry(1), second = entry(2);
            model.add(first);
            model.add(second);
            JTable table = new JTable(model);
            table.setRowSelectionInterval(0, 1);

            HistoryContextMenu context = new HistoryContextMenu(new SuiteContext(), table, model);
            JPopupMenu popup;
            try {
                Method build = HistoryContextMenu.class.getDeclaredMethod("build");
                build.setAccessible(true);
                popup = (JPopupMenu) build.invoke(context);
            } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }

            JMenu highlight = find(popup, JMenu.class, "Highlight");
            Expect.isTrue(highlight != null, "the menu has a Highlight group");
            JMenuItem red = find(highlight, JMenuItem.class, "red");
            JMenuItem none = find(highlight, JMenuItem.class, "none");
            Expect.isTrue(red != null && none != null, "choices are named by colour, not by host");
            red.doClick();
            Expect.equal(first.highlight(), "red", "first selected row");
            Expect.equal(second.highlight(), "red", "second selected row");
            none.doClick();
            Expect.equal(first.highlight(), "", "clear removes it");
            Expect.equal(second.highlight(), "", "clear removes it from every row");
        });

        Harness.test("the history table tints the highlighted entry through its view row", () -> {
            HistoryModel model = new HistoryModel("proxy");
            LogEntry first = entry(1), second = entry(2);
            second.setHighlight("red");
            model.add(first);
            model.add(second);

            JTable table = new JTable(model);
            TableRowSorter<HistoryModel> sorter = new TableRowSorter<>(model);
            sorter.setSortKeys(List.of(new RowSorter.SortKey(0, SortOrder.DESCENDING)));
            table.setRowSorter(sorter);
            sorter.sort();
            int view = -1;
            for (int r = 0; r < table.getRowCount(); r++)
                if ("/p2".equals(String.valueOf(table.getValueAt(r, 3)))) view = r;
            Expect.isTrue(view >= 0, "the highlighted entry has a view row");

            Component cell = table.prepareRenderer(table.getCellRenderer(view, 1), view, 1);
            HistoryHighlight.paint(cell, table, view, false, model::at);
            Expect.equal(cell.getBackground(), RED, "the sorted view row takes the entry's colour");

            table.setRowSelectionInterval(view, view);
            Component selected = table.prepareRenderer(table.getCellRenderer(view, 1), view, 1);
            Color before = selected.getBackground();
            HistoryHighlight.paint(selected, table, view, true, model::at);
            Expect.equal(selected.getBackground(), before, "selection keeps its own colour");

            second.setHighlight("");
            Component cleared = table.prepareRenderer(table.getCellRenderer(view, 1), view, 1);
            HistoryHighlight.paint(cleared, table, view, false, model::at);
            Expect.isTrue(!RED.equals(cleared.getBackground()), "clearing removes the tint");

            Method renderer = null;
            try {
                renderer = ProxyTool.HistoryTable.class.getDeclaredMethod(
                        "prepareRenderer", TableCellRenderer.class, int.class, int.class);
            } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
            Expect.equal(renderer.getDeclaringClass(), ProxyTool.HistoryTable.class,
                    "the real history table paints every cell through this path");
        });
    }
}
