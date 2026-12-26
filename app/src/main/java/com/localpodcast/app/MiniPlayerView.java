package com.localpodcast.app;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import com.localpodcast.app.databinding.ViewMiniPlayerBinding;
import com.localpodcast.core.common.text.DurationText;
import com.localpodcast.core.model.PlaybackState;

/**
 * 全局迷你播放条。
 *
 * <p>展示当前播放内容的标题、订阅、播放态与进度；
 * 状态由播放核心推送，界面重建后重新绑定即可恢复，不依赖界面临时状态。
 * 没有播放内容时隐藏整条迷你播放条。
 */
public class MiniPlayerView extends LinearLayout {

    /** 迷你播放条交互回调。 */
    public interface Listener {

        /** 播放 / 暂停切换。 */
        void onPlayPauseClicked();

        /** 点击迷你播放条展开播放器页。 */
        void onExpandClicked();
    }

    private final ViewMiniPlayerBinding binding;
    private Listener listener;

    public MiniPlayerView(Context context) {
        this(context, null);
    }

    public MiniPlayerView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        binding = ViewMiniPlayerBinding.inflate(LayoutInflater.from(context), this, true);
        setVisibility(GONE);
        binding.playPauseButton.setOnClickListener(v -> {
            if (listener != null) {
                listener.onPlayPauseClicked();
            }
        });
        binding.getRoot().setOnClickListener(v -> {
            if (listener != null) {
                listener.onExpandClicked();
            }
        });
    }

    /** 设置交互回调。 */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * 渲染播放状态。
     *
     * @param state 播放状态；为 null 或没有内容时隐藏迷你播放条
     */
    public void render(PlaybackState state) {
        if (state == null || !state.hasContent()) {
            setVisibility(GONE);
            return;
        }
        setVisibility(VISIBLE);
        binding.title.setText(state.getTitle() == null ? "" : state.getTitle());
        binding.playPauseButton.setImageResource(state.isPlaying()
                ? R.drawable.ic_pause : R.drawable.ic_play);

        String feed = state.getFeedTitle() == null ? "" : state.getFeedTitle();
        String position = DurationText.formatShort(state.getPositionMs());
        String duration = DurationText.formatShort(state.getDurationMs());
        binding.subtitle.setText(feed.isEmpty()
                ? position + " / " + duration
                : feed + " · " + position + " / " + duration);

        int percent = 0;
        if (state.getDurationMs() > 0L) {
            percent = (int) Math.min(100L,
                    state.getPositionMs() * 100L / state.getDurationMs());
        }
        binding.progress.setProgress(percent);
    }

    /** 当前是否可见。 */
    public boolean isShowing() {
        return getVisibility() == VISIBLE;
    }

    @Override
    public void setOnClickListener(@Nullable OnClickListener l) {
        super.setOnClickListener(l);
    }

    /** 供测试与宿主读取内部视图。 */
    View rootView() {
        return binding.getRoot();
    }
}
