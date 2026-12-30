package org.blinkingnoise.snarf;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Matrix4;

import java.util.ArrayList;
import java.util.List;

/**
 * Buttons on the screen for devices without a keyboard. Each of them stands
 * for a key, so the screens treat them like the keyboard. They are beside the
 * playfield or below it, whichever leaves it larger, and only there once the
 * screen has been touched or the device has nothing but a touchscreen.
 * <p>
 * Positions are pixels of the whole window, y up.
 */
final class TouchControls {

  /** Which buttons there are. */
  enum Panel { NONE, MENU, GAME, NAME }

  /** What gets the keys. */
  interface KeyTarget {
    void key(int keycode);

    void typed(char character);
  }

  /** A key that stops the man and ends a wait, but has no other use; it can't be one of the game keys. */
  static final int ANY_KEY = Input.Keys.UNKNOWN;

  private static final int MAX_POINTERS = 20;
  private static final int NO_KEY = -1;
  private static final int ARROW_STEPS = 8;
  private static final String[] LETTER_ROWS = {"ABCDEFGHIJ", "KLMNOPQRST", "UVWXYZ-.!'", "1234567890"};
  private static final int LETTER_COLUMNS = 12;

  private static final Color FACE = Ega.slot(0);
  private static final Color PRESSED_FACE = Ega.slot(9);
  private static final Color EDGE = Ega.slot(14);
  private static final Color MOVE_COLOR = Ega.slot(6);
  private static final Color FIRE_COLOR = Ega.slot(2);

  /** A button for a key, or, if that is NO_KEY, for a character. */
  private record Button(float x, float y, float width, float height, String label, int key, char character) {
    boolean contains(float px, float py) {
      return px >= x && px < x + width && py >= y && py < y + height;
    }
  }

  /** Four arrows around a middle, which stops the man if it is the pad to move. */
  private record Pad(float x, float y, float size, boolean fires) {
    /** Also a bit beside it: the pad is small, and a thumb doesn't see where it is. */
    boolean contains(float px, float py) {
      float margin = size / 4;
      return px >= x - margin && px < x + size + margin && py >= y - margin && py < y + size + margin;
    }

    /** The way from the middle to a point, or null in the middle itself. */
    MovingDirection directionTo(float px, float py) {
      float dx = px - x - size / 2;
      float dy = py - y - size / 2;
      if (Math.max(Math.abs(dx), Math.abs(dy)) < size / 6) {
        return null;
      }
      if (Math.abs(dx) > Math.abs(dy)) {
        return dx > 0 ? MovingDirection.RIGHT : MovingDirection.LEFT;
      }
      return dy > 0 ? MovingDirection.UP : MovingDirection.DOWN;
    }
  }

  private final Snarf game;
  private final Matrix4 projection = new Matrix4();
  private final List<Button> buttons = new ArrayList<>();
  private final List<Pad> pads = new ArrayList<>();

  private Panel panel = Panel.NONE;
  private boolean visible;
  private boolean lowerCase;
  private int width;
  private int height;
  // Window pixels per pixel of the painter, whose pixels are higher than wide.
  private float unitX;
  private float unitY;

  // What each finger is on: the pad it started on and the key it holds.
  private final Pad[] padOf = new Pad[MAX_POINTERS];
  private final Button[] buttonOf = new Button[MAX_POINTERS];
  private final int[] keyOf = new int[MAX_POINTERS];

  TouchControls(Snarf game, boolean visible) {
    this.game = game;
    this.visible = visible;
    releaseAll();
  }

  boolean isVisible() {
    return visible;
  }

  void setPanel(Panel newPanel) {
    panel = newPanel;
    lowerCase = false;
    layOut();
  }

  private void setVisible(boolean newVisible) {
    if (visible != newVisible) {
      visible = newVisible;
      layOut();
    }
  }

  /** A key of a real keyboard was pressed: the buttons are in the way. */
  void keyboardUsed() {
    setVisible(false);
  }

  void resize(int newWidth, int newHeight) {
    width = newWidth;
    height = newHeight;
    layOut();
  }

  // --- Fingers ---

  /** @return whether that was for the buttons; if not, it is for the screen itself */
  boolean touchDown(int screenX, int screenY, int pointer, KeyTarget target) {
    if (!visible) {
      if (!game.isTouchscreenUsed() || panel == Panel.NONE) {
        return false;
      }
      // The first touch only shows the buttons.
      setVisible(true);
      return true;
    }
    if (pointer >= MAX_POINTERS) {
      return true;
    }
    float x = screenX;
    float y = height - 1 - screenY;
    // First the buttons, which the margin of a pad can reach.
    for (Button button : buttons) {
      if (button.contains(x, y)) {
        buttonOf[pointer] = button;
        press(button, pointer, target);
        return true;
      }
    }
    for (Pad pad : pads) {
      if (pad.contains(x, y)) {
        padOf[pointer] = pad;
        MovingDirection direction = pad.directionTo(x, y);
        if (direction != null) {
          press(pointer, keyFor(pad, direction), target);
        } else if (!pad.fires()) {
          press(pointer, ANY_KEY, target);
        }
        return true;
      }
    }
    return false;
  }

  /** A finger can slide from one arrow of a pad to another, even past its edge. */
  void touchDragged(int screenX, int screenY, int pointer, KeyTarget target) {
    if (pointer >= MAX_POINTERS || padOf[pointer] == null) {
      return;
    }
    Pad pad = padOf[pointer];
    MovingDirection direction = pad.directionTo(screenX, height - 1 - screenY);
    if (direction != null && keyFor(pad, direction) != keyOf[pointer]) {
      press(pointer, keyFor(pad, direction), target);
    }
  }

  void touchUp(int pointer) {
    if (pointer < MAX_POINTERS) {
      padOf[pointer] = null;
      buttonOf[pointer] = null;
      keyOf[pointer] = NO_KEY;
    }
  }

  /** Whether a finger is on the button for a key. */
  boolean isHeld(int keycode) {
    for (int key : keyOf) {
      if (key == keycode) {
        return true;
      }
    }
    return false;
  }

  private void press(int pointer, int keycode, KeyTarget target) {
    keyOf[pointer] = keycode;
    target.key(keycode);
  }

  private void press(Button button, int pointer, KeyTarget target) {
    if (button.key() == Input.Keys.CAPS_LOCK) {
      lowerCase = !lowerCase;
    } else if (button.key() != NO_KEY) {
      press(pointer, button.key(), target);
    } else {
      target.typed(lowerCase ? Character.toLowerCase(button.character()) : button.character());
    }
  }

  private int keyFor(Pad pad, MovingDirection direction) {
    return pad.fires() ? game.settings.fireKey(direction) : game.settings.moveKey(direction);
  }

  private void releaseAll() {
    for (int i = 0; i < MAX_POINTERS; i++) {
      touchUp(i);
    }
  }

  // --- Layout ---

  /** Places the buttons and gives the playfield the rest of the window. */
  private void layOut() {
    buttons.clear();
    pads.clear();
    releaseAll();
    if (width <= 0 || height <= 0) {
      return;
    }
    if (!visible || panel == Panel.NONE) {
      game.viewport.reserve(0, 0);
      game.viewport.update(width, height, true);
      return;
    }

    float size = Math.min(0.3f * Math.min(width, height), 0.15f * Math.max(width, height));
    float gap = size / 16;
    float small = 0.3f * size;
    float side = size + 2 * gap;
    float bottom = size + small + 3 * gap;
    float aspect = game.viewport.aspectRatio();
    boolean beside = Math.min(width - 2 * side, height * aspect) >= Math.min(width, (height - bottom) * aspect);
    game.viewport.reserve(beside ? Math.round(side) : 0, beside ? 0 : Math.round(bottom));
    game.viewport.update(width, height, true);

    // The painter's capitals are 6 of its pixels high.
    unitY = size * 0.07f / 6;
    unitX = unitY / EgaViewport.PIXEL_ASPECT;
    projection.setToOrtho2D(0, 0, width / unitX / Snarf.TILE_SIZE, height / unitY / Snarf.TILE_SIZE);

    if (panel == Panel.NAME) {
      layOutLetters(gap, beside ? game.viewport.getScreenY() + 0.42f * game.viewport.getScreenHeight() : bottom);
      return;
    }
    float left = beside ? (game.viewport.getScreenX() - size) / 2 : Math.min((width / 2f - size) / 2, 4 * gap);
    float right = width - left - size;
    float smallY = beside ? height - gap - small : size + 2 * gap;
    float mainY = beside ? Math.max(gap, 0.3f * (smallY - gap - size)) : gap;
    float half = (size - gap) / 2;
    if (panel == Panel.GAME) {
      addKey(left, smallY, half, small, "QUIT", Input.Keys.ESCAPE);
      addKey(right, smallY, half, small, "PAUSE", Input.Keys.SPACE);
      addKey(right + half + gap, smallY, half, small, "SOUND", Input.Keys.N);
      pads.add(new Pad(left, mainY, size, true));
      pads.add(new Pad(right, mainY, size, false));
    } else {
      float upperY = mainY + half + gap;
      addKey(left, upperY, half, half, "LEVEL -", Input.Keys.LEFT);
      addKey(left + half + gap, upperY, half, half, "LEVEL +", Input.Keys.RIGHT);
      addCharacter(left, mainY, half, half, "SPEED -", game.settings.getSlowerKey());
      addCharacter(left + half + gap, mainY, half, half, "SPEED +", game.settings.getFasterKey());
      addKey(right, smallY, size, small, "SOUND", Input.Keys.N);
      addKey(right, mainY, size, size, "START", Input.Keys.ENTER);
    }
  }

  private void layOutLetters(float gap, float top) {
    float cellWidth = (width - gap) / LETTER_COLUMNS;
    float cellHeight = (top - gap) / LETTER_ROWS.length;
    float space = gap / 2;
    for (int row = 0; row < LETTER_ROWS.length; row++) {
      float y = top - (row + 1) * cellHeight;
      String letters = LETTER_ROWS[row];
      for (int column = 0; column < letters.length(); column++) {
        char letter = letters.charAt(column);
        addCharacter(gap + column * cellWidth, y, cellWidth - space, cellHeight - space, null, letter);
      }
      float x = gap + letters.length() * cellWidth;
      float wide = 2 * cellWidth - gap;
      switch (row) {
        case 0 -> addKey(x, y, wide, cellHeight - space, "DEL", Input.Keys.BACKSPACE);
        case 1 -> addKey(x, y, wide, cellHeight - space, "Aa", Input.Keys.CAPS_LOCK);
        case 2 -> addCharacter(x, y, wide, cellHeight - space, "SPACE", ' ');
        default -> addKey(x, y, wide, cellHeight - space, "OK", Input.Keys.ENTER);
      }
    }
  }

  private void addKey(float x, float y, float buttonWidth, float buttonHeight, String label, int key) {
    buttons.add(new Button(x, y, buttonWidth, buttonHeight, label, key, '\0'));
  }

  /** @param label null to show the character itself */
  private void addCharacter(float x, float y, float buttonWidth, float buttonHeight, String label, char character) {
    buttons.add(new Button(x, y, buttonWidth, buttonHeight, label, NO_KEY, character));
  }

  // --- Drawing ---

  /** Draws the buttons; the GL viewport must be the whole window. */
  void draw(Batch batch) {
    if (!visible || panel == Panel.NONE) {
      return;
    }
    batch.setProjectionMatrix(projection);
    batch.begin();
    for (Button button : buttons) {
      drawButton(batch, button);
    }
    for (Pad pad : pads) {
      drawPad(batch, pad);
    }
    batch.end();
  }

  private void drawButton(Batch batch, Button button) {
    drawFace(batch, button.x(), button.y(), button.width(), button.height(), isPressed(button));
    String label = button.label();
    if (label == null) {
      label = String.valueOf(lowerCase ? Character.toLowerCase(button.character()) : button.character());
    }
    drawLabel(batch, label, button.x() + button.width() / 2, button.y() + button.height() / 2);
  }

  private boolean isPressed(Button button) {
    for (Button pressed : buttonOf) {
      if (pressed == button) {
        return true;
      }
    }
    return false;
  }

  private void drawPad(Batch batch, Pad pad) {
    float cell = pad.size() / 3;
    for (MovingDirection direction : MovingDirection.values()) {
      float x = pad.x() + cell * (1 + direction.dx);
      float y = pad.y() + cell * (1 + direction.dy);
      drawFace(batch, x, y, cell, cell, isHeld(keyFor(pad, direction)));
      drawArrow(batch, x + cell / 2, y + cell / 2, cell / 2, direction, pad.fires() ? FIRE_COLOR : MOVE_COLOR);
    }
    if (!pad.fires()) {
      drawFace(batch, pad.x() + cell, pad.y() + cell, cell, cell, isHeld(ANY_KEY));
    }
    drawLabel(batch, pad.fires() ? "FIRE" : "STOP", pad.x() + pad.size() / 2, pad.y() + pad.size() / 2);
  }

  /** An arrowhead in steps, like the rest of the picture. */
  private void drawArrow(Batch batch, float centerX, float centerY, float size, MovingDirection direction, Color color) {
    float step = size / ARROW_STEPS;
    for (int i = 0; i < ARROW_STEPS; i++) {
      // From the base to the tip.
      float along = -size / 2 + i * step;
      float across = size * (ARROW_STEPS - i) / ARROW_STEPS;
      if (direction.dx != 0) {
        fill(batch, centerX + (direction.dx > 0 ? along : -along - step), centerY - across / 2, step, across, color);
      } else {
        fill(batch, centerX - across / 2, centerY + (direction.dy > 0 ? along : -along - step), across, step, color);
      }
    }
  }

  private void drawFace(Batch batch, float x, float y, float faceWidth, float faceHeight, boolean pressed) {
    fill(batch, x, y, faceWidth, faceHeight, EDGE);
    fill(batch, x + unitY, y + unitY, faceWidth - 2 * unitY, faceHeight - 2 * unitY, pressed ? PRESSED_FACE : FACE);
  }

  private void fill(Batch batch, float x, float y, float fillWidth, float fillHeight, Color color) {
    game.painter.fill(batch, x / unitX, y / unitY, fillWidth / unitX, fillHeight / unitY, color);
  }

  private void drawLabel(Batch batch, String label, float centerX, float centerY) {
    game.painter.text(batch, label, centerX / unitX - game.painter.width(label) / 2,
      centerY / unitY - Painter.TEXT_HEIGHT / 2f, Color.WHITE);
  }
}
