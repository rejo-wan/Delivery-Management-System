package com.deliveryapp.ui;

import javafx.animation.Animation;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.Window;

import java.util.ArrayList;
import java.util.List;

/** Shared chrome of the three dashboards: themed header bar, scrolling content column and footer band. */
abstract class DashboardBase extends BorderPane implements Screen {
    protected final VBox content = new VBox(18);
    private Runnable returnToMain = () -> { };
    protected final Button logoutButton = Widgets.iconButton("Logout", Icons.Id.PERSON, 17, "btn-header");
    protected final Button exitButton = Widgets.iconButton("Back", Icons.Id.ARROW_BACK, 15, "btn-header");
    private Animation entrance;

    DashboardBase(DashTheme theme) {
        getStyleClass().addAll("page-bg", theme.css);

        // ---- header
        ImageView logo = Art.viewH(theme.logo, 46);
        Region sep = new Region();
        sep.getStyleClass().add("header-sep");
        sep.setMinSize(1, 44);
        sep.setPrefSize(1, 44);
        sep.setMaxSize(1, 44);
        Text strong = new Text(theme.titleStrong);
        strong.getStyleClass().add("header-title");
        Text light = new Text(theme.titleLight);
        light.getStyleClass().addAll("header-title", "header-title-light");
        VBox titles = new VBox(1, new TextFlow(strong, light));
        titles.setAlignment(Pos.CENTER_LEFT);
        if (!theme.subtitle.isEmpty()) {
            Label sub = new Label(theme.subtitle);
            sub.getStyleClass().add("header-subtitle");
            titles.getChildren().add(sub);
        }
        HBox bar = new HBox(14, logo, sep, titles, Widgets.spacer(), logoutButton, exitButton);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(0, 26, 0, 26));
        StackPane header = new StackPane(Decor.ribbons(), bar);
        header.getStyleClass().add("dash-header");
        header.setMinHeight(80);
        header.setPrefHeight(80);
        header.setMaxHeight(80);

        // ---- content
        content.setPadding(new Insets(22, 26, 26, 26));
        content.getStyleClass().add("dash-content");
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("dash-scroll");

        // ---- footer
        Text fStrong = new Text(theme.footerStrong);
        fStrong.getStyleClass().add("footer-strong");
        Text fNormal = new Text(theme.footerNormal);
        fNormal.getStyleClass().add("footer-normal");
        Region fIcon = Icons.of(Icons.Id.SHIELD_CHECK, 20);
        fIcon.getStyleClass().add("footer-icon");
        Region fSep = new Region();
        fSep.getStyleClass().add("footer-sep");
        fSep.setMinSize(1, 20);
        fSep.setPrefSize(1, 20);
        fSep.setMaxSize(1, 20);
        HBox line = new HBox(12, fIcon, fStrong);
        if (!theme.footerNormal.isEmpty()) {
            if (theme == DashTheme.CUSTOMER) {
                line.getChildren().add(new Text("•"));
                ((Text) line.getChildren().get(2)).getStyleClass().add("footer-normal");
            } else {
                line.getChildren().add(fSep);
            }
            line.getChildren().add(fNormal);
        }
        line.setAlignment(Pos.CENTER);
        StackPane footerContent = new StackPane(line);
        footerContent.setAlignment(Pos.CENTER);
        if (!theme.footerRight.isEmpty()) {
            Label right = new Label(theme.footerRight);
            right.getStyleClass().add("footer-right");
            StackPane.setAlignment(right, Pos.CENTER_RIGHT);
            StackPane.setMargin(right, new Insets(10, 28, 0, 0));
            footerContent.getChildren().add(right);
        }
        StackPane footer = new StackPane(Decor.wave(), footerContent);
        footer.getStyleClass().add("dash-footer");
        footer.setMinHeight(58);
        footer.setPrefHeight(58);
        footer.setMaxHeight(58);
        StackPane.setMargin(line, new Insets(14, 0, 0, 0));

        setTop(header);
        setCenter(scroll);
        setBottom(footer);

        // Logout and "< Back" both return to the landing page in the source (returnToMainCallback).
        logoutButton.setOnAction(e -> returnToMain.run());
        exitButton.setOnAction(e -> returnToMain.run());
    }

    public void setReturnToMainCallback(Runnable callback) {
        this.returnToMain = callback;
    }

    @Override
    public Node node() {
        return this;
    }

    protected Window window() {
        return getScene() == null ? null : getScene().getWindow();
    }

    /** Visual only: sections slide/fade in one after another when the dashboard is shown. */
    @Override
    public void onShown() {
        if (entrance != null) {
            entrance.stop();
        }
        List<Node> sections = new ArrayList<>();
        for (Node n : content.getChildren()) {
            if (n.isVisible()) {
                sections.add(n);
            }
        }
        entrance = Motion.cascade(sections);
    }

    @Override
    public void onHidden() {
        if (entrance != null) {
            entrance.stop();
            entrance = null;
            for (Node n : content.getChildren()) {
                n.setOpacity(1);
                n.setTranslateY(0);
            }
        }
    }
}
