package school.swe2040.restaurant.customer;

import javafx.scene.Group;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.transform.Scale;

/**
 * Small hand-drawn style line illustrations used as quiet decoration.
 * They are drawn in code from a few curve commands (SVG path strings), so no
 * image files are needed and they stay sharp at any size. Outline only, no
 * fill, in the palette's dusty rose, to echo thin line-art menu accents.
 */
final class Accents {

    private static final double BASE_WIDTH = 120;
    private static final double BASE_HEIGHT = 190;

    private Accents() {
    }

    /**
     * A leafy sprig: one curved stem with leaf outlines on both sides.
     * {@code scale} 1.0 is about 120 x 190 pixels. The result ignores mouse
     * clicks so it can sit on top of other content without blocking buttons.
     */
    static Pane sprig(double scale, double opacity) {
        String[] outlines = {
                // stem
                "M60 188 C56 150 64 110 58 70 C55 50 58 30 62 8",
                // left leaves, bottom to top
                "M59 150 C38 148 22 134 18 112 C40 114 56 128 59 150",
                "M59 112 C40 106 28 92 28 72 C46 78 58 92 59 112",
                "M60 76 C44 68 36 54 38 36 C52 42 60 56 60 76",
                // right leaves, bottom to top
                "M60 132 C80 126 96 112 100 90 C80 94 64 108 60 132",
                "M60 96 C78 88 90 74 90 54 C74 60 62 74 60 96",
                "M61 58 C74 50 82 38 82 22 C70 28 62 40 61 58",
                // leaf centre veins
                "M59 150 C44 140 32 128 22 114",
                "M59 112 C46 100 36 88 30 74",
                "M60 132 C76 120 88 106 98 92",
                "M60 96 C74 84 84 70 88 56"
        };
        Group group = new Group();
        for (String outline : outlines) {
            SVGPath path = new SVGPath();
            path.setContent(outline);
            path.setFill(Color.TRANSPARENT);
            path.setStroke(Color.web("#D9A09A"));
            path.setStrokeWidth(1.4);
            path.setStrokeLineCap(StrokeLineCap.ROUND);
            group.getChildren().add(path);
        }
        group.getTransforms().add(new Scale(scale, scale, 0, 0));

        // A fixed-size wrapper so layout panes know the sprig's real size.
        Pane box = new Pane(group);
        box.setPrefSize(BASE_WIDTH * scale, BASE_HEIGHT * scale);
        box.setMinSize(BASE_WIDTH * scale, BASE_HEIGHT * scale);
        box.setMaxSize(BASE_WIDTH * scale, BASE_HEIGHT * scale);
        box.setOpacity(opacity);
        box.setMouseTransparent(true);
        return box;
    }
}
