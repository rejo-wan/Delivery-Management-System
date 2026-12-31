package com.deliveryapp.ui;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** One figure of an overview/summary card (icon badge, big number, caption). Display only. */
final class StatTile extends VBox {
    private final Label value = new Label("0");

    StatTile(Icons.Id icon, String title, String caption, String colorClass) {
        super(2);
        getStyleClass().addAll("stat-tile", colorClass);
        setAlignment(Pos.CENTER);
        StackPane badge = new StackPane(Icons.of(icon, 22));
        badge.getStyleClass().add("stat-badge");
        badge.setMinSize(46, 46);
        badge.setPrefSize(46, 46);
        badge.setMaxSize(46, 46);
        value.getStyleClass().add("stat-value");
        Label t = new Label(title);
        t.getStyleClass().add("stat-title");
        t.setWrapText(true);
        t.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        t.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        Label c = new Label(caption);
        c.getStyleClass().add("stat-caption");
        c.setWrapText(true);
        c.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        c.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        getChildren().addAll(badge, value, t, c);
    }

    void setValue(int n) {
        value.setText(Integer.toString(n));
    }
}
