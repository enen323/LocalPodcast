package com.localpodcast.feature.subscriptions;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.localpodcast.feature.subscriptions.databinding.ItemSubscriptionBinding;

import java.text.DateFormat;
import java.util.Date;

/**
 * 订阅列表适配器：订阅标题、封面、未听数量、最近更新与失败提示。
 */
public class SubscriptionAdapter extends ListAdapter<SubscriptionItemUi, SubscriptionAdapter.FeedViewHolder> {

    /** 列表交互回调。 */
    public interface Listener {

        /** 点击订阅，进入节目详情。 */
        void onFeedClicked(SubscriptionItemUi item);

        /** 刷新单个订阅。 */
        void onRefreshClicked(SubscriptionItemUi item);

        /** 管理订阅源。 */
        void onManageSourcesClicked(SubscriptionItemUi item);

        /** 取消订阅。 */
        void onRemoveClicked(SubscriptionItemUi item);
    }

    private final Listener listener;

    public SubscriptionAdapter(Listener listener) {
        super(new DiffUtil.ItemCallback<SubscriptionItemUi>() {
            @Override
            public boolean areItemsTheSame(@NonNull SubscriptionItemUi oldItem,
                                           @NonNull SubscriptionItemUi newItem) {
                return oldItem.getFeedId() == newItem.getFeedId();
            }

            @Override
            public boolean areContentsTheSame(@NonNull SubscriptionItemUi oldItem,
                                              @NonNull SubscriptionItemUi newItem) {
                return oldItem.getUnreadCount() == newItem.getUnreadCount()
                        && oldItem.getTitle().equals(newItem.getTitle())
                        && equalsOrNull(oldItem.getImageUrl(), newItem.getImageUrl())
                        && equalsOrNull(oldItem.getLatestEpisodeAt(), newItem.getLatestEpisodeAt())
                        && equalsOrNull(oldItem.getLastError(), newItem.getLastError())
                        && equalsOrNull(oldItem.getLastErrorType(), newItem.getLastErrorType())
                        && oldItem.getConsecutiveFailures() == newItem.getConsecutiveFailures()
                        && equalsOrNull(oldItem.getLastSuccessAt(), newItem.getLastSuccessAt());
            }
        });
        this.listener = listener;
    }

    private static boolean equalsOrNull(Object left, Object right) {
        return left == null ? right == null : left.equals(right);
    }

    @NonNull
    @Override
    public FeedViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemSubscriptionBinding binding = ItemSubscriptionBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new FeedViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull FeedViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    /** 订阅条目视图。 */
    class FeedViewHolder extends RecyclerView.ViewHolder {

        private final ItemSubscriptionBinding binding;

        FeedViewHolder(ItemSubscriptionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(SubscriptionItemUi item) {
            binding.title.setText(item.getTitle());
            binding.unread.setText(item.getUnreadCount() > 0
                    ? item.getUnreadCount() + " 集未听"
                    : binding.getRoot().getContext().getString(R.string.feature_subscriptions_all_caught_up));
            binding.updated.setText(formatUpdated(item));
            if (item.getConsecutiveFailures() > 0 || item.getLastError() != null
                    && !item.getLastError().isEmpty()) {
                binding.healthText.setVisibility(View.VISIBLE);
                String label = item.getHealthLabel();
                String category = categoryLabel(item.getLastErrorType());
                binding.healthText.setText(category.isEmpty() ? label : label + " · " + category);
            } else {
                binding.healthText.setVisibility(View.GONE);
            }
            if (item.getLastError() == null || item.getLastError().isEmpty()) {
                binding.errorText.setVisibility(View.GONE);
            } else {
                binding.errorText.setVisibility(View.VISIBLE);
                binding.errorText.setText(item.getLastError());
            }
            Glide.with(binding.cover)
                    .load(item.getImageUrl())
                    .placeholder(R.drawable.ic_feed_placeholder)
                    .error(R.drawable.ic_feed_placeholder)
                    .into(binding.cover);
            binding.refreshButton.setOnClickListener(view -> listener.onRefreshClicked(item));
            binding.sourcesButton.setOnClickListener(view -> listener.onManageSourcesClicked(item));
            binding.removeButton.setOnClickListener(view -> listener.onRemoveClicked(item));
            binding.getRoot().setOnClickListener(view -> listener.onFeedClicked(item));
        }

        private String categoryLabel(String errorType) {
            if (errorType == null || errorType.isEmpty()) {
                return "";
            }
            try {
                return com.localpodcast.core.model.FeedHealth.label(
                        com.localpodcast.core.model.FeedHealth.ErrorCategory.valueOf(errorType));
            } catch (IllegalArgumentException e) {
                return "";
            }
        }

        private String formatUpdated(SubscriptionItemUi item) {
            Long time = item.getLatestEpisodeAt() != null
                    ? item.getLatestEpisodeAt() : item.getLastSuccessAt();
            if (time == null || time <= 0L) {
                return binding.getRoot().getContext()
                        .getString(R.string.feature_subscriptions_never_updated);
            }
            DateFormat format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
            return binding.getRoot().getContext().getString(R.string.feature_subscriptions_updated_at,
                    format.format(new Date(time)));
        }
    }

    /** 未听数量文案。 */
    static String unreadLabel(TextView view, int count) {
        return count + " 集未听";
    }
}
