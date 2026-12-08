package com.example.qluvx.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Base64;
import android.widget.ImageView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.bumptech.glide.Glide;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * Compresses picked gallery photos into small Base64 JPEG payloads suitable for Firestore documents
 * (zero Firebase Storage required) and decodes them smoothly into ImageViews via Glide.
 */
public final class ImageBase64Util {

    private static final int MAX_DIMENSION = 480;
    private static final int JPEG_QUALITY = 65;
    private static final String DATA_URI_PREFIX = "data:image/jpeg;base64,";

    private ImageBase64Util() {
    }

    @Nullable
    public static String uriToCompressedBase64(@NonNull Context context, @NonNull Uri uri) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream is = context.getContentResolver().openInputStream(uri)) {
                if (is == null) return null;
                BitmapFactory.decodeStream(is, null, bounds);
            }

            int sampleSize = 1;
            int maxSrc = Math.max(bounds.outWidth, bounds.outHeight);
            while (maxSrc / sampleSize > MAX_DIMENSION * 2) {
                sampleSize *= 2;
            }

            BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
            decodeOpts.inSampleSize = sampleSize;
            Bitmap decoded;
            try (InputStream is = context.getContentResolver().openInputStream(uri)) {
                if (is == null) return null;
                decoded = BitmapFactory.decodeStream(is, null, decodeOpts);
            }
            if (decoded == null) return null;

            Bitmap scaled = scaleDown(decoded, MAX_DIMENSION);
            if (scaled != decoded) {
                decoded.recycle();
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out);
            scaled.recycle();

            byte[] bytes = out.toByteArray();
            if (bytes.length > 240_000) {
                // Re-compress more tightly if unexpectedly dense
                Bitmap retry = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (retry != null) {
                    ByteArrayOutputStream out2 = new ByteArrayOutputStream();
                    retry.compress(Bitmap.CompressFormat.JPEG, 45, out2);
                    retry.recycle();
                    bytes = out2.toByteArray();
                }
            }
            return DATA_URI_PREFIX + Base64.encodeToString(bytes, Base64.NO_WRAP);
        } catch (Exception e) {
            return null;
        }
    }

    private static Bitmap scaleDown(@NonNull Bitmap source, int maxSide) {
        int w = source.getWidth();
        int h = source.getHeight();
        if (w <= maxSide && h <= maxSide) {
            return source;
        }
        float ratio = Math.min((float) maxSide / w, (float) maxSide / h);
        int targetW = Math.max(1, Math.round(w * ratio));
        int targetH = Math.max(1, Math.round(h * ratio));
        return Bitmap.createScaledBitmap(source, targetW, targetH, true);
    }

    @Nullable
    public static byte[] decodeBase64(@Nullable String base64) {
        if (TextUtils.isEmpty(base64)) return null;
        try {
            String raw = base64;
            int commaIdx = raw.indexOf(',');
            if (commaIdx >= 0) {
                raw = raw.substring(commaIdx + 1);
            }
            return Base64.decode(raw, Base64.DEFAULT);
        } catch (Exception e) {
            return null;
        }
    }

    public static void loadProfileImage(
            @NonNull ImageView target,
            @Nullable String photoBase64,
            @Nullable String displayName,
            boolean circleCrop
    ) {
        Drawable fallback = createMonogramDrawable(target.getContext(), displayName);
        byte[] decoded = decodeBase64(photoBase64);
        if (decoded != null && decoded.length > 0) {
            if (circleCrop) {
                Glide.with(target)
                        .load(decoded)
                        .circleCrop()
                        .placeholder(fallback)
                        .error(fallback)
                        .into(target);
            } else {
                Glide.with(target)
                        .load(decoded)
                        .centerCrop()
                        .placeholder(fallback)
                        .error(fallback)
                        .into(target);
            }
        } else {
            Glide.with(target).clear(target);
            target.setImageDrawable(fallback);
        }
    }

    @NonNull
    public static Drawable createMonogramDrawable(@NonNull Context context, @Nullable String name) {
        String safe = (name != null && !name.trim().isEmpty()) ? name.trim() : "V";
        String initials = safe.substring(0, 1).toUpperCase();
        int hash = Math.abs(safe.hashCode());
        int[][] palettes = new int[][]{
                {Color.parseColor("#FF1B6B"), Color.parseColor("#4C1D95")},
                {Color.parseColor("#A855F7"), Color.parseColor("#1E1B4B")},
                {Color.parseColor("#E6B800"), Color.parseColor("#581C87")},
                {Color.parseColor("#EC4899"), Color.parseColor("#0F172A")},
                {Color.parseColor("#06B6D4"), Color.parseColor("#312E81")}
        };
        int[] chosen = palettes[hash % palettes.length];

        int size = 256;
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setShader(new LinearGradient(0, 0, size, size, chosen[0], chosen[1], Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, size, size, bgPaint);

        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(104f);
        textPaint.setFakeBoldText(true);
        textPaint.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float textY = (size / 2f) - ((fm.ascent + fm.descent) / 2f);
        canvas.drawText(initials, size / 2f, textY, textPaint);

        return new BitmapDrawable(context.getResources(), bmp);
    }
}
