package com.localpodcast.feature.player;

import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.common.text.DurationText;
import com.localpodcast.core.model.Chapter;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.core.model.PlaybackSpeed;
import com.localpodcast.core.model.SleepTimerOption;
import com.localpodcast.core.parser.subtitle.SubtitleFormat;
import com.localpodcast.feature.player.databinding.FragmentPlayerBinding;

import dagger.hilt.android.AndroidEntryPoint;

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
        setupControls();

        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getChapters().observe(getViewLifecycleOwner(), this::renderChapters);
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
        binding.bookmarkChip.setOnClickListener(v -> showAddBookmarkDialog());
        binding.clipChip.setOnClickListener(v -> showAddClipDialog());
        binding.notesChip.setOnClickListener(v -> openNotesPage());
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

    /** 在当前播放位置添加书签。 */
    private void showAddBookmarkDialog() {
        PlayerUiState state = viewModel.getState().getValue();
        if (state == null || !state.hasContent()) {
            return;
        }
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int padding = dp(20);
        container.setPadding(padding, padding / 2, padding, 0);
        EditText titleInput = new EditText(requireContext());
        titleInput.setHint(R.string.feature_player_bookmark_title);
        EditText noteInput = new EditText(requireContext());
        noteInput.setHint(R.string.feature_player_bookmark_note);
        container.addView(titleInput);
        container.addView(noteInput);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_player_add_bookmark)
                .setView(container)
                .setNegativeButton(R.string.feature_player_cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) ->
                        viewModel.addBookmark(titleInput.getText().toString(),
                                noteInput.getText().toString()))
                .show();
    }

    /** 添加精彩片段剪藏：默认从当前位置开始，30 秒后结束，可修改。 */
    private void showAddClipDialog() {
        PlayerUiState state = viewModel.getState().getValue();
        if (state == null || !state.hasContent()) {
            return;
        }
        long positionMs = Math.max(0L, state.getPositionMs());
        long startSeconds = positionMs / 1000L;
        long endSeconds = startSeconds + 30L;
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int padding = dp(20);
        container.setPadding(padding, padding / 2, padding, 0);
        EditText startInput = new EditText(requireContext());
        startInput.setHint(R.string.feature_player_clip_start);
        startInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        startInput.setText(String.valueOf(startSeconds));
        EditText endInput = new EditText(requireContext());
        endInput.setHint(R.string.feature_player_clip_end);
        endInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        endInput.setText(String.valueOf(endSeconds));
        EditText titleInput = new EditText(requireContext());
        titleInput.setHint(R.string.feature_player_clip_title);
        EditText noteInput = new EditText(requireContext());
        noteInput.setHint(R.string.feature_player_clip_note);
        container.addView(startInput);
        container.addView(endInput);
        container.addView(titleInput);
        container.addView(noteInput);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_player_add_clip)
                .setView(container)
                .setNegativeButton(R.string.feature_player_cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    long start = parseSeconds(startInput.getText().toString()) * 1000L;
                    long end = parseSeconds(endInput.getText().toString()) * 1000L;
                    viewModel.addClip(start, end, titleInput.getText().toString(),
                            noteInput.getText().toString());
                })
                .show();
    }

    /** 打开当前剧集的笔记与书签页。 */
    private void openNotesPage() {
        PlayerUiState state = viewModel.getState().getValue();
        long episodeId = state == null ? 0L : state.getEpisodeId();
        AppNavigator navigator = getActivity() instanceof AppNavigator
                ? (AppNavigator) getActivity() : null;
        if (navigator != null && episodeId > 0L) {
            navigator.openEpisodeNotes(episodeId);
        }
    }

    private static long parseSeconds(String text) {
        if (text == null) {
            return 0L;
        }
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private int dp(int value) {
        return Math.round(value * requireContext().getResources().getDisplayMetrics().density);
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
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void onDestroy() {
        subtitleExecutor.shutdownNow();
        super.onDestroy();
    }
}
