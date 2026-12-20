package com.localpodcast.feature.episodes;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.localpodcast.core.common.text.DurationText;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.feature.episodes.databinding.ItemEpisodeBinding;

import java.text.DateFormat;
import java.util.Date;

/**
 * 剧集列表适配器：标题、发布日期、时长、收听进度、下载状态与视频标识。
 */
public class EpisodeAdapter extends ListAdapter<EpisodeItem, EpisodeAdapter.EpisodeViewHolder> {

    /** 列表交互回调。 */
    public interface Listener {

        /** 点击剧集，进入详情。 */
        void onEpisodeClicked(EpisodeItem item);

        /** 收藏 / 取消收藏。 */
        void onFavoriteToggled(EpisodeItem item);

        /** 立即播放该剧集。 */
        void onPlayClicked(EpisodeItem item);

        /** 下载操作：按当前状态执行下载、暂停、继续、取消、重试或删除。 */
        void onDownloadClicked(EpisodeItem item);
    }

    private final Listener listener;

    public EpisodeAdapter(Listener listener) {
        super(new DiffUtil.ItemCallback<EpisodeItem>() {
            @Override
            public boolean areItemsTheSame(@NonNull EpisodeItem oldItem, @NonNull EpisodeItem newItem) {
                return oldItem.getEpisodeId() == newItem.getEpisodeId();
            }

            @Override
            public boolean areContentsTheSame(@NonNull EpisodeItem oldItem,
                                              @NonNull EpisodeItem newItem) {
                return oldItem.getProgressPercent() == newItem.getProgressPercent()
                        && oldItem.isFavorite() == newItem.isFavorite()
                        && oldItem.isDownloaded() == newItem.isDownloaded()
                        && oldItem.getDownloadState() == newItem.getDownloadState()
                        && sameText(oldItem.getEpisode().title, newItem.getEpisode().title)
                        && sameText(oldItem.getFeedTitle(), newItem.getFeedTitle());
            }
        });
        this.listener = listener;
    }

    private static boolean sameText(String left, String right) {
        return left == null ? right == null : left.equals(right);
    }

    @NonNull
    @Override
    public EpisodeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        return new EpisodeViewHolder(ItemEpisodeBinding.inflate(inflater, parent, false), listener);
    }

    @Override
    public void onBindViewHolder(@NonNull EpisodeViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    /** 剧集条目视图。 */
    static class EpisodeViewHolder extends RecyclerView.ViewHolder {

        private final ItemEpisodeBinding binding;
        private final Listener listener;

        EpisodeViewHolder(ItemEpisodeBinding binding, Listener listener) {
            super(binding.getRoot());
            this.binding = binding;
            this.listener = listener;
        }

        void bind(EpisodeItem item) {
            binding.title.setText(item.getEpisode().title == null ? "" : item.getEpisode().title);
            if (item.getFeedTitle() == null || item.getFeedTitle().isEmpty()) {
                binding.feedTitle.setVisibility(View.GONE);
            } else {
                binding.feedTitle.setVisibility(View.VISIBLE);
                binding.feedTitle.setText(item.getFeedTitle());
            }
            binding.date.setText(formatDate(item));
            binding.duration.setText(DurationText.formatShort(item.getEpisode().durationMs));
            binding.progress.setProgress(item.getProgressPercent());
            binding.progressText.setText(binding.getRoot().getContext().getString(
                    R.string.feature_episodes_progress, item.getProgressPercent()));
            binding.videoBadge.setVisibility(item.isVideo() ? View.VISIBLE : View.GONE);
            binding.downloadState.setText(downloadLabel(item));
            binding.favorite.setImageResource(item.isFavorite()
                    ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
            binding.favorite.setOnClickListener(view -> listener.onFavoriteToggled(item));
            binding.play.setOnClickListener(view -> listener.onPlayClicked(item));
            binding.download.setImageResource(item.isDownloaded()
                    ? R.drawable.ic_download_done : R.drawable.ic_download);
            binding.download.setOnClickListener(view -> listener.onDownloadClicked(item));
            binding.getRoot().setOnClickListener(view -> listener.onEpisodeClicked(item));
        }

        private String formatDate(EpisodeItem item) {
            Long published = item.getEpisode().publishedAt;
            if (published == null || published <= 0L) {
                return "";
            }
            DateFormat format = DateFormat.getDateInstance(DateFormat.MEDIUM);
            return format.format(new Date(published));
        }

        private String downloadLabel(EpisodeItem item) {
            if (item.isDownloaded()) {
                return binding.getRoot().getContext().getString(R.string.feature_episodes_downloaded);
            }
            DownloadState state = item.getDownloadState();
            if (state == null) {
                return "";
            }
            switch (state) {
                case DOWNLOADING:
                    return binding.getRoot().getContext().getString(R.string.feature_episodes_downloading);
                case QUEUED:
                    return binding.getRoot().getContext().getString(R.string.feature_episodes_queued);
                case PAUSED:
                    return binding.getRoot().getContext().getString(R.string.feature_episodes_paused);
                case FAILED:
                    return binding.getRoot().getContext().getString(R.string.feature_episodes_download_failed);
                default:
                    return "";
            }
        }
    }

}
