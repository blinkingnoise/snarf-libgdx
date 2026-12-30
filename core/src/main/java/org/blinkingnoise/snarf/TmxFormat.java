package org.blinkingnoise.snarf;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.maps.tiled.BaseTmxMapLoader;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.XmlReader;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.zip.CRC32;

/**
 * The levels as maps of the Tiled map editor (TMX). The cell of a column and
 * row is tile (column, row + 1) of the map, below a row left empty for the
 * status line.
 * <ul>
 *   <li>The tileset "map" has the {@link Item}s, "walls" the wall images, of
 *       which a level uses one. On which layer a tile is doesn't matter.</li>
 *   <li>Where the hero starts are the map properties "startX" and "startY",
 *       and where a teleport takes him is "teleport.X.Y" = "X,Y", with y
 *       from the bottom up. "name" and "author" are there if they are set.</li>
 * </ul>
 * The levels that come with the game share the pictures map.png and
 * walls.png. In those of the player the pictures are part of the file, so it
 * can be passed on by itself.
 */
final class TmxFormat {

  private static final int WIDTH = Level.COLUMNS + 1;
  private static final int HEIGHT = Level.ROWS + 3;
  private static final int TILE = Snarf.TILE_SIZE;
  private static final String WALL_IMAGES = "walls.png";
  private static final int FIRST_WALL = 37;
  // Tiled keeps in the highest bits of a cell how its tile is turned.
  private static final int TILE_BITS = 0x0fffffff;

  private static final long PNG_SIGNATURE = 0x89504e470d0a1a0aL;
  // The signature and the first chunk, which has the size of the picture.
  private static final int PNG_HEADER_BYTES = 33;
  private static final int PNG_END = 0x49454e44; // "IEND"
  private static final int MAX_PICTURE_SIZE = 4096;

  private TmxFormat() {
  }

  // --- Reading ---

  /** @throws IOException if it is no level of this game */
  static Level read(byte[] data) throws IOException {
    try {
      return read(new XmlReader().parse(new ByteArrayInputStream(data)));
    } catch (RuntimeException e) {
      // What the parsers throw for anything that isn't as expected.
      throw new IOException("no level", e);
    }
  }

  private static Level read(XmlReader.Element map) throws IOException {
    if (map.getIntAttribute("width") != WIDTH || map.getIntAttribute("height") != HEIGHT) {
      throw new IOException("a map of another size");
    }
    Map<String, String> properties = new HashMap<>();
    if (map.getChildByName("properties") != null) {
      for (XmlReader.Element property : map.getChildByName("properties").getChildrenByName("property")) {
        properties.put(property.getAttribute("name"), property.getAttribute("value", ""));
      }
    }
    // By the number of their first tile.
    TreeMap<Integer, XmlReader.Element> tilesets = new TreeMap<>();
    for (XmlReader.Element tileset : map.getChildrenByName("tileset")) {
      tilesets.put(tileset.getIntAttribute("firstgid"), tileset);
    }

    Level level = new Level();
    level.setName(properties.getOrDefault("name", ""));
    level.setAuthor(properties.getOrDefault("author", ""));
    XmlReader.Element walls = null;
    int wall = 0;
    for (XmlReader.Element layer : map.getChildrenByName("layer")) {
      int[] cells = BaseTmxMapLoader.getTileIds(layer, WIDTH, HEIGHT);
      for (int row = 1; row <= Level.ROWS; row++) {
        for (int column = 1; column <= Level.COLUMNS; column++) {
          int cell = cells[(row + 1) * WIDTH + column] & TILE_BITS;
          if (cell == 0) {
            continue;
          }
          int first = tilesets.floorKey(cell);
          XmlReader.Element tileset = tilesets.get(first);
          if (tileset.getAttribute("name").equals("walls")) {
            if (column < Level.COLUMNS) {
              level.setWall(column, row, true);
            }
            walls = tileset;
            wall = cell - first;
          } else if (Item.ofTile(cell - first + 1) != null) {
            Level.Thing thing = new Level.Thing(Item.ofTile(cell - first + 1), column, row);
            level.put(thing.item().isTeleport() ? leading(thing, properties) : thing);
          }
        }
      }
    }
    readWallImage(level, walls != null ? walls : wallTileset(tilesets), wall);
    level.put(new Level.Thing(Item.HERO, Integer.parseInt(properties.get("startX")),
      Level.tileY(Integer.parseInt(properties.get("startY")))));
    return level;
  }

  /** That of a level without walls. */
  private static XmlReader.Element wallTileset(TreeMap<Integer, XmlReader.Element> tilesets) throws IOException {
    for (XmlReader.Element tileset : tilesets.values()) {
      if (tileset.getAttribute("name", "").equals("walls")) {
        return tileset;
      }
    }
    throw new IOException("no walls");
  }

  /** A teleport with its destination; without one it leads nowhere. */
  private static Level.Thing leading(Level.Thing teleport, Map<String, String> properties) {
    String destination = properties.get(destinationProperty(teleport));
    if (destination == null) {
      return teleport;
    }
    String[] parts = destination.split(",");
    return teleport.leadingTo(Integer.parseInt(parts[0].trim()), Level.tileY(Integer.parseInt(parts[1].trim())));
  }

  private static String destinationProperty(Level.Thing teleport) {
    return "teleport." + teleport.column() + "." + Level.tileY(teleport.row());
  }

  /**
   * The picture in the file, or walls.png. Another one that isn't in the file
   * is not looked for; the level looks like the first one then.
   */
  private static void readWallImage(Level level, XmlReader.Element tileset, int wall) throws IOException {
    XmlReader.Element image = tileset.getChildByName("image");
    XmlReader.Element data = image.getChildByName("data");
    boolean known = data != null || image.getAttribute("source", "").matches("(.*/)?" + Pattern.quote(WALL_IMAGES));
    byte[] png = data != null ? Base64.getDecoder().decode(data.getText().replaceAll("\\s", "")) : Gdx.files.internal(WALL_IMAGES).readBytes();
    if (!isPng(png)) {
      throw new IOException("a damaged picture");
    }
    Pixmap pixmap = new Pixmap(png, 0, png.length);
    int columns = pixmap.getWidth() / TILE;
    int index = known ? wall : 0;
    level.setImage(pixmap, index % columns * TILE, index / columns * TILE);
    pixmap.dispose();
  }

  /**
   * Whether it is a PNG picture of a sensible size with nothing damaged, by
   * the checksums in it. Others must not get to libGDX, whose decoder can hang
   * on them.
   */
  private static boolean isPng(byte[] picture) {
    ByteBuffer data = ByteBuffer.wrap(picture);
    if (picture.length < PNG_HEADER_BYTES || data.getLong() != PNG_SIGNATURE) {
      return false;
    }
    int width = data.getInt(16);
    int height = data.getInt(20);
    if (width < TILE || width > MAX_PICTURE_SIZE || height < TILE || height > MAX_PICTURE_SIZE) {
      return false;
    }
    // Chunks: the length of the data, a type, the data, a checksum of the latter two.
    while (data.remaining() >= 12) {
      int length = data.getInt();
      if (length < 0 || length > data.remaining() - 8) {
        return false;
      }
      CRC32 checksum = new CRC32();
      checksum.update(picture, data.position(), 4 + length);
      boolean last = data.getInt() == PNG_END;
      data.position(data.position() + length);
      if (data.getInt() != (int) checksum.getValue()) {
        return false;
      }
      if (last) {
        return true;
      }
    }
    return false;
  }

  // --- Writing ---

  static byte[] write(Level level) {
    int[][] walls = new int[HEIGHT][WIDTH];
    int[][] collectible = new int[HEIGHT][WIDTH];
    int[][] teleport = new int[HEIGHT][WIDTH];
    for (int row = 1; row <= Level.ROWS; row++) {
      for (int column = 1; column < Level.COLUMNS; column++) {
        walls[row + 1][column] = level.isWall(column, row) ? FIRST_WALL : 0;
      }
    }
    StringBuilder properties = new StringBuilder();
    appendProperty(properties, "name", level.getName());
    appendProperty(properties, "author", level.getAuthor());
    for (Level.Thing thing : level.things()) {
      Item item = thing.item();
      if (item == Item.HERO) {
        properties.append("  <property name=\"startX\" type=\"int\" value=\"").append(thing.column()).append("\"/>\n");
        properties.append("  <property name=\"startY\" type=\"int\" value=\"").append(Level.tileY(thing.row())).append("\"/>\n");
        continue;
      }
      if (item.isTeleport()) {
        appendProperty(properties, destinationProperty(thing),
          thing.destinationColumn() + "," + Level.tileY(thing.destinationRow()));
      }
      int[][] layer = item.isTeleport() ? teleport : item.isNest() || item == Item.LOCK ? walls : collectible;
      layer[thing.row() + 1][thing.column()] = item.tile;
    }

    StringBuilder tmx = new StringBuilder("""
      <?xml version="1.0" encoding="UTF-8"?>
      <map version="1.0" tiledversion="1.1.5" orientation="orthogonal" renderorder="right-down" width="%d" height="%d" tilewidth="%d" tileheight="%d" infinite="0" nextobjectid="1">
       <properties>
      %s </properties>
      """.formatted(WIDTH, HEIGHT, TILE, TILE, properties));
    appendTileset(tmx, 1, "map", 6, 6, Gdx.files.internal("map.png").readBytes());
    appendTileset(tmx, FIRST_WALL, "walls", 1, 1, wallPng(level));
    appendLayer(tmx, "frame", frame());
    appendLayer(tmx, "level", walls);
    appendLayer(tmx, "collectible", collectible);
    appendLayer(tmx, "teleport", teleport);
    return tmx.append("</map>\n").toString().getBytes(StandardCharsets.UTF_8);
  }

  private static void appendProperty(StringBuilder properties, String name, String value) {
    if (!value.isEmpty()) {
      String escaped = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
      properties.append("  <property name=\"").append(name).append("\" value=\"").append(escaped).append("\"/>\n");
    }
  }

  private static void appendTileset(StringBuilder tmx, int first, String name, int columns, int rows, byte[] png) {
    tmx.append("""
       <tileset firstgid="%d" name="%s" tilewidth="%d" tileheight="%d" tilecount="%d" columns="%d">
        <image format="png" width="%d" height="%d">
         <data encoding="base64">%s</data>
        </image>
       </tileset>
      """.formatted(first, name, TILE, TILE, columns * rows, columns, columns * TILE, rows * TILE,
      Base64.getEncoder().encodeToString(png)));
  }

  private static byte[] wallPng(Level level) {
    Pixmap pixmap = level.wallPixmap();
    PixmapIO.PNG png = new PixmapIO.PNG();
    png.setFlipY(false);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try {
      png.write(out, pixmap);
    } catch (IOException e) {
      throw new GdxRuntimeException(e);
    } finally {
      png.dispose();
      pixmap.dispose();
    }
    return out.toByteArray();
  }

  /** The frame around the field, just to look at; the game draws it itself. */
  private static int[][] frame() {
    int[][] frame = new int[HEIGHT][WIDTH];
    for (int row = 1; row < HEIGHT; row++) {
      for (int column = 0; column < WIDTH; column++) {
        frame[row][column] = Sprites.frameTile(column, HEIGHT - 1 - row);
      }
    }
    return frame;
  }

  private static void appendLayer(StringBuilder tmx, String name, int[][] cells) {
    tmx.append(" <layer name=\"").append(name).append("\" width=\"").append(WIDTH).append("\" height=\"").append(HEIGHT)
      .append("\">\n  <data encoding=\"csv\">\n");
    for (int row = 0; row < HEIGHT; row++) {
      for (int column = 0; column < WIDTH; column++) {
        tmx.append(cells[row][column]).append(row == HEIGHT - 1 && column == WIDTH - 1 ? "" : ",");
      }
      tmx.append('\n');
    }
    tmx.append("</data>\n </layer>\n");
  }
}
