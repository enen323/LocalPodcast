package com.localpodcast.core.playback;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import androidx.annotation.Nullable;
import androidx.media3.common.util.BitmapLoader;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.ListeningExecutorService;
import com.google.common.util.concurrent.MoreExecutors;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * 通过 OkHttp 加载网络封面图。
 *
 * <p>Media3 默认的位图加载器只支持本地内容地址，而播客封面基本都是网络地址，
 * 因此这里自行实现一个带缓存的加载器：通知每次刷新都会重新构建，
 * 缓存保证同一张封面只下载一次。
 */
public final class HttpBitmapLoader implements BitmapLoader {

    /** 封面最大边长（像素），超过则按比例缩小，避免通知占用过多内存。 */
    private static final int MAX_DIMENSION = 512;

    private final OkHttpClient client;
    private final ExecutorService executor;
    private final ListeningExecutorService listeningExecutor;
    private final Map<String, ListenableFuture<Bitmap>> cache = new ConcurrentHashMap<>();

    public HttpBitmapLoader(OkHttpClient client) {
        this.client = client;
        this.executor = Executors.newSingleThreadExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "podcast-artwork");
                thread.setDaemon(true);
                return thread;
            }
        });
        this.listeningExecutor = MoreExecutors.listeningDecorator(this.executor);
    }

    @Override
    public boolean supportsMimeType(String mimeType) {
        return mimeType != null && mimeType.startsWith("image/");
    }

    @Override
    public ListenableFuture<Bitmap> decodeBitmap(byte[] data) {
        if (data == null || data.length == 0) {
            return null;
        }
        return listeningExecutor.submit(() -> {
            Bitmap bitmap = BitmapFactory.decodeByteArray(data, 0, data.length);
            if (bitmap == null) {
                throw new IOException("封面解码失败");
            }
            return bitmap;
        });
    }

    @Nullable
    @Override
    public ListenableFuture<Bitmap> loadBitmap(Uri uri) {
        if (uri == null || client == null) {
            return null;
        }
        String url = uri.toString();
        if (url.trim().isEmpty()) {
            return null;
        }
        ListenableFuture<Bitmap> cached = cache.get(url);
        if (cached != null) {
            return cached;
        }
        ListenableFuture<Bitmap> future = listeningExecutor.submit(() -> {
            Request request = new Request.Builder().url(url).build();
            try (Response response = client.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    throw new IOException("封面下载失败：" + response.code());
                }
                ResponseBody body = response.body();
                if (body == null) {
                    throw new IOException("封面内容为空");
                }
                try (InputStream input = body.byteStream()) {
                    byte[] bytes = readAll(input);
                    Bitmap bitmap = decodeScaled(bytes);
                    if (bitmap == null) {
                        throw new IOException("封面解码失败");
                    }
                    return bitmap;
                }
            }
        });
        cache.put(url, future);
        // 下载失败的封面不缓存，避免后续一直失败。
        Futures.addCallback(future, new com.google.common.util.concurrent.FutureCallback<Bitmap>() {
            @Override
            public void onSuccess(@Nullable Bitmap result) {
                // 成功结果保留在缓存中。
            }

            @Override
            public void onFailure(Throwable t) {
                cache.remove(url);
            }
        }, MoreExecutors.directExecutor());
        return future;
    }

    /** 释放线程池。 */
    public void release() {
        executor.shutdownNow();
        cache.clear();
    }

    private static byte[] readAll(InputStream input) throws IOException {
        java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = input.read(buffer)) != -1) {
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    /** 解码并按最大边长缩放。 */
    private static Bitmap decodeScaled(byte[] bytes) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        int sample = 1;
        int longest = Math.max(bounds.outWidth, bounds.outHeight);
        while (longest / sample > MAX_DIMENSION) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
    }
}
