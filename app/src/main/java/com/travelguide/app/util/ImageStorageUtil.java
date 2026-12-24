package com.travelguide.app.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import com.travelguide.app.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ImageStorageUtil {

    private static final ExecutorService IMAGE_POOL = Executors.newFixedThreadPool(4);
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> MEM_CACHE = new LruCache<String, Bitmap>(
            (int) (Runtime.getRuntime().maxMemory() / 1024 / 10)) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount() / 1024;
        }
    };

    /**
     * Copies a picked gallery URI into app-private storage so the image stays readable across app restarts.
     */
    public static String copyImageToInternal(Context context, Uri sourceUri, String subDir) {
        if (context == null || sourceUri == null) return null;
        try {
            File dir = new File(context.getFilesDir(), subDir);
            if (!dir.exists()) dir.mkdirs();

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream is = context.getContentResolver().openInputStream(sourceUri)) {
                if (is == null) return null;
                BitmapFactory.decodeStream(is, null, bounds);
            }

            int maxDim = 1080;
            int sampleSize = 1;
            while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
                sampleSize *= 2;
            }

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sampleSize;
            Bitmap bitmap;
            try (InputStream is = context.getContentResolver().openInputStream(sourceUri)) {
                if (is == null) return null;
                bitmap = BitmapFactory.decodeStream(is, null, opts);
            }
            if (bitmap == null) return null;

            File outFile = new File(dir, UUID.randomUUID().toString() + ".jpg");
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, fos);
            }
            bitmap.recycle();
            return outFile.getAbsolutePath();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Loads a remote HTTP/HTTPS photo (with memory + disk cache), a local file path, or a drawable resource.
     */
    public static void loadImage(Context context, ImageView imageView, String imagePathOrUrl, int fallbackResId) {
        if (context == null || imageView == null) return;
        imageView.setTag(imagePathOrUrl);

        if (imagePathOrUrl == null || imagePathOrUrl.trim().isEmpty()) {
            imageView.setImageResource(fallbackResId);
            return;
        }
        String key = imagePathOrUrl.trim();

        // 1. Remote URL with memory + disk cache
        if (key.startsWith("http://") || key.startsWith("https://")) {
            Bitmap cached = MEM_CACHE.get(key);
            if (cached != null && !cached.isRecycled()) {
                imageView.setImageBitmap(cached);
                return;
            }
            imageView.setImageResource(fallbackResId);
            final Context appCtx = context.getApplicationContext();
            IMAGE_POOL.execute(() -> {
                Bitmap bmp = fetchOrReadDiskCache(appCtx, key);
                if (bmp != null) {
                    MEM_CACHE.put(key, bmp);
                    MAIN_HANDLER.post(() -> {
                        if (key.equals(imageView.getTag())) {
                            imageView.setImageBitmap(bmp);
                        }
                    });
                }
            });
            return;
        }

        // 2. Resource prefix
        if (key.startsWith("res:")) {
            String resName = key.substring(4);
            int resId = context.getResources().getIdentifier(resName, "drawable", context.getPackageName());
            imageView.setImageResource(resId != 0 ? resId : fallbackResId);
            return;
        }

        // 3. Local file path
        File file = new File(key);
        if (file.exists() && file.isFile()) {
            Bitmap bmp = MEM_CACHE.get(key);
            if (bmp != null && !bmp.isRecycled()) {
                imageView.setImageBitmap(bmp);
                return;
            }
            Bitmap decoded = decodeSampledFile(file, 900);
            if (decoded != null) {
                MEM_CACHE.put(key, decoded);
                imageView.setImageBitmap(decoded);
                return;
            }
        }

        // 4. Fallback drawable name lookup
        int resId = context.getResources().getIdentifier(key, "drawable", context.getPackageName());
        imageView.setImageResource(resId != 0 ? resId : fallbackResId);
    }

    private static Bitmap fetchOrReadDiskCache(Context context, String urlStr) {
        try {
            File cacheDir = new File(context.getCacheDir(), "poi_photos");
            if (!cacheDir.exists()) cacheDir.mkdirs();
            File cachedFile = new File(cacheDir, md5(urlStr) + ".jpg");
            if (cachedFile.exists() && cachedFile.length() > 512) {
                Bitmap b = decodeSampledFile(cachedFile, 900);
                if (b != null) return b;
            }

            HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(8000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            if (conn.getResponseCode() != 200) return null;

            File tmp = new File(cacheDir, md5(urlStr) + ".tmp");
            try (InputStream is = conn.getInputStream(); FileOutputStream fos = new FileOutputStream(tmp)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) > 0) {
                    fos.write(buf, 0, n);
                }
            }
            conn.disconnect();
            if (tmp.length() > 256) {
                if (cachedFile.exists()) cachedFile.delete();
                tmp.renameTo(cachedFile);
                return decodeSampledFile(cachedFile, 900);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static Bitmap decodeSampledFile(File file, int maxDim) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            int sample = 1;
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            return BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        } catch (Exception e) {
            return null;
        }
    }

    private static String md5(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] d = md.digest(input.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : d) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(Math.abs(input.hashCode()));
        }
    }

    public static void loadCircleAvatar(Context context, ImageView imageView, String avatarPath) {
        if (context == null || imageView == null) return;
        imageView.setTag(avatarPath);
        if (avatarPath == null || avatarPath.trim().isEmpty()) {
            imageView.setImageResource(R.drawable.ic_avatar_default);
            return;
        }
        File file = new File(avatarPath);
        if (!file.exists()) {
            imageView.setImageResource(R.drawable.ic_avatar_default);
            return;
        }
        String cacheKey = "avatar:" + avatarPath + ":" + file.lastModified();
        Bitmap cached = MEM_CACHE.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            imageView.setImageBitmap(cached);
            return;
        }
        IMAGE_POOL.execute(() -> {
            Bitmap src = decodeSampledFile(file, 360);
            if (src == null) return;
            Bitmap circle = toCircleBitmap(src);
            if (circle != src) src.recycle();
            MEM_CACHE.put(cacheKey, circle);
            MAIN_HANDLER.post(() -> {
                if (avatarPath.equals(imageView.getTag())) {
                    imageView.setImageBitmap(circle);
                }
            });
        });
    }

    private static Bitmap toCircleBitmap(Bitmap src) {
        int size = Math.min(src.getWidth(), src.getHeight());
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float r = size / 2f;
        canvas.drawCircle(r, r, r, paint);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        int left = (src.getWidth() - size) / 2;
        int top = (src.getHeight() - size) / 2;
        canvas.drawBitmap(src, new Rect(left, top, left + size, top + size), new Rect(0, 0, size, size), paint);
        return out;
    }
}
