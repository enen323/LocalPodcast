package com.localpodcast.feature.player;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.localpodcast.core.common.text.DurationText;
import com.localpodcast.core.model.QueueEntry;
import com.localpodcast.feature.player.databinding.ItemQueueBinding;

/**
 * 队列列表适配器：展示队列项、高亮当前播放项，并提供拖动与移除入口。
 */
public class QueueAdapter extends ListAdapter<QueueEntry, QueueAdapter.QueueViewHolder> {

    /** 队列交互回调。 */
    public interface Listener {

        /** 点击队列项，播放该剧集。 */
        void onItemClicked(QueueEntry entry);

        /** 移除队列项。 */
        void onRemoveClicked(QueueEntry entry);

        /** 开始拖动排序。 */
        void onStartDrag(RecyclerView.ViewHolder holder);
    }

    private final Listener listener;
    private long currentEpisodeId;

    public QueueAdapter(Listener listener) {
        super(new DiffUtil.ItemCallback<QueueEntry>() {
            @Override
            public boolean areItemsTheSame(@NonNull QueueEntry oldItem, @NonNull QueueEntry newItem) {
                return oldItem.getEpisodeId() == newItem.getEpisodeId();
            }

            @Override
            public boolean areContentsTheSame(@NonNull QueueEntry oldItem,
                                              @NonNull QueueEntry newItem) {
                return oldItem.getPosition() == newItem.getPosition()
                        && oldItem.getEpisodeId() == newItem.getEpisodeId()
                        && sameText(oldItem.getTitle(), newItem.getTitle());
            }
        });
        this.listener = listener;
    }

    private static boolean sameText(String left, String right) {
        return left == null ? right == null : left.equals(right);
    }

    /** 更新当前播放项，用于高亮。 */
    public void setCurrentEpisodeId(long episodeId) {
        if (episodeId == currentEpisodeId) {
            return;
        }
        currentEpisodeId = episodeId;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public QueueViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        return new QueueViewHolder(ItemQueueBinding.inflate(inflater, parent, false), listener);
    }

    @Override
    public void onBindViewHolder(@NonNull QueueViewHolder holder, int position) {
        holder.bind(getItem(position), getItem(position).getEpisodeId() == currentEpisodeId);
    }

    /** 队列条目视图。 */
    static class QueueViewHolder extends RecyclerView.ViewHolder {

        private final ItemQueueBinding binding;

        QueueViewHolder(ItemQueueBinding binding, Listener listener) {
            super(binding.getRoot());
            this.binding = binding;
            binding.getRoot().setOnClickListener(view -> {
                int position = getBindingAdapterPosition();
                if (position == RecyclerView.NO_POSITION || listener == null) {
                    return;
                }
                QueueEntry entry = getItemAt(position);
                if (entry != null) {
                    listener.onItemClicked(entry);
                }
            });
            binding.remove.setOnClickListener(view -> {
                int position = getBindingAdapterPosition();
                if (position == RecyclerView.NO_POSITION || listener == null) {
                    return;
                }
                QueueEntry entry = getItemAt(position);
                if (entry != null) {
                    listener.onRemoveClicked(entry);
                }
            });
            binding.dragHandle.setOnTouchListener((view, event) -> {
                if (event.getActionMasked() == android.view.MotionEvent.ACTION_DOWN
                        && listener != null) {
                    listener.onStartDrag(this);
                }
                return false;
            });
        }

        private QueueEntry getItemAt(int position) {
            RecyclerView.Adapter<?> adapter = getBindingAdapter();
            if (!(adapter instanceof QueueAdapter)) {
                return null;
            }
            return ((QueueAdapter) adapter).getItem(position);
        }

        void bind(QueueEntry entry, boolean active) {
            binding.title.setText(entry.getTitle());
            if (entry.getFeedTitle() == null || entry.getFeedTitle().isEmpty()) {
                binding.feedTitle.setVisibility(View.GONE);
            } else {
                binding.feedTitle.setVisibility(View.VISIBLE);
                binding.feedTitle.setText(entry.getFeedTitle());
            }
            binding.duration.setText(DurationText.formatShort(entry.getDurationMs()));
            binding.getRoot().setSelected(active);
            binding.currentBadge.setVisibility(active ? View.VISIBLE : View.GONE);
        }
    }
}
