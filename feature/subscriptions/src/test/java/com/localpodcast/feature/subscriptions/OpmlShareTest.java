package com.localpodcast.feature.subscriptions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * OPML 导出分享意图单测。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class OpmlShareTest {

    @Test
    public void shareIntentCarriesTheExportedFile() {
        Context context = ApplicationProvider.getApplicationContext();
        Uri uri = Uri.parse("content://" + context.getPackageName() + ".fileprovider/opml/subscriptions.opml");

        Intent intent = OpmlShare.createShareIntent(context, uri);

        assertEquals(Intent.ACTION_SEND, intent.getAction());
        assertEquals("text/xml", intent.getType());
        assertEquals(uri, intent.getParcelableExtra(Intent.EXTRA_STREAM));
        assertTrue((intent.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0);
    }

    @Test
    public void authorityFollowsTheApplicationId() {
        Context context = ApplicationProvider.getApplicationContext();

        assertEquals(context.getPackageName() + ".fileprovider",
                context.getPackageName() + OpmlShare.AUTHORITY_SUFFIX);
    }
}
