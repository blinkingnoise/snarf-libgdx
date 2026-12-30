package org.blinkingnoise.snarf;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;

/**
 * The status line above the playfield, after init_screen()/scorebox()
 * (MAIN.C:240-249, 300-307): six boxes with a label above each and big
 * digits in them, on a bar in the colour that goes with the tags. The bar
 * below the playfield has the same colour.
 * <p>
 * It has the values to show; one that is null leaves its box empty.
 */
record StatusLine(Integer tags, Long points, Long levelScore, long score, int level, long highScore) {

  // The bottom bar: the row below the playfield, y from -16 to 0.
  static final float BOTTOM_BAR_Y_PX = -Snarf.TILE_SIZE;

  private static final int BAR_WIDTH = 41 * Snarf.TILE_SIZE;
  private static final int BAR_Y = 20 * Snarf.TILE_SIZE;
  private static final int BAR_HEIGHT = 2 * Snarf.TILE_SIZE;
  private static final int BOX_Y = BAR_Y + 1;
  private static final int BOX_HEIGHT = 20;
  private static final int LABEL_Y = BAR_Y + 21;
  private static final int DIGIT_Y = BAR_Y + 4;
  private static final int DIGIT_WIDTH = 14;

  void draw(Batch batch, Painter painter) {
    // The original's colour slot 11, which it sets to the number of tags.
    Color color = tags == null ? Ega.slot(11) : Ega.color(tags);
    painter.fill(batch, 0, BAR_Y, BAR_WIDTH, BAR_HEIGHT, color);
    painter.fill(batch, 0, BOTTOM_BAR_Y_PX, BAR_WIDTH, Snarf.TILE_SIZE, color);
    drawBox(batch, painter, 48, 2, "TAGS", tags);
    drawBox(batch, painter, 100, 4, "POINTS", points);
    drawBox(batch, painter, 180, 6, "LEVEL SCORE", levelScore);
    drawBox(batch, painter, 286, 8, "SCORE", score);
    drawBox(batch, painter, 426, 3, "LEVEL", level);
    drawBox(batch, painter, 496, 8, "HIGH SCORE", highScore);
  }

  /** A white frame, black inside, with room for a number of digits, and the label centred above it, white on black. */
  private static void drawBox(Batch batch, Painter painter, int x, int digits, String label, Number value) {
    int width = DIGIT_WIDTH * digits + 9;
    painter.fill(batch, x, BOX_Y, width, BOX_HEIGHT, Color.WHITE);
    painter.fill(batch, x + 1, BOX_Y + 1, width - 2, BOX_HEIGHT - 2, Color.BLACK);
    painter.text(batch, label, x + (width - painter.width(label)) / 2, LABEL_Y, Color.WHITE, Color.BLACK);
    if (value != null) {
      painter.number(batch, value.longValue(), x + 6 + DIGIT_WIDTH * digits, DIGIT_Y, Ega.slot(3));
    }
  }
}
