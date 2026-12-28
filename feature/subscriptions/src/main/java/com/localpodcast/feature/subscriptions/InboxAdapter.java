package com.localpodcast.feature.subscriptions;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.localpodcast.core.common.text.DurationText;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.InboxItem;
import com.localpodcast.feature.subscriptions.databinding.ItemInboxBinding;

import java.text.DateFormat;
import java.util.Date;

/**
 * 收件箱列表适配器：封面、订阅名、剧集标题、发布时间、时长与未听/下载状态标签。
 */
public class InboxAdapter extends ListAdapter<InboxItem, InboxAdapter.InboxViewHolder> {

    /** 列表交互回调。 */
    public interface Listener {

        /** 点击条目进入详情。 */
        void onItemClicked(InboxItem item);

        /** 立即播放。 */
        void onPlayClicked(InboxItem item);

        /** 标记已读。 */
        void onArchiveClicked(InboxItem item);
    }

    private final Listener listener;

    public InboxAdapter(Listener listener) {
        super(new DiffUtil.ItemCallback<InboxItem>() {
            @Override
            public boolean areItemsTheSame(@NonNull InboxItem oldItem, @NonNull InboxItem newItem) {
                return oldItem.getEpisodeId() == newItem.getEpisodeId();
            }

            @Override
            public boolean areContentsTheSame(@NonNull InboxItem oldItem, @NonNull InboxItem newItem) {
                return oldItem.getArchivedAt() == null && newItem.getArchivedAt() == null
                        && oldItem.isCompleted() == newItem.isCompleted()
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
    public InboxViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new InboxViewHolder(ItemInboxBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false), listener);
    }

    @Override
    public void onBindViewHolder(@NonNull InboxViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    /** 收件箱条目视图。 */
    static class InboxViewHolder extends RecyclerView.ViewHolder {

        private final ItemInboxBinding binding;
        private final Listener listener;

        InboxViewHolder(ItemInboxBinding binding, Listener listener) {
            super(binding.getRoot());
            this.binding = binding;
            this.listener = listener;
        }

        void bind(InboxItem item) {
            binding.title.setText(item.getEpisode().title == null ? "" : item.getEpisode().title);
            binding.feedTitle.setText(item.getFeedTitle() == null ? "" : item.getFeedTitle());
            Long published = item.getEpisode().publishedAt;
            binding.date.setText(published == null || published <= 0L ? ""
                    : DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(published)));
            binding.duration.setText(DurationText.formatShort(item.getEpisode().durationMs));
            binding.status.setText(statusText(item));
            Glide.with(binding.cover)
                    .load(item.getFeedImageUrl())
                    .placeholder(R.drawable.ic_feed_placeholder)
                    .error(R.drawable.ic_feed_placeholder)
                    .into(binding.cover);
            binding.archive.setOnClickListener(view -> listener.onArchiveClicked(item));
            binding.play.setOnClickListener(view -> listener.onPlayClicked(item));
            binding.getRoot().setOnClickListener(view -> listener.onItemClicked(item));
        }

        private String statusText(InboxItem item) {
            String unplayed = binding.getRoot().getContext().getString(
                    item.isUnplayed()
                            ? R.string.feature_inbox_unplayed : R.string.feature_inbox_played);
            String download = downloadLabel(item.getDownloadState());
            return download.isEmpty() ? unplayed : unplayed + " · " + download;
        }

        private String downloadLabel(DownloadState state) {
            if (state == null) {
                return "";
            }
            switch (state) {
                case COMPLETED:
                    return binding.getRoot().getContext().getString(R.string.feature_inbox_downloaded);
                case DOWNLOADING:
                    return binding.getRoot().getContext().getString(R.string.feature_inbox_downloading);
                case QUEUED:
                    return binding.getRoot().getContext().getString(R.string.feature_inbox_queued);
                case FAILED:
                    return binding.getRoot().getContext().getString(R.string.feature_inbox_download_failed);
                default:
                    return "";
            }
        }
    }
}
