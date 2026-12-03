package ar.edu.davinci.fogon;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.AsyncTask;
import android.util.Log;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class ImageDownloader extends AsyncTask<String, Integer, Bitmap> {
    private static final int TIMEOUT_MILLIS = 10_000;
    private static final int MAX_BYTES = 15 * 1024 * 1024;
    private static final int MAX_SIDE = 1280;
    private static final String USER_AGENT = "FogonRecipesApp/2.0 (Android)";
    private static final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(16 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap bitmap) {
            return bitmap.getByteCount();
        }
    };

    private final ImageView image;
    private String requestedUrl;

    public ImageDownloader(ImageView image) {
        this.image = image;
    }

    public static void load(ImageView image, String url) {
        image.setTag(url);
        Bitmap cached = cache.get(url);
        if (cached != null) {
            image.setImageBitmap(cached);
            return;
        }
        // Download several images at the same time instead of one after the other.
        new ImageDownloader(image).executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR, url);
    }

    private byte[] readBytes(InputStream content) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = content.read(buffer)) != -1) {
            output.write(buffer, 0, read);
            if (output.size() > MAX_BYTES) throw new IOException("Image is too big");
        }
        return output.toByteArray();
    }

    // Big photos are decoded at a smaller size so they fit in memory.
    private Bitmap decode(byte[] bytes) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);

        options.inSampleSize = 1;
        int longestSide = Math.max(options.outWidth, options.outHeight);
        while (longestSide / options.inSampleSize > MAX_SIDE) options.inSampleSize *= 2;
        options.inJustDecodeBounds = false;
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
    }

    @Override
    protected Bitmap doInBackground(String... strings) {
        String urlDownload = strings[0];
        requestedUrl = urlDownload;
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(urlDownload).openConnection();
            connection.setRequestProperty("User-Agent", USER_AGENT);
            connection.setConnectTimeout(TIMEOUT_MILLIS);
            connection.setReadTimeout(TIMEOUT_MILLIS);
            try (InputStream content = connection.getInputStream()) {
                Bitmap bitmap = decode(readBytes(content));
                if (bitmap != null) cache.put(urlDownload, bitmap);
                return bitmap;
            }
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            Log.e("image-downloader", "Could not download " + urlDownload, e);
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    @Override
    protected void onPostExecute(Bitmap bitmap) {
        super.onPostExecute(bitmap);
        // The view may have been asked for another image while this one was downloading.
        if (!requestedUrl.equals(image.getTag())) return;
        if (bitmap == null) {
            image.setScaleType(ImageView.ScaleType.CENTER);
            image.setImageResource(R.drawable.ic_photo_placeholder);
            return;
        }
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        this.image.setImageBitmap(bitmap);
    }
}
