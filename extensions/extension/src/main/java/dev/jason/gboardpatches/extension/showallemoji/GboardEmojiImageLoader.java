package dev.jason.gboardpatches.extension.showallemoji;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Downloads emoji pictures from Google's public Noto Emoji image host and keeps them on disk. */
final class GboardEmojiImageLoader {
    private static final String URL_FORMAT =
            "https://fonts.gstatic.com/s/e/notoemoji/latest/%s/128.png";
    private static final String DIRECTORY = "patches_emoji_images";
    private static final int CONNECT_TIMEOUT_MS = 8_000;
    private static final int READ_TIMEOUT_MS = 10_000;
    private static final int MAX_IMAGE_BYTES = 256 * 1024;

    private GboardEmojiImageLoader() {
    }

    /** Lower-case code points, at least four digits each, joined by underscores. */
    static String imageName(String emoji) {
        StringBuilder name = new StringBuilder();
        emoji.codePoints().forEach(codePoint -> {
            if (name.length() > 0) {
                name.append('_');
            }
            name.append(String.format(java.util.Locale.ROOT, "%04x", codePoint));
        });
        return name.toString();
    }

    /** Blocking. Returns null when the picture is unavailable. */
    static Bitmap load(Context context, String emoji) {
        String name = imageName(emoji);
        File directory = new File(context.getCacheDir(), DIRECTORY);
        File file = new File(directory, name + ".png");
        Bitmap stored = file.isFile() ? BitmapFactory.decodeFile(file.getPath()) : null;
        if (stored != null) {
            return stored;
        }
        try {
            byte[] data = download(String.format(java.util.Locale.ROOT, URL_FORMAT, name));
            Bitmap bitmap = BitmapFactory.decodeByteArray(data, 0, data.length);
            if (bitmap != null) {
                store(directory, file, data);
            }
            return bitmap;
        } catch (IOException | RuntimeException unavailable) {
            return null;
        }
    }

    private static byte[] download(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        try {
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Accept", "image/png");
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("Emoji image HTTP " + connection.getResponseCode());
            }
            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    if (output.size() + read > MAX_IMAGE_BYTES) {
                        throw new IOException("Emoji image is too large");
                    }
                    output.write(buffer, 0, read);
                }
                return output.toByteArray();
            }
        } finally {
            connection.disconnect();
        }
    }

    private static void store(File directory, File file, byte[] data) {
        File partial = new File(directory, file.getName() + ".part");
        if (!directory.isDirectory() && !directory.mkdirs()) {
            return;
        }
        try (FileOutputStream output = new FileOutputStream(partial)) {
            output.write(data);
        } catch (IOException unavailable) {
            partial.delete();
            return;
        }
        if (!partial.renameTo(file)) {
            partial.delete();
        }
    }
}
