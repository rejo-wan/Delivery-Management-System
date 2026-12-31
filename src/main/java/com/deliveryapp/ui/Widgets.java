package com.deliveryapp.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;

/** Small factory helpers shared by the views. */
final class Widgets {
    private Widgets() {
    }

    static Button button(String text, String... styleClasses) {
        Button b = new Button(text);
        b.getStyleClass().addAll(styleClasses);
        b.setTextAlignment(TextAlignment.CENTER);
        b.setMnemonicParsing(false);
        Motion.feedback(b);
        return b;
    }

    static Label label(String text, String... styleClasses) {
        Label l = new Label(text);
        l.getStyleClass().addAll(styleClasses);
        return l;
    }

    /** QGroupBox look: bordered white card with a coloured title. */
    static VBox groupBox(String title) {
        VBox box = new VBox(10);
        box.getStyleClass().add("group-box");
        box.setPadding(new Insets(12, 18, 16, 18));
        Label t = new Label(title);
        t.getStyleClass().add("group-title");
        box.getChildren().add(t);
        return box;
    }

    /** Button with an icon + text graphic (the text stays the button's own text, so it keeps its handlers). */
    static Button iconButton(String text, Icons.Id icon, double iconSize, String... styleClasses) {
        Button b = button(text, styleClasses);
        b.setGraphic(Icons.of(icon, iconSize));
        b.setGraphicTextGap(8);
        b.setContentDisplay(ContentDisplay.LEFT);
        return b;
    }

    /**
     * Large gradient quick-action card (icon, title, subtitle, arrow). It is a normal {@link Button}: the caller
     * sets the action handler exactly as before.
     */
    static Button actionCard(Icons.Id icon, String title, String subtitle, String colorClass) {
        Button b = new Button();
        b.getStyleClass().addAll("action-card", colorClass);
        b.setMnemonicParsing(false);
        b.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        b.setAccessibleText(title.replace('\n', ' '));
        b.setMinWidth(0);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setMinHeight(ACTION_H);
        b.setPrefHeight(ACTION_H);
        b.setMaxHeight(ACTION_H);

        Region ic = Icons.of(icon, 38);
        ic.getStyleClass().add("action-icon");
        Label t = new Label(title);
        t.getStyleClass().add("action-title");
        t.setMinWidth(Region.USE_PREF_SIZE);
        VBox text = new VBox(3, t);
        text.setAlignment(Pos.CENTER_LEFT);
        if (subtitle != null && !subtitle.isEmpty()) {
            Label s = new Label(subtitle);
            s.getStyleClass().add("action-sub");
            s.setMinWidth(Region.USE_PREF_SIZE);
            text.getChildren().add(s);
        }
        StackPane arrow = new StackPane(Icons.of(Icons.Id.ARROW_FORWARD, 15));
        arrow.getStyleClass().add("action-arrow");
        arrow.setMinSize(30, 30);
        arrow.setPrefSize(30, 30);
        arrow.setMaxSize(30, 30);
        HBox row = new HBox(14, ic, text, spacer(), arrow);
        row.setAlignment(Pos.CENTER_LEFT);
        row.prefWidthProperty().bind(b.widthProperty().subtract(40));
        // narrow cards switch to a tighter look (smaller type, icon and gaps)
        b.widthProperty().addListener((o, a, w) -> {
            boolean tight = w.doubleValue() > 0 && w.doubleValue() < 300;
            if (tight != b.getStyleClass().contains("compact")) {
                if (tight) {
                    b.getStyleClass().add("compact");
                } else {
                    b.getStyleClass().remove("compact");
                }
                row.setSpacing(tight ? 10 : 14);
            }
        });
        row.setMouseTransparent(true);
        b.setGraphic(row);
        Motion.lift(b);
        return b;
    }

    private static final double ACTION_H = 112;

    /** Responsive grid for the quick-action cards: one row of N on wide windows, two columns when narrow. */
    static GridPane actionGrid(double gap, Button... cards) {
        GridPane g = new GridPane();
        g.setHgap(gap);
        g.setVgap(gap);
        final int n = cards.length;
        Runnable layout = () -> {
            int cols = g.getWidth() > 0 && g.getWidth() < 1000 ? 2 : n;
            g.getChildren().clear();
            g.getColumnConstraints().clear();
            for (int c = 0; c < cols; c++) {
                ColumnConstraints cc = new ColumnConstraints();
                cc.setPercentWidth(100.0 / cols);
                cc.setHgrow(Priority.ALWAYS);
                g.getColumnConstraints().add(cc);
            }
            for (int i = 0; i < n; i++) {
                GridPane.setHgrow(cards[i], Priority.ALWAYS);
                g.add(cards[i], i % cols, i / cols);
            }
            g.getRowConstraints().clear();
            g.requestLayout();
        };
        g.setMaxHeight(Region.USE_PREF_SIZE);
        layout.run();
        final int[] last = {n};
        g.widthProperty().addListener((o, a, w) -> {
            int cols = w.doubleValue() > 0 && w.doubleValue() < 1000 ? 2 : n;
            if (cols != last[0]) {
                last[0] = cols;
                // never restructure the grid in the middle of a layout pass
                javafx.application.Platform.runLater(layout);
            }
        });
        return g;
    }

    /** Rounded white section card with an accent icon and title; callers append the body nodes. */
    static VBox section(Icons.Id icon, String title) {
        VBox box = new VBox(14);
        box.getStyleClass().add("section-card");
        box.setPadding(new Insets(18, 22, 20, 22));
        Region ic = Icons.of(icon, 20);
        ic.getStyleClass().add("section-icon");
        Label t = new Label(title);
        t.getStyleClass().add("section-heading");
        HBox head = new HBox(10, ic, t);
        head.setAlignment(Pos.CENTER_LEFT);
        head.getStyleClass().add("section-head");
        box.getChildren().add(head);
        return box;
    }

    /** Equal-width row of action buttons, like QHBoxLayout with equal stretch. */
    static HBox equalRow(double spacing, Button... buttons) {
        HBox row = new HBox(spacing);
        row.setAlignment(Pos.CENTER);
        for (Button b : buttons) {
            b.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(b, Priority.ALWAYS);
            row.getChildren().add(b);
        }
        return row;
    }

    static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    /** Vertical stretch (QVBoxLayout::addStretch). */
    static Region spacer2() {
        Region r = new Region();
        VBox.setVgrow(r, Priority.ALWAYS);
        return r;
    }

    static TextArea readOnlyArea() {
        TextArea a = new TextArea();
        a.setEditable(false);
        a.setWrapText(false);
        return a;
    }
}
