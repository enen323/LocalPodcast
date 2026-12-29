package com.localpodcast.feature.player;

import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.common.text.DurationText;
import com.localpodcast.core.model.Bookmark;
import com.localpodcast.core.model.Chapter;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.core.model.PlaybackSpeed;
import com.localpodcast.core.model.SleepTimerOption;
import com.localpodcast.core.parser.subtitle.SubtitleFormat;
import com.localpodcast.feature.player.databinding.DialogBookmarkListBinding;
import com.localpodcast.feature.player.databinding.FragmentPlayerBinding;

import dagger.hilt.android.AndroidEntryPoint;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 播放器页。
 *
 * <p>展示封面、标题、进度与拖动、倍速、睡眠定时、字幕开关、章节列表、队列入口、
 * 下载状态与播放增强入口，并在播放失败时提供重试入口。
 * 页面只观察 {@link PlayerViewModel} 暴露的不可变状态，不持有播放器，
 * 因此旋转或重建后状态不会漂移。
 */
@AndroidEntryPoint
public class PlayerFragment extends Fragment {

    /** 向前/向后跳转的固定时长（毫秒）。 */
    private static final long SKIP_STEP_MS = 30_000L;

    /** 字幕文件选择器接受的 MIME 类型。 */
    private static final String[] SUBTITLE_MIME_TYPES = {
            "text/vtt", "application/x-subrip", "text/srt", "text/plain"};

    private FragmentPlayerBinding binding;
    private PlayerViewModel viewModel;
    private ChapterAdapter chapterAdapter;
    private BookmarkAdapter bookmarkAdapter;
    private AlertDialog bookmarkDialog;
    private TextView bookmarkDialogEmpty;
    private List<Bookmark> bookmarks = Collections.emptyList();

    private final ExecutorService subtitleExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private ActivityResultLauncher<String[]> subtitlePicker;
    private boolean userSeeking;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        subtitlePicker = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(), this::onSubtitlePicked);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPlayerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(PlayerViewModel.class);

        setupChapters();
        setupBookmarks();
        setupControls();

        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getChapters().observe(getViewLifecycleOwner(), this::renderChapters);
        viewModel.getBookmarks().observe(getViewLifecycleOwner(), this::renderBookmarks);
        viewModel.getGlobalEnhancements().observe(getViewLifecycleOwner(), this::renderGlobal);
        // 订阅偏好由 ViewModel 在当前订阅变化时自行读取，这里不再反向触发刷新，
        // 避免观察者与刷新之间形成回环。
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            String message = event == null ? null : event.consume();
            if (message != null && binding != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    /** 章节列表。 */
    private void setupChapters() {
        chapterAdapter = new ChapterAdapter(chapter -> viewModel.playChapter(chapter));
        binding.chaptersList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.chaptersList.setAdapter(chapterAdapter);
        binding.chaptersList.setNestedScrollingEnabled(false);
    }

    /** 时间点书签列表与操作。 */
    private void setupBookmarks() {
        bookmarkAdapter = new BookmarkAdapter(new BookmarkAdapter.Listener() {
            @Override
            public void onSelect(Bookmark bookmark) {
                viewModel.seekToBookmark(bookmark);
                dismissBookmarkDialog();
            }

            @Override
            public void onDelete(Bookmark bookmark) {
                viewModel.deleteBookmark(bookmark.getId());
            }
        });
    }

    /** 控件绑定。 */
    private void setupControls() {
        binding.playPauseButton.setOnClickListener(v -> viewModel.togglePlayPause());
        binding.rewindButton.setOnClickListener(v -> viewModel.skipBack(SKIP_STEP_MS));
        binding.forwardButton.setOnClickListener(v -> viewModel.skipForward(SKIP_STEP_MS));
        binding.previousButton.setOnClickListener(v -> viewModel.seekTo(0L));
        binding.nextButton.setOnClickListener(v -> openQueue());
        binding.retryButton.setOnClickListener(v -> viewModel.retry());

        binding.seekSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (fromUser) {
                userSeeking = true;
                viewModel.seekTo((long) (value * 1000L));
            }
        });
        binding.seekSlider.addOnSliderTouchListener(new com.google.android.material.slider.Slider
                .OnSliderTouchListener() {
            @Override
            public void onStartTrackingTouch(
                    com.google.android.material.slider.Slider slider) {
                userSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(
                    com.google.android.material.slider.Slider slider) {
                userSeeking = false;
            }
        });

        binding.speedChip.setOnClickListener(v -> PlayerSettingsDialogs.showSpeed(
                requireContext(), currentSpeed(), speed -> viewModel.setSpeed(speed)));
        binding.sleepTimerChip.setOnClickListener(v -> PlayerSettingsDialogs.showSleepTimer(
                requireContext(), currentSleepTimer(),
                option -> viewModel.setSleepTimer(option)));
        binding.subtitleChip.setOnClickListener(v -> showSubtitleDialog());
        binding.chaptersChip.setOnClickListener(v -> scrollToChapters());
        binding.queueChip.setOnClickListener(v -> openQueue());
        binding.enhancementsChip.setOnClickListener(v -> showEnhancementsDialog());
        binding.feedPreferencesChip.setOnClickListener(v -> showFeedPreferencesDialog());
        binding.bookmarkAddChip.setOnClickListener(v -> showAddBookmarkDialog());
        binding.bookmarkListChip.setOnClickListener(v -> showBookmarkListDialog());
    }

    /** 渲染播放状态。 */
    private void render(PlayerUiState state) {
        if (binding == null || state == null) {
            return;
        }
        binding.title.setText(state.getTitle() == null ? "" : state.getTitle());
        binding.feedTitle.setText(state.getFeedTitle() == null ? "" : state.getFeedTitle());
        binding.emptyText.setVisibility(state.hasContent() ? View.GONE : View.VISIBLE);

        Glide.with(this)
                .load(state.getArtworkUrl())
                .placeholder(R.drawable.ic_cover_placeholder)
                .error(R.drawable.ic_cover_placeholder)
                .into(binding.cover);

        binding.playPauseButton.setImageResource(state.isPlaying()
                ? R.drawable.ic_pause : R.drawable.ic_play);
        binding.downloadState.setText(downloadLabel(state.getDownloadState()));

        long duration = state.getDurationMs();
        binding.durationText.setText(DurationText.formatShort(duration));
        binding.positionText.setText(DurationText.formatShort(state.getPositionMs()));
        binding.seekSlider.setValueTo(SeekSliderValues.valueTo(duration));
        if (!userSeeking) {
            binding.seekSlider.setValue(SeekSliderValues.value(state.getPositionMs(), duration));
        }

        if (state.getError() == null) {
            binding.errorContainer.setVisibility(View.GONE);
        } else {
            binding.errorContainer.setVisibility(View.VISIBLE);
            binding.errorText.setText(state.getError().getMessage());
        }

        String subtitle = state.getSubtitleText();
        if (state.isSubtitlesEnabled() && subtitle != null && !subtitle.isEmpty()) {
            binding.subtitleText.setVisibility(View.VISIBLE);
            binding.subtitleText.setText(subtitle);
        } else {
            binding.subtitleText.setVisibility(View.GONE);
        }

        boolean hasChapters = state.hasChapters();
        binding.chaptersTitle.setVisibility(hasChapters ? View.VISIBLE : View.GONE);
        binding.chaptersList.setVisibility(hasChapters ? View.VISIBLE : View.GONE);
        chapterAdapter.setCurrentIndex(state.getCurrentChapterIndex());

        binding.speedChip.setText(getString(R.string.feature_player_speed)
                + " " + PlaybackSpeed.label(state.getSpeed()));
        binding.sleepTimerChip.setText(sleepTimerChipLabel(state));
        binding.subtitleChip.setText(getString(R.string.feature_player_subtitles)
                + (state.isSubtitlesEnabled() ? " ✓" : ""));
        binding.queueChip.setText(getString(R.string.feature_player_queue)
                + (state.getQueueSize() > 0 ? " (" + state.getQueueSize() + ")" : ""));
        binding.chaptersChip.setVisibility(hasChapters ? View.VISIBLE : View.GONE);
        binding.bookmarkAddChip.setEnabled(state.hasContent());
        binding.bookmarkListChip.setEnabled(state.hasContent());
    }

    /** 渲染当前剧集的书签列表与计数。 */
    private void renderBookmarks(List<Bookmark> values) {
        bookmarks = values == null ? Collections.emptyList() : values;
        if (binding != null) {
            binding.bookmarkListChip.setText(getString(
                    R.string.feature_player_bookmark_count, bookmarks.size()));
        }
        if (bookmarkAdapter != null) {
            bookmarkAdapter.submitList(bookmarks);
        }
        if (bookmarkDialogEmpty != null) {
            bookmarkDialogEmpty.setVisibility(bookmarks.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    /** 添加当前时间点书签。 */
    private void showAddBookmarkDialog() {
        PlayerUiState state = viewModel.getState().getValue();
        if (state == null || !state.hasContent()) {
            return;
        }
        BookmarkDialogs.showAddBookmark(requireContext(), state.getPositionMs(), note -> {
            viewModel.addBookmark(note);
            if (binding != null) {
                Snackbar.make(binding.getRoot(), R.string.feature_player_bookmark_saved,
                        Snackbar.LENGTH_SHORT).show();
            }
        });
    }

    /** 打开当前剧集的书签列表。 */
    private void showBookmarkListDialog() {
        if (bookmarkDialog != null && bookmarkDialog.isShowing()) {
            return;
        }
        DialogBookmarkListBinding dialogBinding = DialogBookmarkListBinding.inflate(
                getLayoutInflater());
        dialogBinding.bookmarkList.setLayoutManager(new LinearLayoutManager(requireContext()));
        dialogBinding.bookmarkList.setAdapter(bookmarkAdapter);
        bookmarkDialogEmpty = dialogBinding.bookmarkEmpty;
        bookmarkDialogEmpty.setVisibility(bookmarks.isEmpty() ? View.VISIBLE : View.GONE);
        bookmarkDialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_player_bookmark_list_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.feature_player_bookmark_close, null)
                .create();
        bookmarkDialog.setOnDismissListener(dialog -> {
            bookmarkDialog = null;
            bookmarkDialogEmpty = null;
        });
        bookmarkDialog.show();
    }

    /** 关闭书签列表对话框。 */
    private void dismissBookmarkDialog() {
        if (bookmarkDialog != null) {
            bookmarkDialog.dismiss();
        }
    }

    /** 渲染章节列表。 */
    private void renderChapters(List<Chapter> chapters) {
        if (binding == null || chapterAdapter == null) {
            return;
        }
        chapterAdapter.submit(chapters);
        boolean hasChapters = chapters != null && !chapters.isEmpty();
        binding.chaptersTitle.setVisibility(hasChapters ? View.VISIBLE : View.GONE);
        binding.chaptersList.setVisibility(hasChapters ? View.VISIBLE : View.GONE);
    }

    /** 全局播放增强变更后刷新对话框入口文案。 */
    private void renderGlobal(PlaybackEnhancements enhancements) {
        if (binding == null) {
            return;
        }
        binding.enhancementsChip.setText(getString(R.string.feature_player_enhancements));
    }

    // ------------------------------------------------------------ 交互

    private float currentSpeed() {
        PlayerUiState state = viewModel == null ? null : viewModel.getState().getValue();
        return state == null ? PlaybackSpeed.DEFAULT : state.getSpeed();
    }

    private SleepTimerOption currentSleepTimer() {
        PlayerUiState state = viewModel == null ? null : viewModel.getState().getValue();
        return state == null ? SleepTimerOption.OFF : state.getSleepTimerOption();
    }

    /** 睡眠定时入口文案：显示剩余时间。 */
    private String sleepTimerChipLabel(PlayerUiState state) {
        String base = getString(R.string.feature_player_sleep_timer);
        SleepTimerOption option = state.getSleepTimerOption();
        if (option == null || option == SleepTimerOption.OFF) {
            return base;
        }
        if (option.isEndOfEpisode()) {
            return base + " " + getString(R.string.feature_player_sleep_timer_end_of_episode);
        }
        return getString(R.string.feature_player_sleep_timer_remaining,
                DurationText.formatShort(state.getSleepTimerRemainingMs()));
    }

    /** 字幕操作对话框。 */
    private void showSubtitleDialog() {
        PlayerUiState state = viewModel.getState().getValue();
        boolean hasSubtitles = state != null && state.hasSubtitles();
        boolean enabled = state != null && state.isSubtitlesEnabled();
        PlayerSettingsDialogs.showSubtitles(requireContext(), hasSubtitles, enabled,
                new PlayerSettingsDialogs.SubtitleCallback() {
                    @Override
                    public void onSubtitlesToggled(boolean value) {
                        viewModel.toggleSubtitles();
                    }

                    @Override
                    public void onPickLocalSubtitle() {
                        pickLocalSubtitle();
                    }
                });
    }

    /** 播放增强对话框。 */
    private void showEnhancementsDialog() {
        PlaybackEnhancements global = viewModel.getGlobalEnhancements().getValue();
        PlaybackPreferences feed = viewModel.getFeedPreferences().getValue();
        PlaybackScene scene = viewModel.getPlaybackScene().getValue();
        PlayerSettingsDialogs.showEnhancements(requireContext(), scene, global, feed,
                new PlayerSettingsDialogs.EnhancementsCallback() {
                    @Override
                    public void onGlobalChanged(PlaybackEnhancements enhancements) {
                        viewModel.updateGlobalEnhancements(enhancements);
                    }

                    @Override
                    public void onFeedChanged(PlaybackPreferences preferences) {
                        viewModel.updateFeedPreferences(preferences);
                    }

                    @Override
                    public void onSceneChanged(PlaybackScene target) {
                        viewModel.setPlaybackScene(target);
                    }
                });
    }

    /** 每订阅覆盖对话框。 */
    private void showFeedPreferencesDialog() {
        PlaybackEnhancements global = viewModel.getGlobalEnhancements().getValue();
        PlaybackPreferences feed = viewModel.getFeedPreferences().getValue();
        PlaybackScene scene = viewModel.getPlaybackScene().getValue();
        PlayerSettingsDialogs.showEnhancements(requireContext(), scene, global, feed,
                new PlayerSettingsDialogs.EnhancementsCallback() {
                    @Override
                    public void onGlobalChanged(PlaybackEnhancements enhancements) {
                        viewModel.updateGlobalEnhancements(enhancements);
                    }

                    @Override
                    public void onFeedChanged(PlaybackPreferences preferences) {
                        viewModel.updateFeedPreferences(preferences);
                    }

                    @Override
                    public void onSceneChanged(PlaybackScene target) {
                        viewModel.setPlaybackScene(target);
                    }
                });
    }

    /** 打开系统文件选择器选择本地字幕。 */
    private void pickLocalSubtitle() {
        try {
            subtitlePicker.launch(SUBTITLE_MIME_TYPES);
        } catch (RuntimeException e) {
            Snackbar.make(binding.getRoot(), R.string.feature_player_subtitles_failed,
                    Snackbar.LENGTH_LONG).show();
        }
    }

    /** 读取用户选择的字幕文件。 */
    private void onSubtitlePicked(Uri uri) {
        if (uri == null || binding == null) {
            return;
        }
        final android.content.Context context = requireContext().getApplicationContext();
        final String type = context.getContentResolver().getType(uri);
        subtitleExecutor.execute(() -> {
            String content = SubtitleFileReader.read(context, uri);
            mainHandler.post(() -> {
                if (binding == null) {
                    return;
                }
                if (content == null) {
                    Snackbar.make(binding.getRoot(), R.string.feature_player_subtitles_failed,
                            Snackbar.LENGTH_LONG).show();
                    return;
                }
                viewModel.applyLocalSubtitle(content, SubtitleFormat.fromType(type));
                Snackbar.make(binding.getRoot(), R.string.feature_player_subtitles_loaded,
                        Snackbar.LENGTH_LONG).show();
            });
        });
    }

    /** 滚动到章节列表。 */
    private void scrollToChapters() {
        if (binding == null) {
            return;
        }
        if (binding.chaptersList.getVisibility() != View.VISIBLE) {
            Snackbar.make(binding.getRoot(), R.string.feature_player_chapters_unavailable,
                    Snackbar.LENGTH_SHORT).show();
            return;
        }
        binding.chaptersTitle.setVisibility(View.VISIBLE);
        binding.chaptersList.smoothScrollToPosition(0);
        binding.chaptersTitle.requestFocus();
    }

    /** 打开队列页。 */
    private void openQueue() {
        AppNavigator navigator = getActivity() instanceof AppNavigator
                ? (AppNavigator) getActivity() : null;
        if (navigator != null) {
            navigator.openQueue();
        }
    }

    /** 下载状态文案。 */
    private String downloadLabel(DownloadState state) {
        if (state == null) {
            return getString(R.string.feature_player_not_downloaded);
        }
        switch (state) {
            case COMPLETED:
                return getString(R.string.feature_player_downloaded);
            case DOWNLOADING:
                return getString(R.string.feature_player_downloading);
            case QUEUED:
                return getString(R.string.feature_player_queued);
            case FAILED:
                return getString(R.string.feature_player_download_failed);
            default:
                return getString(R.string.feature_player_not_downloaded);
        }
    }

    @Override
    public void onDestroyView() {
        dismissBookmarkDialog();
        bookmarkAdapter = null;
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void onDestroy() {
        subtitleExecutor.shutdownNow();
        super.onDestroy();
    }
}
