package org.blinkingnoise.snarf.lwjgl3;

import com.badlogic.gdx.Gdx;
import org.blinkingnoise.snarf.FileChooser;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.zip.ZipFile;

/**
 * The windows of macOS, Windows or Linux (by zenity, kdialog or the like) to
 * choose files. Each call only returns once its window is closed, so it has
 * a thread of its own, or the game would hang meanwhile.
 */
final class SystemFileChooser implements FileChooser {

  // The library can only have one window at a time.
  private final AtomicBoolean isOpen = new AtomicBoolean();

  // No filter for the names: those of version 2.60 end with a number, SNARFLEV.nnn.
  @Override
  public boolean open(String title, Consumer<List<File>> onAnswer) {
    return ask(() -> {
      // Several files come in one string with bars between them.
      String files = TinyFileDialogs.tinyfd_openFileDialog(title, null, null, null, true);
      return files == null ? List.of() : Arrays.stream(files.split("\\|")).map(File::new).toList();
    }, onAnswer);
  }

  @Override
  public boolean save(String title, String name, Consumer<List<File>> onAnswer) {
    return ask(() -> {
      String file = TinyFileDialogs.tinyfd_saveFileDialog(title, name, null, null);
      return file == null ? List.of() : List.of(new File(file));
    }, onAnswer);
  }

  @Override
  public ZipFile openZip(File file) throws IOException {
    // Names that aren't in UTF-8 would be an error otherwise.
    return new ZipFile(file, StandardCharsets.ISO_8859_1);
  }

  private boolean ask(Supplier<List<File>> window, Consumer<List<File>> onAnswer) {
    if (!isOpen.compareAndSet(false, true)) {
      return false;
    }
    Thread thread = new Thread(() -> {
      List<File> files = List.of();
      try {
        files = window.get();
      } catch (RuntimeException | LinkageError e) {
        Gdx.app.error("SystemFileChooser", "no window to choose a file", e);
      } finally {
        isOpen.set(false);
      }
      List<File> answer = files;
      Gdx.app.postRunnable(() -> onAnswer.accept(answer));
    }, "file chooser");
    // The game can end while the window is open.
    thread.setDaemon(true);
    thread.start();
    return true;
  }
}
