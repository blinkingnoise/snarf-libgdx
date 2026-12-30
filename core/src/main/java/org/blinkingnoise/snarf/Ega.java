package org.blinkingnoise.snarf;

import com.badlogic.gdx.graphics.Color;

/** The original's EGA colours. */
public final class Ega {

  // palette[] from SNARF.H: the EGA colour value init_screen() puts into
  // each of the 16 colour slots (MAIN.C:288).
  private static final int[] PALETTE = {0, 20, 36, 52, 38, 54, 18, 10, 27, 9, 13, 47, 37, 39, 7, 63};

  private Ega() {
  }

  /** The colour of one of the 16 colour slots, as the game sets them up. */
  public static Color slot(int index) {
    return color(PALETTE[index]);
  }

  /**
   * Decodes a 6-bit EGA colour value (as passed to setcolors()): bits 0-2
   * are blue/green/red at 2/3 intensity, bits 3-5 add 1/3 intensity.
   */
  public static Color color(int value) {
    float red = ((value >> 2) & 1) * 2 / 3f + ((value >> 5) & 1) / 3f;
    float green = ((value >> 1) & 1) * 2 / 3f + ((value >> 4) & 1) / 3f;
    float blue = (value & 1) * 2 / 3f + ((value >> 3) & 1) / 3f;
    return new Color(red, green, blue, 1f);
  }

  /** The colour slot whose colour comes nearest to another one. */
  static int nearestSlot(Color color) {
    int nearest = 0;
    float best = Float.MAX_VALUE;
    for (int slot = 0; slot < PALETTE.length; slot++) {
      Color candidate = slot(slot);
      float distance = Math.abs(candidate.r - color.r) + Math.abs(candidate.g - color.g) + Math.abs(candidate.b - color.b);
      if (distance < best) {
        best = distance;
        nearest = slot;
      }
    }
    return nearest;
  }
}
