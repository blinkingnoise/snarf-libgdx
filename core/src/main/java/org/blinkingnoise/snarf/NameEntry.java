package org.blinkingnoise.snarf;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;

/**
 * The name input for a new high score, after check_new_high()
 * (MAIN.C:149-171): Enter or Esc ends it, Backspace deletes; Backspace on an
 * empty name and a character too many beep. Only printable characters are
 * taken, since the backend also reports keys such as Tab or Delete as
 * characters.
 */
final class NameEntry {

  private static final int CURSOR_WIDTH = 5;
  private static final String PROMPT = "name:";

  private final HighScores.Entry entry;
  private final PcSpeaker speaker;

  /** @param entry gets the name while it is typed */
  NameEntry(HighScores.Entry entry, PcSpeaker speaker) {
    this.entry = entry;
    this.speaker = speaker;
  }

  /** @return whether the name is complete */
  boolean keyDown(int keycode) {
    switch (keycode) {
      case Input.Keys.ENTER, Input.Keys.NUMPAD_ENTER, Input.Keys.ESCAPE -> {
        return true;
      }
      case Input.Keys.BACKSPACE -> {
        if (!entry.name.isEmpty()) {
          entry.name = entry.name.substring(0, entry.name.length() - 1);
        } else {
          speaker.play(PcSpeaker.BEEP_ILL_KEY);
        }
      }
      default -> {
      }
    }
    return false;
  }

  void keyTyped(char character) {
    if (character < ' ' || character >= 127) {
      return;
    }
    if (entry.name.length() < HighScores.MAX_NAME_LENGTH) {
      entry.name += character;
    } else {
      speaker.play(PcSpeaker.BEEP_ILL_KEY);
    }
  }

  /**
   * On the cleared maze (MAIN.C:149-166): the prompt, the name typed so far,
   * a cursor block and dots for the room left, at (300, 175) in the original.
   */
  void draw(Batch batch, Painter painter) {
    painter.fill(batch, Snarf.TILE_SIZE, Snarf.TILE_SIZE, 39 * Snarf.TILE_SIZE, 18 * Snarf.TILE_SIZE, Color.BLACK);
    float y = 175 - 15;
    float nameX = 336 + 8;
    painter.textUpTo(batch, PROMPT, nameX - 6, y, Ega.slot(2));
    painter.text(batch, entry.name, nameX, y, Ega.slot(6));
    float cursorX = nameX + painter.width(entry.name) + 1;
    painter.fill(batch, cursorX, y, CURSOR_WIDTH, Painter.TEXT_HEIGHT, Ega.slot(2));
    int room = Math.max(HighScores.MAX_NAME_LENGTH - 1 - entry.name.length(), 0);
    painter.text(batch, ".".repeat(room), cursorX + CURSOR_WIDTH + 1, y, Ega.slot(2));
  }
}
