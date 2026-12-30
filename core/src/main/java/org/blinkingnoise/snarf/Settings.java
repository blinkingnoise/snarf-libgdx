package org.blinkingnoise.snarf;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.PropertiesUtils;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;

/**
 * What can be set on the title screen: the keys, the speed and the level to
 * start at. It is kept in ~/.snarf/settings.properties.
 */
public final class Settings {

  /** The keys to move and to fire, in the order of {@link MovingDirection}. */
  public static final int GAME_KEYS = 8;

  private static final String FILE = ".snarf/settings.properties";
  private static final int FIRE = 4;
  private static final String[] KEY_NAMES = {
    "goRight", "goUp", "goLeft", "goDown", "fireRight", "fireUp", "fireLeft", "fireDown",
  };

  // libGDX key codes, which stand for the place of a key on the keyboard.
  private int[] gameKeys = {
    Input.Keys.RIGHT, Input.Keys.UP, Input.Keys.LEFT, Input.Keys.DOWN,
    Input.Keys.D, Input.Keys.W, Input.Keys.A, Input.Keys.S,
  };
  // The keys for the speed are characters: '+' and '-' are in a different
  // place on every keyboard, and there twice.
  private char slowerKey = '-';
  private char fasterKey = '+';
  private int speed = GameClock.NORMAL_SPEED;
  private int startLevel = 1;

  private Settings() {
  }

  /** The settings saved; the default for whatever is missing or no use. */
  public static Settings load() {
    Settings settings = new Settings();
    FileHandle file = Snarf.playerFile(FILE);
    if (!file.exists()) {
      return settings;
    }
    ObjectMap<String, String> properties = new ObjectMap<>();
    try (Reader reader = file.reader("UTF-8")) {
      PropertiesUtils.load(properties, reader);
    } catch (IOException | RuntimeException e) {
      Gdx.app.error("Settings", "loading " + FILE, e);
      return settings;
    }
    for (int i = 0; i < GAME_KEYS; i++) {
      settings.gameKeys[i] = number(properties.get(KEY_NAMES[i]), settings.gameKeys[i], 1, Input.Keys.MAX_KEYCODE);
    }
    settings.slowerKey = character(properties.get("slower"), settings.slowerKey);
    settings.fasterKey = character(properties.get("faster"), settings.fasterKey);
    settings.speed = number(properties.get("speed"), settings.speed, GameClock.MIN_SPEED, GameClock.MAX_SPEED);
    settings.startLevel = number(properties.get("startLevel"), settings.startLevel, 1, Levels.MAX_NUMBER);
    return settings;
  }

  private static char character(String value, char defaultValue) {
    return value != null && value.length() == 1 && isSpeedKey(value.charAt(0)) ? value.charAt(0) : defaultValue;
  }

  private static int number(String value, int defaultValue, int min, int max) {
    try {
      return value == null ? defaultValue : Math.min(Math.max(Integer.parseInt(value.strip()), min), max);
    } catch (NumberFormatException e) {
      return defaultValue;
    }
  }

  private void save() {
    ObjectMap<String, String> properties = new ObjectMap<>();
    for (int i = 0; i < GAME_KEYS; i++) {
      properties.put(KEY_NAMES[i], String.valueOf(gameKeys[i]));
    }
    properties.put("slower", String.valueOf(slowerKey));
    properties.put("faster", String.valueOf(fasterKey));
    properties.put("speed", String.valueOf(speed));
    properties.put("startLevel", String.valueOf(startLevel));
    try (Writer writer = Snarf.playerFile(FILE).writer(false, "UTF-8")) {
      PropertiesUtils.store(properties, writer, null);
    } catch (IOException | RuntimeException e) {
      Gdx.app.error("Settings", "saving " + FILE, e);
    }
  }

  /** Whether a character can be a key for the speed: one the font has. */
  static boolean isSpeedKey(char character) {
    return character > ' ' && character < 127;
  }

  void setKeys(int[] newGameKeys, char newSlowerKey, char newFasterKey) {
    gameKeys = newGameKeys.clone();
    slowerKey = newSlowerKey;
    fasterKey = newFasterKey;
    save();
  }

  /** The key that moves the man that way. */
  int moveKey(MovingDirection direction) {
    return gameKeys[direction.ordinal()];
  }

  /** The key that fires that way. */
  int fireKey(MovingDirection direction) {
    return gameKeys[FIRE + direction.ordinal()];
  }

  /** The way a key moves the man, or null. */
  MovingDirection moveDirection(int keycode) {
    return direction(keycode, 0);
  }

  /** The way a key fires, or null. */
  MovingDirection fireDirection(int keycode) {
    return direction(keycode, FIRE);
  }

  private MovingDirection direction(int keycode, int firstKey) {
    for (MovingDirection direction : MovingDirection.values()) {
      if (gameKeys[firstKey + direction.ordinal()] == keycode) {
        return direction;
      }
    }
    return null;
  }

  char getSlowerKey() {
    return slowerKey;
  }

  char getFasterKey() {
    return fasterKey;
  }

  /** The game speed, see {@link GameClock}. */
  int getSpeed() {
    return speed;
  }

  /** @return whether the speed can be set to that */
  boolean setSpeed(int newSpeed) {
    if (newSpeed < GameClock.MIN_SPEED || newSpeed > GameClock.MAX_SPEED) {
      return false;
    }
    speed = newSpeed;
    save();
    return true;
  }

  int getStartLevel() {
    return startLevel;
  }

  void setStartLevel(int newStartLevel) {
    startLevel = newStartLevel;
    save();
  }
}
