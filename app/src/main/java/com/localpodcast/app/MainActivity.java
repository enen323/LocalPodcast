package com.localpodcast.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.google.android.material.badge.BadgeDrawable;
import com.localpodcast.app.databinding.ActivityMainBinding;
import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.model.PlaybackState;
import com.localpodcast.core.model.repository.InboxRepository;
import com.localpodcast.core.playback.PlaybackController;
import com.localpodcast.core.playback.PlaybackService;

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

    /** 从通知进入时直接打开收件箱。 */
    public static final String EXTRA_OPEN_INBOX = "openInbox";

    @Inject
    PlaybackController playbackController;

    @Inject
    InboxRepository inboxRepository;

    private ActivityMainBinding binding;
    private NavController navController;
    private NotificationPermissionController notificationPermission;
    private Runnable pendingPlaybackAction;
    private Runnable pendingNotificationAction;

    /** 通知权限申请回调：无论授权与否都继续播放。 */
    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (notificationPermission != null) {
                    notificationPermission.onResult(granted);
                }
                Runnable playback = pendingPlaybackAction;
                pendingPlaybackAction = null;
                if (playback != null) {
                    playback.run();
                }
                Runnable notification = pendingNotificationAction;
                pendingNotificationAction = null;
                if (notification != null && granted) {
                    notification.run();
                }
                notifyIfNotificationUnavailable();
            });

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

        notificationPermission = new NotificationPermissionController(Build.VERSION.SDK_INT,
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                        == PackageManager.PERMISSION_GRANTED);

        setupMiniPlayer();
        setupInboxBadge();

        // 点击通知回到应用时直接打开播放器页。
        binding.getRoot().post(() -> openPlayerFromIntent(getIntent()));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openPlayerFromIntent(intent);
    }

    /**
     * 处理“点击通知回到播放器”的 Intent。
     *
     * @param intent 启动 Intent
     */
    private void openPlayerFromIntent(Intent intent) {
        if (intent == null) {
            return;
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_INBOX, false)) {
            openInbox();
            return;
        }
        if (!intent.getBooleanExtra(PlaybackService.EXTRA_OPEN_PLAYER, false)) {
            return;
        }
        PlaybackState state = playbackController.getState().getValue();
        if (state == null || state.getEpisodeId() <= 0L) {
            return;
        }
        openPlayer(state.getEpisodeId(), state.getPositionMs());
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

    /** 底部导航收件箱角标：观察未读数，超过 99 显示 99+。 */
    private void setupInboxBadge() {
        inboxRepository.observeUnreadCount().observe(this, count -> {
            if (binding == null) {
                return;
            }
            int unread = count == null ? 0 : count;
            BadgeDrawable badge = binding.bottomNavigation.getOrCreateBadge(R.id.inboxFragment);
            badge.setVisible(unread > 0);
            badge.setMaxCharacterCount(3);
            badge.setNumber(unread);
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
        if (item.getItemId() == R.id.action_knowledge) {
            openKnowledgeAsk(0L);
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
    public void openInbox() {
        navigate(R.id.inboxFragment, null);
    }

    @Override
    public void openSearch() {
        navigate(R.id.searchFragment, null);
    }

    @Override
    public void openDiscover() {
        navigate(R.id.discoverFragment, null);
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
        startPlayback(() -> playbackController.playNow(episodeId));
        openPlayer(episodeId, 0L);
    }

    /**
     * 开始播放：必要时先申请通知权限。
     *
     * <p>Android 13+ 首次播放前申请 {@code POST_NOTIFICATIONS}；用户拒绝后仍然播放，
     * 只提示通知不可用（验收项 BG-04）。
     *
     * @param action 真正的播放动作
     */
    private void startPlayback(Runnable action) {
        if (notificationPermission != null && notificationPermission.needsPermission()) {
            notificationPermission.markRequested();
            pendingPlaybackAction = action;
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        action.run();
        notifyIfNotificationUnavailable();
    }

    @Override
    public void requestNotificationPermission(Runnable onReady) {
        if (notificationPermission != null && notificationPermission.needsPermission()) {
            notificationPermission.markRequested();
            pendingNotificationAction = onReady;
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        if (onReady != null && notificationPermission != null && notificationPermission.isGranted()) {
            onReady.run();
        }
        notifyIfNotificationUnavailable();
    }

    /** 通知不可用时给出提示。 */
    private void notifyIfNotificationUnavailable() {
        if (notificationPermission != null && notificationPermission.isDenied()) {
            Toast.makeText(this, R.string.app_notification_unavailable, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void playEpisodeFrom(long episodeId, long positionMs) {
        startPlayback(() -> playbackController.playNow(episodeId, positionMs));
        openPlayer(episodeId, positionMs);
    }

    @Override
    public void enqueueEpisode(long episodeId) {
        playbackController.enqueue(episodeId);
    }

    @Override
    public void openSettings() {
        navigate(R.id.settingsFragment, null);
    }

    @Override
    public void openKnowledgeAsk(long episodeId) {
        Bundle args = new Bundle();
        args.putLong(ARG_EPISODE_ID, episodeId);
        navigate(R.id.knowledgeAskFragment, args);
    }

    @Override
    public void openKnowledgeCard(long episodeId) {
        Bundle args = new Bundle();
        args.putLong(ARG_EPISODE_ID, episodeId);
        navigate(R.id.knowledgeCardFragment, args);
    }

    @Override
    public void openEpisodeNotes(long episodeId) {
        Bundle args = new Bundle();
        args.putLong(ARG_EPISODE_ID, episodeId);
        navigate(R.id.episodeNotesFragment, args);
    }

    @Override
    public void openTranscript(long episodeId) {
        Bundle args = new Bundle();
        args.putLong(ARG_EPISODE_ID, episodeId);
        navigate(R.id.transcriptFragment, args);
    }

    @Override
    public void openTagManagement() {
        navigate(R.id.tagsFragment, null);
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
