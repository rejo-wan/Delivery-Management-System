package com.deliveryapp.ui;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.Node;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Non-editable table equivalent to the QTableWidget used by the source. A table is either a "data"
 * table (several columns) or a single-column "message" table showing an empty-state text; the
 * deliveryman handlers use that distinction exactly like {@code columnCount() < 7} in C++.
 */
public final class OrderTable extends TableView<OrderTable.Row> {

    /** One display row: cell texts, optional per-cell CSS and an optional action-cell builder. */
    public static final class Row {
        private final List<String> text = new ArrayList<>();
        private final List<String> style = new ArrayList<>();
        private Supplier<Node> action;

        public Row add(String t) {
            text.add(t);
            style.add("");
            return this;
        }

        public Row add(String t, String css) {
            text.add(t);
            style.add(css);
            return this;
        }

        public Row action(Supplier<Node> builder) {
            this.action = builder;
            return this;
        }

        public String text(int i) {
            return text.get(i);
        }
    }

    public enum Selection { NONE, SINGLE_ROW, DEFAULT }

    private final double rowHeight;
    private final boolean stretchLast;
    private final double actionWidth;
    private boolean messageOnly;
    private int dataColumns;

    public OrderTable(double rowHeight, boolean stretchLast, double actionWidth, Selection selection) {
        this.rowHeight = rowHeight;
        this.stretchLast = stretchLast;
        this.actionWidth = actionWidth;
        setEditable(false);
        setColumnResizePolicy(UNCONSTRAINED_RESIZE_POLICY);
        setPlaceholder(new javafx.scene.control.Label(""));
        getStyleClass().add("order-table");
        if (selection == Selection.NONE) {
            // QAbstractItemView::NoSelection
            getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> {
                if (b != null && b.intValue() >= 0) {
                    getSelectionModel().clearSelection();
                }
            });
            setFocusTraversable(false);
        } else if (selection == Selection.SINGLE_ROW) {
            getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        }
        setMinHeight(120);
    }

    /** True while the table only shows the single "Message" column. */
    public boolean isMessageOnly() {
        return messageOnly;
    }

    public int columnCount() {
        return messageOnly ? 1 : dataColumns;
    }

    /** QTableWidget::currentRow(): selected row or -1. */
    public int currentRow() {
        return getSelectionModel().getSelectedIndex();
    }

    public String cellText(int row, int col) {
        if (row < 0 || row >= getItems().size()) {
            return null;
        }
        Row r = getItems().get(row);
        return col < r.text.size() ? r.text.get(col) : null;
    }

    /** Equivalent of table->clear(); setRowCount(...); setHorizontalHeaderLabels(...) + items. */
    public void showRows(List<String> headers, List<Row> rows) {
        messageOnly = false;
        dataColumns = headers.size();
        getSelectionModel().clearSelection();
        getColumns().clear();
        setFixedCellSize(rowHeight);
        for (int c = 0; c < headers.size(); c++) {
            final int col = c;
            TableColumn<Row, String> tc = new TableColumn<>(headers.get(c));
            tc.setSortable(false);
            tc.setReorderable(false);
            boolean isAction = rows.stream().anyMatch(r -> r.action != null) && c == headers.size() - 1;
            tc.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    col < cd.getValue().text.size() ? cd.getValue().text.get(col) : ""));
            if (isAction) {
                tc.setCellFactory(x -> new TableCell<>() {
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        Row r = (empty || getIndex() < 0 || getIndex() >= getTableView().getItems().size())
                                ? null : getTableView().getItems().get(getIndex());
                        if (r == null || r.action == null) {
                            setGraphic(null);
                            setText(null);
                        } else {
                            setText(null);
                            setGraphic(r.action.get());
                        }
                    }
                });
            } else {
                tc.setCellFactory(x -> new TableCell<>() {
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty || getIndex() < 0 || getIndex() >= getTableView().getItems().size()) {
                            setText(null);
                            setStyle("");
                        } else {
                            Row r = getTableView().getItems().get(getIndex());
                            setText(item);
                            setStyle(col < r.style.size() ? r.style.get(col) : "");
                        }
                    }
                });
            }
            getColumns().add(tc);
        }
        getItems().setAll(rows);
        sizeColumns(headers, rows);
        double h = 34 + rows.size() * rowHeight + 6;
        setPrefHeight(Math.max(150, Math.min(h, 34 + 8 * rowHeight + 6)));
    }

    /** Replaces the table by the single-column empty-state message (QHeaderView::Stretch). */
    public void showMessage(String message) {
        messageOnly = true;
        dataColumns = 1;
        getSelectionModel().clearSelection();
        getColumns().clear();
        setFixedCellSize(34);
        TableColumn<Row, String> tc = new TableColumn<>("Message");
        tc.setSortable(false);
        tc.setReorderable(false);
        tc.setCellValueFactory(cd -> new ReadOnlyStringWrapper(cd.getValue().text.get(0)));
        tc.prefWidthProperty().bind(widthProperty().subtract(24));
        getColumns().add(tc);
        getItems().setAll(new Row().add(message));
        setPrefHeight(34 + 34 + 6 + 40);
    }

    private void sizeColumns(List<String> headers, List<Row> rows) {
        Font normal = Font.font("Segoe UI", 13);
        Font bold = Font.font("Segoe UI", FontWeight.BOLD, 13);
        double total = 0;
        double[] widths = new double[headers.size()];
        for (int c = 0; c < headers.size(); c++) {
            double w = measure(headers.get(c), bold) + 32;
            boolean isAction = rows.stream().anyMatch(r -> r.action != null) && c == headers.size() - 1;
            if (isAction) {
                w = Math.max(w, actionWidth);
            } else {
                for (Row r : rows) {
                    String t = r.text.get(c);
                    Font f = r.style.get(c).contains("bold") ? bold : normal;
                    w = Math.max(w, measure(t, f) + 28);
                }
            }
            widths[c] = w;
            total += w;
        }
        for (int c = 0; c < headers.size(); c++) {
            TableColumn<Row, ?> tc = getColumns().get(c);
            if (stretchLast && c == headers.size() - 1) {
                final double others = total - widths[c];
                final double own = widths[c];
                tc.prefWidthProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(
                        () -> Math.max(own, getWidth() - others - 20), widthProperty()));
            } else {
                tc.setPrefWidth(widths[c]);
            }
        }
    }

    private static double measure(String s, Font f) {
        Text t = new Text(s == null ? "" : s);
        t.setFont(f);
        return t.getLayoutBounds().getWidth();
    }
}
