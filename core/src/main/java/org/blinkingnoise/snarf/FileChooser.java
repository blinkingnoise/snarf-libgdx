package org.blinkingnoise.snarf;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;
import java.util.zip.ZipFile;

/**
 * The system's windows to choose a file, which only the platform's module
 * can open. They are open beside the game, which goes on; the answer comes
 * later, on the game's thread: the files chosen, none if it was cancelled.
 * Also what else about files differs between the platforms.
 */
public interface FileChooser {

  /**
   * Asks for files that exist, one or several.
   *
   * @return whether the window opens; not if there is still one open
   */
  boolean open(String title, Consumer<List<File>> onAnswer);

  /**
   * Asks where to save a file; the system asks before one is replaced.
   *
   * @param name the name offered
   * @return whether the window opens; not if there is still one open
   */
  boolean save(String title, String name, Consumer<List<File>> onAnswer);

  /** Opens a ZIP file, if the platform can do that also one with names that aren't in UTF-8. */
  ZipFile openZip(File file) throws IOException;
}
