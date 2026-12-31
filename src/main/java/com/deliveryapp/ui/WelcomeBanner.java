package com.deliveryapp.ui;

import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

/**
 * Dashboard welcome banner: greeting with the (real) user name, a sub-line and decorative artwork.
 * The artwork is dropped on narrow windows so the text never collides with it.
 */
final class WelcomeBanner extends StackPane {
    static final double HEIGHT = 168;
    private static final double ART_MIN_WIDTH = 760;
    private static final double FADE = 120;

    private final Text prefix = new Text();
    private final Text name = new Text();
    private final Text suffix = new Text();
    private final HBox row = new HBox(10);
    private ImageView art;
    private Region artFade;
    private double naturalW;
    private double naturalH;

    WelcomeBanner(String themeClass, Node leftArt, String rightArtImage, Node subtitle) {
        getStyleClass().addAll("banner", themeClass);
        setMinHeight(HEIGHT);
        setPrefHeight(HEIGHT);
        setMaxHeight(HEIGHT);

        prefix.getStyleClass().add("banner-title");
        name.getStyleClass().addAll("banner-title", "banner-name");
        suffix.getStyleClass().add("banner-title");
        TextFlow title = new TextFlow(prefix, name, suffix);

        Region swoosh = new Region();
        swoosh.getStyleClass().add("banner-swoosh");
        swoosh.setMinSize(230, 5);
        swoosh.setPrefSize(230, 5);
        swoosh.setMaxSize(230, 5);

        VBox text = new VBox(9, title, subtitle, swoosh);
        text.setAlignment(Pos.CENTER_LEFT);
        text.setPadding(new Insets(0, 24, 0, 0));
        VBox.setMargin(swoosh, new Insets(4, 0, 0, 0));

        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(0, 0, 0, 22));
        if (leftArt != null) {
            row.getChildren().add(leftArt);
        } else {
            Region bar = new Region();
            bar.getStyleClass().add("banner-bar");
            bar.setMinWidth(5);
            bar.setPrefWidth(5);
            bar.setMaxWidth(5);
            bar.setMinHeight(98);
            bar.setMaxHeight(98);
            row.getChildren().add(bar);
            row.setSpacing(22);
        }
        row.getChildren().add(text);
        row.setPickOnBounds(false);

        if (rightArtImage != null) {
            naturalW = Art.image(rightArtImage).getWidth();
            naturalH = Art.image(rightArtImage).getHeight();
            art = Art.viewH(rightArtImage, HEIGHT - 4);
            artFade = new Region();
            artFade.getStyleClass().add(themeClass.replace("banner-", "banner-fade-"));
            artFade.setMinWidth(FADE);
            artFade.setPrefWidth(FADE);
            artFade.setMaxWidth(FADE);
            artFade.setMouseTransparent(true);
            StackPane.setAlignment(art, Pos.CENTER_RIGHT);
            StackPane.setAlignment(artFade, Pos.CENTER_RIGHT);
            getChildren().addAll(art, artFade);
        }
        getChildren().add(row);
        StackPane.setAlignment(row, Pos.CENTER_LEFT);

        Rectangle clip = new Rectangle();
        clip.setArcWidth(40);
        clip.setArcHeight(40);
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);

        widthProperty().addListener((o, x, w) -> fitArt());
    }

    /**
     * Shows as much of the right-hand artwork as fits beside the text (cropping its left part and fading
     * that edge into the banner), and hides it when there is not enough room.
     */
    private void fitArt() {
        if (art == null || getWidth() <= 0) {
            return;
        }
        double scale = (HEIGHT - 4) / naturalH;
        double full = naturalW * scale;
        double avail = getWidth() - row.prefWidth(-1) - 12;
        double artW = Math.min(full, avail);
        boolean show = artW >= 250 && getWidth() >= ART_MIN_WIDTH;
        Motion.setShown(art, show);
        boolean cut = show && artW < full - 2;
        Motion.setShown(artFade, cut);
        if (show) {
            art.setViewport(new Rectangle2D(naturalW - artW / scale, 0, artW / scale, naturalH));
            art.setFitHeight(HEIGHT - 4);
            artFade.setTranslateX(-(artW - FADE));
        }
    }

    /** e.g. ("Welcome, ", "Shanto", "!") - the middle part is highlighted in the theme colour. */
    void setTitle(String before, String highlighted, String after) {
        prefix.setText(before);
        name.setText(highlighted);
        suffix.setText(after);
        fitArt();
    }
}
