package org.blinkingnoise.snarf;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

import java.io.File;
import java.util.List;

import static org.blinkingnoise.snarf.Snarf.TILE_SIZE;

/**
 * The title screen, ported from init_screen() and welcome() (MAIN.C:263-383):
 * the empty playfield with its frame and status line, the game description,
 * the objects of the game with what they are worth, and the high score list.
 * <p>
 * Positions are the original's: its screen pixel (x, y) - also y up, see
 * egamapxy() - is this screen's (x + 8, y - 8), and it passes the top row of
 * a text or sprite, so text at (x, y) there has its bottom left at
 * (x + 8, y - 15) here, a 16x16 sprite at (x + 8, y - 23).
 */
public class MainMenuScreen extends ScreenAdapter implements FileTarget {

  private static final String[] DESCRIPTION = {
    "Pick up treasures, unlock doors, move from level to",
    "level. At the end of each level, treasure POINTS",
    "are multiplied by the TAGS left to calculate the",
    "LEVEL SCORE. The LEVEL SCORE is then added to the",
    "game SCORE. You lose a TAG count each time you are",
    "touched by a Snarf. If you are tagged when your TAG",
    "count is 0, the game ends. You can restore your",
    "TAGS count to the maximum at a First Aid station.",
    "Snarfs are created in Snarf Nests. You can travel",
    "through a TELEPORT, but Snarfs can't.",
  };

  // Whose game it is, in place of the original's last sentence, on how to win.
  private static final String[] CREDITS = {
    "Original by Everett Kaser, 1988",
    "Ported by blinkingnoise",
  };

  private static final float MESSAGE_SECONDS = 5;

  private final Snarf game;
  private List<Levels.Entry> levels = Levels.all();
  // Whether the game starts, with a click or any key that has no use here.
  private boolean starts;
  // Asks for the keys after K, otherwise null.
  private KeySetup keySetup;
  // What became of files dropped onto the window, for a while.
  private String message;
  private float messageTime;

  public MainMenuScreen(Snarf game) {
    this.game = game;
  }

  // The buttons for the touchscreen do the same as the keys.
  private final TouchControls.KeyTarget touchKeys = new TouchControls.KeyTarget() {
    @Override
    public void key(int keycode) {
      onKeyDown(keycode);
    }

    @Override
    public void typed(char character) {
      onKeyTyped(character);
    }
  };

  private final InputAdapter keyHandler = new InputAdapter() {
    @Override
    public boolean keyDown(int keycode) {
      if (!GameScreen.MODIFIER_KEYS.contains(keycode)) {
        game.touchControls.keyboardUsed();
      }
      onKeyDown(keycode);
      return true;
    }

    @Override
    public boolean touchDown(int screenX, int screenY, int pointer, int button) {
      if (!game.touchControls.touchDown(screenX, screenY, pointer, touchKeys)) {
        starts = true;
      }
      return true;
    }

    @Override
    public boolean touchDragged(int screenX, int screenY, int pointer) {
      game.touchControls.touchDragged(screenX, screenY, pointer, touchKeys);
      return true;
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
      game.touchControls.touchUp(pointer);
      return true;
    }

    @Override
    public boolean touchCancelled(int screenX, int screenY, int pointer, int button) {
      return touchUp(screenX, screenY, pointer, button);
    }

    @Override
    public boolean keyTyped(char character) {
      onKeyTyped(character);
      return true;
    }
  };

  private void onKeyTyped(char character) {
    if (keySetup == null) {
      // The keys for the speed are only known by the character typed,
      // which comes after the key event, so they take the key back.
      if (game.changeSpeed(character)) {
        starts = false;
      }
    } else if (keySetup.keyTyped(character)) {
      keySetup = null;
    }
  }

  private void onKeyDown(int keycode) {
    if (keySetup != null) {
      if (keySetup.keyDown(keycode)) {
        keySetup = null;
      }
      return;
    }
    switch (keycode) {
      case Input.Keys.LEFT -> changeStartLevel(-1);
      case Input.Keys.RIGHT -> changeStartLevel(1);
      case Input.Keys.K -> keySetup = new KeySetup(game.settings, game.speaker);
      case Input.Keys.N -> game.speaker.toggleEnabled();
      case Input.Keys.F1 -> game.changeScreen(() -> new EditorScreen(game, levels.get(startLevel())), false);
      case Input.Keys.ESCAPE -> Gdx.app.exit();
      default -> {
        if (!GameScreen.MODIFIER_KEYS.contains(keycode)) {
          starts = true;
        }
      }
    }
  }

  /** Which level to start at; the first one if the one set is gone. */
  private int startLevel() {
    for (int i = 0; i < levels.size(); i++) {
      if (levels.get(i).number() == game.settings.getStartLevel()) {
        return i;
      }
    }
    return 0;
  }

  /** To the next level there is, or the one before, going round at the ends. */
  private void changeStartLevel(int step) {
    int index = Math.floorMod(startLevel() + step, levels.size());
    game.settings.setStartLevel(levels.get(index).number());
  }

  /** Levels dropped onto the window are imported. */
  @Override
  public void filesDropped(List<File> files) {
    message = LevelExchange.importFiles(files, game.fileChooser).describe();
    messageTime = MESSAGE_SECONDS;
    levels = Levels.all();
  }

  @Override
  public void show() {
    Gdx.input.setInputProcessor(keyHandler);
    game.touchControls.setPanel(TouchControls.Panel.MENU);
  }

  @Override
  public void render(float delta) {
    messageTime -= delta;
    int startNumber = levels.get(startLevel()).number();
    Batch batch = game.batch;
    game.sprites.drawFrame(batch);
    new StatusLine(null, null, null, 0, startNumber, game.highScores.best()).draw(batch, game.painter);
    drawSettings(batch, startNumber);
    drawObjects(batch);
    for (int i = 0; i < DESCRIPTION.length; i++) {
      drawText(batch, DESCRIPTION[i], 8 + 6, 310 - 10 * i, 12);
    }
    for (int i = 0; i < CREDITS.length; i++) {
      drawText(batch, CREDITS[i], 8 + 6, 310 - 10 * (DESCRIPTION.length + i), 15);
    }
    game.painter.fill(batch, 8 + 6 + 8, 180, 306, 1, Ega.slot(12));
    drawHighScores(batch);

    if (starts) {
      game.changeScreen(() -> new GameScreen(game, levels, startLevel()), false);
    }
  }

  /** The port's own line in the bottom bar: the keys of this screen, which key to press after K, or a message. */
  private void drawSettings(Batch batch, int startNumber) {
    Settings settings = game.settings;
    // A web page can't close itself.
    String quit = Gdx.app.getType() == Application.ApplicationType.WebGL ? "" : "Esc: quit     ";
    String line = keySetup != null ? keySetup.prompt() + "     Esc: cancel"
      : messageTime > 0 ? message
      : game.touchControls.isVisible() ? "level " + startNumber + "     speed " + settings.getSpeed() + "     sound "
        + (game.speaker.isEnabled() ? "on" : "off") + "     touch the picture to start"
      : "left right: level " + startNumber + "     " + settings.getFasterKey() + " " + settings.getSlowerKey() + ": speed "
        + settings.getSpeed() + "     K: keys     N: sound     F1: editor     " + quit + "other key: start";
    game.painter.text(batch, line, 8 + 6 + 3, StatusLine.BOTTOM_BAR_Y_PX + 4, Ega.slot(15), Color.BLACK);
  }

  /** The two columns of objects with their labels (MAIN.C:330-358). */
  private void drawObjects(Batch batch) {
    drawSprite(batch, game.sprites.player[0], 346, 312);
    drawSprite(batch, game.sprites.item(Item.RING_1), 344, 292);
    drawSprite(batch, game.sprites.item(Item.RING_5), 344, 272);
    drawSprite(batch, game.sprites.item(Item.RING_10), 344, 252);
    drawSprite(batch, game.sprites.item(Item.CROWN), 344, 232);
    drawSprite(batch, game.sprites.item(Item.FIRST_AID), 344, 212);

    drawSprite(batch, game.sprites.item(Item.LOCK), 516, 312);
    drawSprite(batch, game.sprites.item(Item.KEY), 516, 292);
    drawSprite(batch, game.sprites.item(Item.TELEPORT_DOWN), 516, 272);
    drawSprite(batch, game.sprites.item(Item.NEST_UP), 516, 252);
    drawSprite(batch, game.sprites.bugs[0], 516, 232);

    drawText(batch, "The Hero (that's you)", 366, 308, 4);
    drawText(batch, "ring 1 point", 366, 288, 4);
    drawText(batch, "ring 5 points", 366, 268, 4);
    drawText(batch, "ring 10 points", 366, 248, 4);
    drawText(batch, "crown 100 points", 366, 228, 4);
    drawText(batch, "First Aid station", 366, 208, 4);

    drawText(batch, "locked door", 538, 308, 4);
    drawText(batch, "key", 538, 288, 4);
    drawText(batch, "teleport", 538, 268, 4);
    drawText(batch, "Snarf nest", 538, 248, 4);
    drawText(batch, "the SNARF", 538, 228, 4);
  }

  /** Four columns of 16 entries. */
  private void drawHighScores(Batch batch) {
    List<HighScores.Entry> entries = game.highScores.entries();
    for (int i = 0; i < entries.size(); i++) {
      HighScores.Entry entry = entries.get(i);
      int x = 8 + 156 * (i / 16);
      int y = 23 + 160 - 10 * (i % 16);
      game.painter.textUpTo(batch, String.valueOf(entry.score), x + 48 + 8, y - 15, Ega.slot(2));
      drawText(batch, game.painter.shorten(entry.name, 84), x + 66, y, 6);
    }
  }

  /** flabel() at the original's (x, y), in colour slot {@code color}. */
  private void drawText(Batch batch, String text, int x, int y, int color) {
    game.painter.text(batch, text, x + 8, y - 15, Ega.slot(color));
  }

  /** newbplotxy() of a 16x16 sprite at the original's (x, y). */
  private void drawSprite(Batch batch, TextureRegion region, int x, int y) {
    batch.draw(region, (x + 8) / (float) TILE_SIZE, (y - 23) / (float) TILE_SIZE, 1, 1);
  }
}
