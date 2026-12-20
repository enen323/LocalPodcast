package com.localpodcast.feature.subscriptions;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.content.FileProvider;

import java.io.File;

/**
 * OPML 导出文件的分享：生成 {@code ACTION_SEND} 意图交给系统分享面板。
 */
public final class OpmlShare {

    /** 文件提供者的授权名后缀。 */
    public static final String AUTHORITY_SUFFIX = ".fileprovider";

    /** 导出文件的 MIME 类型。 */
    public static final String MIME_TYPE = "text/xml";

    private OpmlShare() {
    }

    /**
     * 生成导出文件的分享地址。
     */
    public static Uri uriForFile(Context context, File file) {
        return FileProvider.getUriForFile(context,
                context.getPackageName() + AUTHORITY_SUFFIX, file);
    }

    /**
     * 生成分享意图。
     */
    public static Intent createShareIntent(Context context, Uri uri) {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType(MIME_TYPE);
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return intent;
    }
}
