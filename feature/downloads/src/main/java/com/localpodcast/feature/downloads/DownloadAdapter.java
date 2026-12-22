package com.localpodcast.feature.downloads;

import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.DownloadTaskItem;
import com.localpodcast.feature.downloads.databinding.ItemDownloadBinding;

/**
 * 下载任务列表适配器：展示状态、进度、大小与可用操作。
 */
public class DownloadAdapter extends ListAdapter<DownloadTaskItem, DownloadAdapter.DownloadViewHolder> {

    /** 列表交互回调。 */
    public interface Listener {

        /** 暂停下载。 */
        void onPauseClicked(DownloadTaskItem item);

        /** 继续下载。 */
        void onResumeClicked(DownloadTaskItem item);

        /** 取消下载。 */
        void onCancelClicked(DownloadTaskItem item);

        /** 重新下载。 */
        void onRetryClicked(DownloadTaskItem item);

        /** 删除下载。 */
        void onDeleteClicked(DownloadTaskItem item);
    }

    private final Listener listener;

    public DownloadAdapter(Listener listener) {
        super(new DiffUtil.ItemCallback<DownloadTaskItem>() {
            @Override
            public boolean areItemsTheSame(@NonNull DownloadTaskItem oldItem,
                                           @NonNull DownloadTaskItem newItem) {
                return oldItem.getEpisodeId() == newItem.getEpisodeId();
            }

            @Override
            public boolean areContentsTheSame(@NonNull DownloadTaskItem oldItem,
                                              @NonNull DownloadTaskItem newItem) {
                return oldItem.getState() == newItem.getState()
                        && oldItem.getBytesDownloaded() == newItem.getBytesDownloaded()
                        && oldItem.getTotalBytes() == newItem.getTotalBytes()
                        && oldItem.getAttemptCount() == newItem.getAttemptCount()
                        && sameText(oldItem.getErrorMessage(), newItem.getErrorMessage());
            }
        });
        this.listener = listener;
    }

    private static boolean sameText(String left, String right) {
        return left == null ? right == null : left.equals(right);
    }

    @NonNull
    @Override
    public DownloadViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        return new DownloadViewHolder(ItemDownloadBinding.inflate(inflater, parent, false), listener);
    }

    @Override
    public void onBindViewHolder(@NonNull DownloadViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    /** 下载任务条目视图。 */
    static class DownloadViewHolder extends RecyclerView.ViewHolder {

        private final ItemDownloadBinding binding;
        private final Listener listener;

        DownloadViewHolder(ItemDownloadBinding binding, Listener listener) {
            super(binding.getRoot());
            this.binding = binding;
            this.listener = listener;
        }

        void bind(DownloadTaskItem item) {
            android.content.Context context = binding.getRoot().getContext();
            binding.title.setText(item.getEpisodeTitle() == null ? "" : item.getEpisodeTitle());
            if (item.getFeedTitle() == null || item.getFeedTitle().isEmpty()) {
                binding.feedTitle.setVisibility(View.GONE);
            } else {
                binding.feedTitle.setVisibility(View.VISIBLE);
                binding.feedTitle.setText(item.getFeedTitle());
            }
            binding.stateText.setText(stateLabel(item));
            binding.progress.setProgress(item.getProgressPercent());
            binding.sizeText.setText(sizeLabel(context, item));

            binding.pause.setVisibility(
                    item.getState() == DownloadState.DOWNLOADING ? View.VISIBLE : View.GONE);
            binding.resume.setVisibility(
                    item.getState() == DownloadState.PAUSED ? View.VISIBLE : View.GONE);
            binding.retry.setVisibility(
                    item.getState() == DownloadState.FAILED ? View.VISIBLE : View.GONE);
            binding.cancel.setVisibility(
                    item.getState() == DownloadState.QUEUED || item.getState() == DownloadState.PAUSED
                            ? View.VISIBLE : View.GONE);
            binding.delete.setVisibility(
                    item.getState() == DownloadState.COMPLETED ? View.VISIBLE : View.GONE);

            binding.pause.setOnClickListener(view -> listener.onPauseClicked(item));
            binding.resume.setOnClickListener(view -> listener.onResumeClicked(item));
            binding.cancel.setOnClickListener(view -> listener.onCancelClicked(item));
            binding.retry.setOnClickListener(view -> listener.onRetryClicked(item));
            binding.delete.setOnClickListener(view -> listener.onDeleteClicked(item));
        }

        /** 状态文案。 */
        private String stateLabel(DownloadTaskItem item) {
            android.content.Context context = binding.getRoot().getContext();
            String error = item.getErrorMessage();
            switch (item.getState()) {
                case QUEUED:
                    // 排队中的任务可能因为网络条件不满足而等待：把原因一并显示，
                    // 避免任务停在排队中时界面看不出所以然。
                    return error == null || error.isEmpty()
                            ? context.getString(R.string.feature_downloads_state_queued)
                            : context.getString(R.string.feature_downloads_state_queued_reason, error);
                case DOWNLOADING:
                    return context.getString(R.string.feature_downloads_state_downloading);
                case PAUSED:
                    return context.getString(R.string.feature_downloads_state_paused);
                case FAILED:
                    return error == null || error.isEmpty()
                            ? context.getString(R.string.feature_downloads_state_failed)
                            : context.getString(R.string.feature_downloads_state_failed_reason, error);
                case COMPLETED:
                default:
                    return context.getString(R.string.feature_downloads_state_completed);
            }
        }

        /** 大小文案：已下载 / 总量。 */
        private String sizeLabel(android.content.Context context, DownloadTaskItem item) {
            String downloaded = Formatter.formatFileSize(context, item.getBytesDownloaded());
            if (item.getTotalBytes() <= 0L) {
                return downloaded;
            }
            String total = Formatter.formatFileSize(context, item.getTotalBytes());
            return context.getString(R.string.feature_downloads_size_format, downloaded, total);
        }
    }
}
