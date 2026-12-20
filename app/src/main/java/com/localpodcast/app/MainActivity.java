package com.localpodcast.app;

import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.localpodcast.app.databinding.ActivityMainBinding;
import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.model.PlaybackState;
import com.localpodcast.core.playback.PlaybackController;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 唯一的 Activity，承载 Navigation 图与底部导航。
 *
 * <p>底部导航连接订阅、剧集、收藏、下载与统计；设置与播放器通过工具栏菜单进入。
 * 跨页面跳转由本 Activity 实现 {@link AppNavigator} 契约完成，功能模块之间不互相依赖。
 *
 * <p>底部全局迷你播放条直接观察播放核心状态，因此与全屏播放器始终一致。
 */
@AndroidEntryPoint
public class MainActivity extends AppCompatActivity implements AppNavigator {

    /** 订阅 id 参数名。 */
    public static final String ARG_FEED_ID = "feedId";

    /** 剧集 id 参数名。 */
    public static final String ARG_EPISODE_ID = "episodeId";

    /** 播放位置参数名（毫秒）。 */
    public static final String ARG_POSITION_MS = "positionMs";

    @Inject
    PlaybackController playbackController;

    private ActivityMainBinding binding;
    private NavController navController;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment != null) {
            navController = navHostFragment.getNavController();
            NavigationUI.setupWithNavController(binding.bottomNavigation, navController);
            navController.addOnDestinationChangedListener((controller, destination, args) ->
                    updateMiniPlayerVisibility(destination.getId()));
        }

        setupMiniPlayer();
    }

    /**
     * 绑定全局迷你播放条。
     *
     * <p>迷你播放条直接观察播放核心的状态，因此与全屏播放器始终一致；
     * 界面重建后重新观察即可恢复，不会出现状态漂移。
     */
    private void setupMiniPlayer() {
        binding.miniPlayer.setListener(new MiniPlayerView.Listener() {
            @Override
            public void onPlayPauseClicked() {
                playbackController.togglePlayPause();
            }

            @Override
            public void onExpandClicked() {
                PlaybackState state = playbackController.getState().getValue();
                long episodeId = state == null ? 0L : state.getEpisodeId();
                openPlayer(episodeId, 0L);
            }
        });
        playbackController.getState().observe(this, state -> {
            if (binding == null) {
                return;
            }
            binding.miniPlayer.render(state);
        });
    }

    /** 播放器页与队列页全屏展示时隐藏迷你播放条。 */
    private void updateMiniPlayerVisibility(int destinationId) {
        if (binding == null) {
            return;
        }
        boolean fullScreen = destinationId == R.id.playerFragment
                || destinationId == R.id.queueFragment;
        if (fullScreen) {
            binding.miniPlayer.setVisibility(View.GONE);
        } else {
            PlaybackState state = playbackController.getState().getValue();
            binding.miniPlayer.render(state);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_settings) {
            if (navController != null) {
                navController.navigate(R.id.settingsFragment);
            }
            return true;
        }
        if (item.getItemId() == R.id.action_search) {
            openSearch();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void openFeedDetail(long feedId) {
        Bundle args = new Bundle();
        args.putLong(ARG_FEED_ID, feedId);
        navigate(R.id.feedDetailFragment, args);
    }

    @Override
    public void openEpisodeDetail(long episodeId) {
        Bundle args = new Bundle();
        args.putLong(ARG_EPISODE_ID, episodeId);
        navigate(R.id.episodeDetailFragment, args);
    }

    @Override
    public void openSearch() {
        navigate(R.id.searchFragment, null);
    }

    @Override
    public void openFavorites() {
        navigate(R.id.favoritesFragment, null);
    }

    @Override
    public void openPlayer(long episodeId, long positionMs) {
        Bundle args = new Bundle();
        args.putLong(ARG_EPISODE_ID, episodeId);
        args.putLong(ARG_POSITION_MS, positionMs);
        navigate(R.id.playerFragment, args);
    }

    @Override
    public void openQueue() {
        navigate(R.id.queueFragment, null);
    }

    @Override
    public void playEpisode(long episodeId) {
        playbackController.playNow(episodeId);
        openPlayer(episodeId, 0L);
    }

    @Override
    public void enqueueEpisode(long episodeId) {
        playbackController.enqueue(episodeId);
    }

    @Override
    public void openSettings() {
        navigate(R.id.settingsFragment, null);
    }

    private void navigate(int destinationId, Bundle args) {
        if (navController == null) {
            return;
        }
        if (args == null) {
            navController.navigate(destinationId);
        } else {
            navController.navigate(destinationId, args);
        }
    }
}
