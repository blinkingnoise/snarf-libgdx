package org.blinkingnoise.snarf;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/**
 * Edits the wall image of a level: one of the shipped levels can be taken
 * and every pixel set. It works on a copy, which is only handed over when it
 * is closed with Enter.
 */
final class WallDialog extends EditorDialog {

  /** What the cursor keys and the space bar go for. */
  private enum Area { SHIPPED, IMAGE, COLOURS }

  private static final int TILE = Snarf.TILE_SIZE;
  private static final int PIXEL_SIZE = 8;
  private static final int SWATCH_WIDTH = 28;
  private static final int SWATCH_HEIGHT = 20;
  // Pixels from one of the shipped images to the next.
  private static final int SHIPPED_STEP = TILE + 4;
  private static final int SAMPLE_COLUMNS = 7;
  private static final int SAMPLE_ROWS = 2;

  private final Level edited = new Level();
  private final Consumer<Level> onEnter;
  private final List<Level> shipped = IntStream.rangeClosed(1, Levels.SHIPPED).mapToObj(Levels::shipped).toList();
  private final List<Texture> shippedTextures = shipped.stream().map(Level::wallTexture).toList();
  private Texture sample;
  private boolean sampleOutdated;
  private Area area = Area.SHIPPED;
  private int shippedIndex = 0;
  private int pixelX = 0;
  private int pixelY = 0;
  private int colour = 15;
  // Whether the mouse is drawing on the image.
  private boolean drawing;

  private final float imageX = left + MARGIN;
  private final float imageY = bottom + 32;
  private final float coloursX = imageX + TILE * PIXEL_SIZE + 20;
  private final float shippedY = bottom + height - MARGIN - 10 - TILE;

  /**
   * @param level   the one whose walls to edit; it is left as it is
   * @param onEnter gets a level with the new image once it is done
   */
  WallDialog(Painter painter, Level level, Consumer<Level> onEnter) {
    super(painter, 336 + 2 * MARGIN, 62 + TILE * PIXEL_SIZE + SHIPPED_STEP);
    this.onEnter = onEnter;
    edited.setImage(level);
    sample = edited.wallTexture();
    addButton("Enter", "Take it", this::enter);
    addButton("F", "Fill", this::fill);
    addButton("Tab", "Next part", this::nextArea);
    addButton("Esc", "Cancel", this::close);
  }

  private void enter() {
    close(() -> onEnter.accept(edited));
  }

  private void takeShipped(int index) {
    shippedIndex = index;
    edited.setImage(shipped.get(index));
    sampleOutdated = true;
  }

  private void setPixel(int x, int y) {
    pixelX = x;
    pixelY = y;
    edited.setPixel(x, y, colour);
    sampleOutdated = true;
  }

  private void fill() {
    for (int y = 0; y < TILE; y++) {
      for (int x = 0; x < TILE; x++) {
        edited.setPixel(x, y, colour);
      }
    }
    sampleOutdated = true;
  }

  private void nextArea() {
    area = Area.values()[(area.ordinal() + 1) % Area.values().length];
  }

  // --- Keys ---

  @Override
  void keyDown(int keycode) {
    switch (keycode) {
      case Input.Keys.ENTER, Input.Keys.NUMPAD_ENTER -> enter();
      case Input.Keys.ESCAPE -> close();
      case Input.Keys.TAB, Input.Keys.PAGE_DOWN -> nextArea();
      case Input.Keys.PAGE_UP -> area = Area.values()[(area.ordinal() + 2) % Area.values().length];
      case Input.Keys.F -> fill();
      case Input.Keys.SPACE -> {
        switch (area) {
          case SHIPPED -> takeShipped(shippedIndex);
          case IMAGE -> setPixel(pixelX, pixelY);
          case COLOURS -> area = Area.IMAGE;
        }
      }
      case Input.Keys.LEFT -> moveBy(-1, 0);
      case Input.Keys.RIGHT -> moveBy(1, 0);
      case Input.Keys.UP -> moveBy(0, -1);
      case Input.Keys.DOWN -> moveBy(0, 1);
      default -> {
      }
    }
  }

  private void moveBy(int dx, int dy) {
    switch (area) {
      case SHIPPED -> {
        int index = shippedIndex + dx;
        if (index >= 0 && index < shipped.size()) {
          shippedIndex = index;
        }
      }
      case IMAGE -> {
        pixelX = Math.floorMod(pixelX + dx, TILE);
        pixelY = Math.floorMod(pixelY + dy, TILE);
      }
      // 4 by 4 colours.
      case COLOURS -> colour = Math.floorMod(colour % 4 + dx, 4) + 4 * Math.floorMod(colour / 4 + dy, 4);
    }
  }

  // --- Mouse ---

  /** The left button draws on the image, the right one takes the colour of a pixel. */
  @Override
  void touched(float x, float y, boolean rightButton) {
    drawing = false;
    int imageColumn = (int) Math.floor((x - imageX) / PIXEL_SIZE);
    int imageRow = TILE - 1 - (int) Math.floor((y - imageY) / PIXEL_SIZE);
    if (isPixel(imageColumn, imageRow)) {
      area = Area.IMAGE;
      if (rightButton) {
        colour = edited.pixel(imageColumn, imageRow);
      } else {
        drawing = true;
        setPixel(imageColumn, imageRow);
      }
      return;
    }
    for (int i = 0; i < 16; i++) {
      if (isIn(x, y, swatchX(i), swatchY(i), SWATCH_WIDTH, SWATCH_HEIGHT)) {
        colour = i;
        return;
      }
    }
    for (int i = 0; i < shipped.size(); i++) {
      if (isIn(x, y, shippedX(i), shippedY, TILE, TILE)) {
        area = Area.SHIPPED;
        takeShipped(i);
        return;
      }
    }
  }

  @Override
  void dragged(float x, float y) {
    int column = (int) Math.floor((x - imageX) / PIXEL_SIZE);
    int row = TILE - 1 - (int) Math.floor((y - imageY) / PIXEL_SIZE);
    if (drawing && isPixel(column, row)) {
      Line.forEachCell(pixelX, pixelY, column, row, this::setPixel);
    }
  }

  private static boolean isPixel(int x, int y) {
    return x >= 0 && x < TILE && y >= 0 && y < TILE;
  }

  private static boolean isIn(float x, float y, float boxX, float boxY, float boxWidth, float boxHeight) {
    return x >= boxX && x < boxX + boxWidth && y >= boxY && y < boxY + boxHeight;
  }

  // --- Drawing ---

  private float swatchX(int index) {
    return coloursX + index % 4 * (SWATCH_WIDTH + 4);
  }

  private float swatchY(int index) {
    return imageY + TILE * PIXEL_SIZE - SWATCH_HEIGHT - index / 4 * (SWATCH_HEIGHT + 4);
  }

  private float shippedX(int index) {
    return left + MARGIN + index * SHIPPED_STEP;
  }

  @Override
  void draw(Batch batch) {
    super.draw(batch);
    if (sampleOutdated) {
      sample.dispose();
      sample = edited.wallTexture();
      sampleOutdated = false;
    }
    painter.text(batch, "Walls of the levels that come with the game:", left + MARGIN, bottom + height - MARGIN - 4, Ega.slot(15));
    for (int i = 0; i < shipped.size(); i++) {
      batch.draw(shippedTextures.get(i), shippedX(i) / TILE, shippedY / TILE, 1, 1);
    }
    if (area == Area.SHIPPED) {
      painter.outline(batch, shippedX(shippedIndex) - 2, shippedY - 2, TILE + 4, TILE + 4, Color.WHITE);
    }

    for (int y = 0; y < TILE; y++) {
      for (int x = 0; x < TILE; x++) {
        painter.fill(batch, imageX + x * PIXEL_SIZE, imageY + (TILE - 1 - y) * PIXEL_SIZE, PIXEL_SIZE - 1, PIXEL_SIZE - 1,
          Ega.slot(edited.pixel(x, y)));
      }
    }
    painter.outline(batch, imageX + pixelX * PIXEL_SIZE - 1, imageY + (TILE - 1 - pixelY) * PIXEL_SIZE - 1, PIXEL_SIZE + 1,
      PIXEL_SIZE + 1, area == Area.IMAGE ? Color.WHITE : Color.GRAY);

    for (int i = 0; i < 16; i++) {
      painter.fill(batch, swatchX(i), swatchY(i), SWATCH_WIDTH, SWATCH_HEIGHT, Ega.slot(i));
      if (i == 0) {
        // Black on black.
        painter.outline(batch, swatchX(i), swatchY(i), SWATCH_WIDTH, SWATCH_HEIGHT, Color.DARK_GRAY);
      }
      if (i == colour) {
        painter.outline(batch, swatchX(i) - 2, swatchY(i) - 2, SWATCH_WIDTH + 4, SWATCH_HEIGHT + 4,
          area == Area.COLOURS ? Color.WHITE : Color.GRAY);
      }
    }

    for (int column = 0; column < SAMPLE_COLUMNS; column++) {
      for (int row = 0; row < SAMPLE_ROWS; row++) {
        batch.draw(sample, coloursX / TILE + column, imageY / TILE + row, 1, 1);
      }
    }
  }

  @Override
  public void dispose() {
    sample.dispose();
    shippedTextures.forEach(Texture::dispose);
  }
}
