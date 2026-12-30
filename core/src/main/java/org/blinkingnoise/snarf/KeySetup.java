package org.blinkingnoise.snarf;

import com.badlogic.gdx.Input;

import java.util.Set;

/**
 * Asks for the keys one after the other, after 2.60's K (snarf.exe
 * 0:5a2d): those to move and fire, then those for the speed. A key that has
 * a use already is refused with a beep, Esc keeps the keys as they were.
 */
final class KeySetup {

  private static final String[] PROMPTS = {
    "Press the GO-RIGHT key...", "Press the GO-UP key...", "Press the GO-LEFT key...",
    "Press the GO-DOWN key...", "Press the FIRE-RIGHT key...", "Press the FIRE-UP key...",
    "Press the FIRE-LEFT key...", "Press the FIRE-DOWN key...", "Press the SLOWER key...",
    "Press the FASTER key...",
  };

  // The keys with a fixed use in the game, and those that can't be told apart.
  private static final Set<Integer> RESERVED_KEYS = Set.of(
    Input.Keys.SPACE, Input.Keys.N, Input.Keys.F1, Input.Keys.UNKNOWN);

  private final Settings settings;
  private final PcSpeaker speaker;
  private final int[] gameKeys = new int[Settings.GAME_KEYS];
  private char slowerKey;
  // The key asked for.
  private int index = 0;
  // Whether a key was pressed whose character may be one for the speed:
  // not one with a use already, nor the last game key, whose character
  // comes after it.
  private boolean takesCharacter = false;

  KeySetup(Settings settings, PcSpeaker speaker) {
    this.settings = settings;
    this.speaker = speaker;
  }

  String prompt() {
    return PROMPTS[index];
  }

  /** @return whether that was all */
  boolean keyDown(int keycode) {
    if (keycode == Input.Keys.ESCAPE) {
      return true;
    }
    if (GameScreen.MODIFIER_KEYS.contains(keycode)) {
      return false;
    }
    takesCharacter = false;
    if (RESERVED_KEYS.contains(keycode) || isGameKey(keycode)) {
      speaker.play(PcSpeaker.BEEP_ILL_KEY);
    } else if (index < Settings.GAME_KEYS) {
      gameKeys[index++] = keycode;
    } else {
      takesCharacter = true;
    }
    return false;
  }

  private boolean isGameKey(int keycode) {
    for (int i = 0; i < Math.min(index, Settings.GAME_KEYS); i++) {
      if (gameKeys[i] == keycode) {
        return true;
      }
    }
    return false;
  }

  /** @return whether that was all */
  boolean keyTyped(char character) {
    if (!takesCharacter) {
      return false;
    }
    takesCharacter = false;
    if (!Settings.isSpeedKey(character) || (index > Settings.GAME_KEYS && character == slowerKey)) {
      speaker.play(PcSpeaker.BEEP_ILL_KEY);
      return false;
    }
    if (index == Settings.GAME_KEYS) {
      slowerKey = character;
      index++;
      return false;
    }
    settings.setKeys(gameKeys, slowerKey, character);
    return true;
  }
}
