package com.example.azotamini.core.utils;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Tiện ích tải và hiển thị ảnh đại diện (Avatar).
 * Hỗ trợ bộ nhớ đệm (LruCache), tải ảnh bất đồng bộ qua OkHttpClient và cắt ảnh thành hình tròn (Circular Bitmap).
 * Nếu không có avatar, tự động hiển thị ký tự viết tắt đại diện cho tên (Fallback TextView).
 */
public class AvatarLoader {
    private static final int MAX_MEMORY = (int) (Runtime.getRuntime().maxMemory() / 1024);
    private static final int CACHE_SIZE = Math.max(1024, MAX_MEMORY / 8);

    private static final LruCache<String, Bitmap> BITMAP_CACHE = new LruCache<String, Bitmap>(CACHE_SIZE) {
        @Override
        protected int sizeOf(String key, Bitmap bitmap) {
            return bitmap.getByteCount() / 1024;
        }
    };

    private static final OkHttpClient HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build();

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(3);
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    /**
     * Tải ảnh đại diện từ URL và hiển thị lên ImageView.
     * Nếu URL rỗng hoặc lỗi, ẩn ImageView và hiển thị TextView fallback chứa chữ cái đầu tiên của họ tên.
     *
     * @param imageView   ImageView dùng để hiển thị avatar
     * @param tvFallback  TextView hiển thị ký tự đại diện khi không có ảnh
     * @param avatarUrl   Đường dẫn URL của ảnh đại diện
     * @param fullName    Họ tên người dùng
     */
    public static void loadAvatar(ImageView imageView, TextView tvFallback, String avatarUrl, String fullName) {
        String initial = getInitial(fullName);
        if (tvFallback != null) {
            tvFallback.setText(initial);
        }

        if (avatarUrl == null || avatarUrl.trim().isEmpty()) {
            if (imageView != null) imageView.setVisibility(View.GONE);
            if (tvFallback != null) tvFallback.setVisibility(View.VISIBLE);
            return;
        }

        String url = avatarUrl.trim();
        Bitmap cached = BITMAP_CACHE.get(url);
        if (cached != null) {
            if (imageView != null) {
                imageView.setImageBitmap(cached);
                imageView.setVisibility(View.VISIBLE);
            }
            if (tvFallback != null) tvFallback.setVisibility(View.GONE);
            return;
        }

        if (imageView != null) {
            imageView.setTag(url);
            imageView.setVisibility(View.GONE);
        }
        if (tvFallback != null) tvFallback.setVisibility(View.VISIBLE);

        EXECUTOR.execute(() -> {
            try {
                Request request = new Request.Builder().url(url).build();
                Response response = HTTP_CLIENT.newCall(request).execute();
                if (response.isSuccessful() && response.body() != null) {
                    InputStream is = response.body().byteStream();
                    Bitmap decoded = BitmapFactory.decodeStream(is);
                    response.close();

                    if (decoded != null) {
                        Bitmap circular = getCircularBitmap(decoded);
                        BITMAP_CACHE.put(url, circular);

                        MAIN_HANDLER.post(() -> {
                            if (imageView != null && url.equals(imageView.getTag())) {
                                imageView.setImageBitmap(circular);
                                imageView.setVisibility(View.VISIBLE);
                                if (tvFallback != null) tvFallback.setVisibility(View.GONE);
                            }
                        });
                    }
                } else {
                    response.close();
                }
            } catch (Exception ignored) {}
        });
    }

    /**
     * Chuyển đổi Bitmap hình chữ nhật thành Bitmap hình tròn bo góc.
     *
     * @param bitmap Bitmap gốc
     * @return Bitmap hình tròn
     */
    public static Bitmap getCircularBitmap(Bitmap bitmap) {
        if (bitmap == null) return null;
        int size = Math.min(bitmap.getWidth(), bitmap.getHeight());
        Bitmap output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);

        final Paint paint = new Paint();
        final Rect rect = new Rect(0, 0, size, size);
        final RectF rectF = new RectF(rect);

        paint.setAntiAlias(true);
        canvas.drawARGB(0, 0, 0, 0);
        canvas.drawRoundRect(rectF, size / 2f, size / 2f, paint);

        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        int left = (bitmap.getWidth() - size) / 2;
        int top = (bitmap.getHeight() - size) / 2;
        Rect srcRect = new Rect(left, top, left + size, top + size);
        canvas.drawBitmap(bitmap, srcRect, rect, paint);

        return output;
    }

    /**
     * Lấy ký tự viết tắt đầu tiên của tên (ví dụ: "Nguyễn Văn A" -> "A").
     */
    private static String getInitial(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "?";
        }
        String trimmed = fullName.trim();
        String[] parts = trimmed.split("\\s+");
        String lastPart = parts[parts.length - 1];
        if (!lastPart.isEmpty()) {
            return lastPart.substring(0, 1).toUpperCase();
        }
        return "?";
    }
}
