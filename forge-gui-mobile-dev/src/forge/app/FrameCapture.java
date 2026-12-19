package forge.app;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Desktop-only, on-demand snapshot of Forge's own back buffer before GLFW swaps it. */
final class FrameCapture implements ApplicationListener {
    private static final Path DIR = Path.of("target", Boolean.getBoolean("forge.compare") ? "capture-compare"
            : Boolean.getBoolean("forge.portraitPreview") ? "capture-portrait" : "capture");
    private final ApplicationListener game;
    private final Thread watcher = new Thread(this::watch, "Forge frame requests");
    private volatile boolean requested;

    FrameCapture(ApplicationListener game) {
        this.game = game;
    }

    @Override
    public void create() {
        game.create();
        watcher.setDaemon(true);
        watcher.start();
    }

    private void watch() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                Thread.sleep(250);
                if (!requested && Files.deleteIfExists(DIR.resolve("request"))) {
                    requested = true;
                    Gdx.graphics.requestRendering();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            Gdx.app.error("FrameCapture", "Cannot read capture requests", e);
        }
    }

    @Override
    public void render() {
        game.render();
        if (!requested) { return; }
        int width = Gdx.graphics.getBackBufferWidth();
        int height = Gdx.graphics.getBackBufferHeight();
        if (width <= 0 || height <= 0) { return; }
        Pixmap image = null;
        try {
            image = Pixmap.createFromFrameBuffer(0, 0, width, height);
            // The window compositor ignores alpha, but PNG readers do not.
            var pixels = image.getPixels();
            for (int i = 3; i < pixels.capacity(); i += 4) {
                pixels.put(i, (byte) 255);
            }
            Path temp = Files.createTempFile(DIR, "frame-", ".png");
            try {
                PixmapIO.writePNG(new FileHandle(temp.toFile()), image, 6, true);
                Files.move(temp, DIR.resolve("latest.png"), StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (Exception e) {
            Gdx.app.error("FrameCapture", "Could not save frame", e);
        } finally {
            if (image != null) { image.dispose(); }
            requested = false;
        }
    }

    @Override public void resize(int width, int height) { game.resize(width, height); }
    @Override public void pause() { game.pause(); }
    @Override public void resume() { game.resume(); }
    @Override public void dispose() {
        watcher.interrupt();
        game.dispose();
    }
}
