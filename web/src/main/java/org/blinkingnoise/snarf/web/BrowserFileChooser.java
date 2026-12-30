package org.blinkingnoise.snarf.web;

import com.badlogic.gdx.Gdx;
import org.blinkingnoise.snarf.FileChooser;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.core.JSArrayReader;
import org.teavm.jso.typedarrays.Int8Array;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.zip.ZipFile;

/**
 * Lets the browser ask for files to open, and saves files as downloads. A
 * page can't get at the player's files: the game gets copies of those chosen
 * in a file system in memory, and writes there what is then downloaded.
 */
final class BrowserFileChooser implements FileChooser {

  /** A file read by the browser. */
  private interface Upload extends JSObject {
    @JSBody(script = "return this.name;")
    String getName();

    @JSBody(script = "return this.data;")
    Int8Array getData();
  }

  @JSFunctor
  private interface OnUpload extends JSObject {
    void accept(JSArrayReader<Upload> files);
  }

  /**
   * Always opens a window: a page isn't told about it by every browser when
   * the player closes it without an answer.
   */
  @Override
  public boolean open(String title, Consumer<List<File>> onAnswer) {
    ask(uploads -> {
      List<File> files = new ArrayList<>();
      for (int i = 0; i < uploads.getLength(); i++) {
        File file = copy(uploads.get(i).getName(), uploads.get(i).getData().copyToJavaArray());
        if (file != null) {
          files.add(file);
        }
      }
      Gdx.app.postRunnable(() -> onAnswer.accept(files));
    });
    return true;
  }

  // What can't be read, a folder for example, is left out. Safari only answers an input that is part of the page.
  @JSBody(params = "onUpload", script = """
    const input = document.createElement('input');
    input.type = 'file';
    input.multiple = true;
    input.hidden = true;
    document.body.append(input);
    input.addEventListener('cancel', () => {
      input.remove();
      onUpload([]);
    });
    input.addEventListener('change', async () => {
      const files = [];
      for (const file of input.files) {
        try {
          files.push({name: file.name, data: new Int8Array(await file.arrayBuffer())});
        } catch (e) {
          console.error(e);
        }
      }
      input.remove();
      onUpload(files);
    });
    input.click();
    """)
  private static native void ask(OnUpload onUpload);

  /** Saves at once, under the name offered: where to is up to the browser and its settings. */
  @Override
  public boolean save(String title, String name, Consumer<List<File>> onAnswer) {
    Gdx.app.postRunnable(() -> {
      File file = copy(name, new byte[0]);
      onAnswer.accept(file == null ? List.of() : List.of(file));
      if (file == null) {
        return;
      }
      try (InputStream in = new FileInputStream(file)) {
        byte[] content = in.readAllBytes();
        // Nothing if writing it failed.
        if (content.length > 0) {
          download(name, content);
        }
      } catch (IOException e) {
        Gdx.app.error("BrowserFileChooser", "saving " + name, e);
      }
    });
    return true;
  }

  @JSBody(params = {"name", "content"}, script = """
    const link = document.createElement('a');
    link.href = URL.createObjectURL(new Blob([content]));
    link.download = name;
    link.click();
    setTimeout(() => URL.revokeObjectURL(link.href), 60000);
    """)
  private static native void download(String name, byte[] content);

  @Override
  public ZipFile openZip(File file) throws IOException {
    return new ZipFile(file);
  }

  /** Puts a file into the file system in memory, null if that fails. */
  static File copy(String name, byte[] content) {
    File file = new File("/files", name);
    file.getParentFile().mkdirs();
    try (OutputStream out = new FileOutputStream(file)) {
      out.write(content);
      return file;
    } catch (IOException e) {
      Gdx.app.error("BrowserFileChooser", "keeping " + name, e);
      return null;
    }
  }
}
