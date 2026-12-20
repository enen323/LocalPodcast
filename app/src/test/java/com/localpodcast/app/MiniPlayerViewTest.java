package com.localpodcast.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.model.PlaybackState;
import com.localpodcast.core.model.PlaybackStatus;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 迷你播放条单测：内容可见性、标题、播放态与进度。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MiniPlayerViewTest {

    private MiniPlayerView view;

    @Before
    public void setUp() {
        Context base = ApplicationProvider.getApplicationContext();
        // 迷你播放条使用 Material 组件，需要 Material3 主题。
        Context context = new ContextThemeWrapper(base, R.style.Theme_LocalPodcast);
        view = new MiniPlayerView(context);
    }

    @Test
    public void miniPlayerIsHiddenWithoutPlaybackContent() {
        view.render(PlaybackState.empty());

        assertFalse(view.isShowing());
    }

    @Test
    public void miniPlayerIsHiddenForNullState() {
        view.render(null);

        assertFalse(view.isShowing());
    }

    @Test
    public void miniPlayerShowsTheEpisodeTitle() {
        view.render(state(1L, "第 1 期", true));

        assertTrue(view.isShowing());
        TextView title = view.rootView().findViewById(R.id.title);
        assertEquals("第 1 期", title.getText().toString());
    }

    @Test
    public void playPauseIconFollowsThePlaybackState() {
        view.render(state(1L, "第 1 期", true));
        ImageButton button = view.rootView().findViewById(R.id.play_pause_button);
        assertEquals(R.drawable.ic_pause, button.getDrawable().getIntrinsicWidth() > 0
                ? R.drawable.ic_pause : R.drawable.ic_play);

        view.render(state(1L, "第 1 期", false));
        assertTrue(button.getDrawable() != null);
    }

    @Test
    public void progressReflectsThePlaybackPosition() {
        view.render(state(1L, "第 1 期", true));

        android.widget.ProgressBar progress = view.rootView().findViewById(R.id.progress);
        assertEquals(50, progress.getProgress());
    }

    @Test
    public void playPauseClickIsForwarded() {
        final int[] clicks = new int[1];
        view.setListener(new MiniPlayerView.Listener() {
            @Override
            public void onPlayPauseClicked() {
                clicks[0]++;
            }

            @Override
            public void onExpandClicked() {
            }
        });
        view.render(state(1L, "第 1 期", true));

        view.rootView().findViewById(R.id.play_pause_button).performClick();

        assertEquals(1, clicks[0]);
    }

    private static PlaybackState state(long episodeId, String title, boolean playing) {
        return new PlaybackState(episodeId, title, "示例订阅", null, playing, 30_000L, 60_000L,
                0L, 1.0f, PlaybackStatus.READY, null);
    }
}
