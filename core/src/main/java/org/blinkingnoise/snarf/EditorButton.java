package org.blinkingnoise.snarf;

import com.badlogic.gdx.graphics.g2d.Batch;

/**
 * A button of the level editor that shows the key it stands for. Position
 * and size are pixels of the playfield, like those of {@link Painter}.
 */
record EditorButton(Painter painter, String key, String label, float x, float y, Runnable action) {

  static final int HEIGHT = 12;
  private static final int MARGIN = 4;
  // Between the key and what it does.
  private static final int GAP = 6;

  float width() {
    return painter.width(key) + GAP + painter.width(label) + 2 * MARGIN;
  }

  boolean contains(float pointX, float pointY) {
    return pointX >= x && pointX < x + width() && pointY >= y && pointY < y + HEIGHT;
  }

  void draw(Batch batch) {
    painter.fill(batch, x, y, width(), HEIGHT, Ega.slot(14));
    painter.fill(batch, x + 1, y + 1, width() - 2, HEIGHT - 2, Ega.slot(0));
    painter.text(batch, key, x + MARGIN, y + 2, Ega.slot(5));
    painter.text(batch, label, x + MARGIN + painter.width(key) + GAP, y + 2, Ega.slot(15));
  }
}
