package com.localpodcast.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.common.time.LocalTimeProvider;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.database.entity.InboxEntryEntity;
import com.localpodcast.core.database.repository.SubscriptionUpdateCollector;
import com.localpodcast.core.model.repository.SubscriptionNotificationSettingsRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNotificationManager;

/**
 * 订阅更新通知单测：按播客开关生效、每日只提醒一次。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SubscriptionUpdateNotifierTest {

    private Context context;
    private AppDatabase database;
    private SubscriptionUpdateNotifierImpl notifier;
    private SettingsFake settings;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        org.robolectric.Shadows.shadowOf((android.app.Application) context)
                .grantPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS});
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        settings = new SettingsFake();
        LocalTimeProvider time = new LocalTimeProvider() {
            @Override
            public long startOfDayMillis(long epochMillis) {
                return 0L;
            }

            @Override
            public long nextDayStartMillis(long epochMillis) {
                return 86_400_000L;
            }

            @Override
            public long startOfDayOffsetMillis(long epochMillis, int offsetDays) {
                return offsetDays * 86_400_000L;
            }

            @Override
            public long nowMillis() {
                return 1_000L;
            }
        };
        notifier = new SubscriptionUpdateNotifierImpl(context, database,
                new SubscriptionUpdateCollector(database), settings, time,
                new com.localpodcast.core.common.concurrent.SerialWriteQueue());
    }

    @After
    public void tearDown() {
        database.close();
    }

    @Test
    public void notifiesOnlyForOptedInFeedsOncePerDay() {
        long notifiedFeed = seedFeed("https://example.com/a.xml", "播客A", true);
        long silentFeed = seedFeed("https://example.com/b.xml", "播客B", false);
        seedInbox(notifiedFeed, "a-1");
        seedInbox(silentFeed, "b-1");

        notifier.notifySubscriptionUpdates();
        assertEquals(1, shadowNotificationManager().size());

        // 同日多次刷新不重复提醒
        notifier.notifySubscriptionUpdates();
        assertEquals(1, shadowNotificationManager().size());
    }

    @Test
    public void doesNotNotifyWhenGlobalSwitchIsOff() {
        long feedId = seedFeed("https://example.com/a.xml", "播客A", true);
        seedInbox(feedId, "a-1");
        settings.enabled = false;

        notifier.notifySubscriptionUpdates();

        assertEquals(0, shadowNotificationManager().size());
    }

    @Test
    public void clearsNotificationWhenInboxIsEmpty() {
        long feedId = seedFeed("https://example.com/a.xml", "播客A", true);
        seedInbox(feedId, "a-1");
        notifier.notifySubscriptionUpdates();
        assertEquals(1, shadowNotificationManager().size());

        database.inboxDao().archiveAll(1_000L);
        notifier.notifySubscriptionUpdates();
        assertEquals(0, shadowNotificationManager().size());
    }

    private ShadowNotificationManager shadowNotificationManager() {
        return org.robolectric.Shadows.shadowOf(
                (android.app.NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE));
    }

    private long seedFeed(String url, String title, boolean notifyEnabled) {
        FeedEntity feed = new FeedEntity();
        feed.url = url;
        feed.title = title;
        feed.notifyEnabled = notifyEnabled;
        return database.feedDao().insert(feed);
    }

    private void seedInbox(long feedId, String guid) {
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = guid;
        episode.title = guid;
        long episodeId = database.episodeDao().insert(episode);
        InboxEntryEntity entry = new InboxEntryEntity();
        entry.episodeId = episodeId;
        entry.receivedAt = 1_000L;
        database.inboxDao().insert(entry);
        assertNotNull(database.episodeDao().findById(episodeId));
    }

    private static final class SettingsFake implements SubscriptionNotificationSettingsRepository {
        private boolean enabled = true;

        @Override
        public boolean isSubscriptionNotificationsEnabled() {
            return enabled;
        }

        @Override
        public void setSubscriptionNotificationsEnabled(boolean value) {
            enabled = value;
        }
    }
}
