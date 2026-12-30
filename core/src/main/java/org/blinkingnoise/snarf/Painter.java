package org.blinkingnoise.snarf;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.utils.Disposable;

import java.util.regex.Pattern;

import static org.blinkingnoise.snarf.Snarf.TILE_SIZE;

/**
 * Draws text, in the font that comes with libGDX, and boxes. Coordinates
 * are pixels of the playfield (16 per tile, y up).
 */
final class Painter implements Disposable {

  /** The height of a line of text, with what goes below the base line. */
  static final int TEXT_HEIGHT = 8;
  private static final float TEXT_CAP_HEIGHT = 6;
  // From the bottom of the line to the top of the capitals.
  private static final float TEXT_TOP = 7.5f;
  // Between text and the edge of its background.
  private static final int PADDING = 3;
  private static final float DIGIT_CAP_HEIGHT = 14;
  private static final Pattern CONTROL_CHARACTERS = Pattern.compile("\\p{Cc}");

  private final BitmapFont font = newFont(TEXT_CAP_HEIGHT);
  private final BitmapFont digitFont = newFont(DIGIT_CAP_HEIGHT);
  private final GlyphLayout layout = new GlyphLayout();
  private final Texture pixel;

  Painter() {
    Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
    pixmap.setColor(Color.WHITE);
    pixmap.fill();
    pixel = new Texture(pixmap);
    pixmap.dispose();
  }

  /** libGDX's font in a size, given in pixels, for a view that is measured in tiles. */
  private static BitmapFont newFont(float capHeight) {
    BitmapFont font = new BitmapFont();
    font.setUseIntegerPositions(false);
    font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
    trimGlyphs(font);
    float scale = capHeight / font.getCapHeight() / TILE_SIZE;
    // The view makes the pixels higher than wide, the letters are to keep their shape.
    font.getData().setScale(scale * EgaViewport.PIXEL_ASPECT, scale);
    return font;
  }

  /**
   * The glyphs have no gap between them in the font's texture, so the filter
   * shows a line of the one to the left or above at their edge. Their own
   * first column and row are empty: without them there is nothing to show.
   */
  private static void trimGlyphs(BitmapFont font) {
    for (BitmapFont.Glyph[] page : font.getData().glyphs) {
      if (page == null) {
        continue;
      }
      for (BitmapFont.Glyph glyph : page) {
        if (glyph != null && glyph.height > 0) {
          glyph.srcX++;
          glyph.srcY++;
          glyph.width--;
          glyph.height--;
          glyph.xoffset++;
          font.getData().setGlyphRegion(glyph, font.getRegion());
        }
      }
    }
  }

  float width(String text) {
    layout.setText(font, printable(text));
    return layout.width * TILE_SIZE;
  }

  /** A text cut off with "..." if it is wider than there is room. */
  String shorten(String text, float maxWidth) {
    if (width(text) <= maxWidth) {
      return text;
    }
    int end = text.length() - 1;
    while (end > 0 && width(text.substring(0, end) + "...") > maxWidth) {
      end--;
    }
    return text.substring(0, end) + "...";
  }

  /** Draws text with the bottom left of its line at (x, y). */
  void text(Batch batch, String text, float x, float y, Color color) {
    font.setColor(color);
    font.draw(batch, printable(text), x / TILE_SIZE, (y + TEXT_TOP) / TILE_SIZE);
  }

  /** Draws text on a background of its own, which is a bit wider. */
  void text(Batch batch, String text, float x, float y, Color color, Color background) {
    fill(batch, x - PADDING, y, width(text) + 2 * PADDING, TEXT_HEIGHT, background);
    text(batch, text, x, y, color);
  }

  /** Draws text that ends at an x position. */
  void textUpTo(Batch batch, String text, float right, float y, Color color) {
    text(batch, text, right - width(text), y, color);
  }

  /** Draws a number in big digits that ends at an x position, with its bottom at y. */
  void number(Batch batch, long number, float right, float y, Color color) {
    digitFont.setColor(color);
    layout.setText(digitFont, String.valueOf(number));
    digitFont.draw(batch, layout, right / TILE_SIZE - layout.width, (y + DIGIT_CAP_HEIGHT) / TILE_SIZE);
  }

  void fill(Batch batch, float x, float y, float width, float height, Color color) {
    batch.setColor(color);
    batch.draw(pixel, x / TILE_SIZE, y / TILE_SIZE, width / TILE_SIZE, height / TILE_SIZE);
    batch.setColor(Color.WHITE);
  }

  /** Draws the outline of a box. */
  void outline(Batch batch, float x, float y, float width, float height, Color color) {
    fill(batch, x, y, width, 1, color);
    fill(batch, x, y + height - 1, width, 1, color);
    fill(batch, x, y, 1, height, color);
    fill(batch, x + width - 1, y, 1, height, color);
  }

  /** The names in a level file can have any character, such as a line break. */
  private static String printable(String text) {
    return CONTROL_CHARACTERS.matcher(text).replaceAll(" ");
  }

  @Override
  public void dispose() {
    font.dispose();
    digitFont.dispose();
    pixel.dispose();
  }
}
