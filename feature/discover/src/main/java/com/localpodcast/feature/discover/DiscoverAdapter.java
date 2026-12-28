package com.localpodcast.feature.discover;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.localpodcast.core.model.DiscoverItem;
import com.localpodcast.feature.discover.databinding.ItemDiscoverBinding;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 播客发现卡片列表适配器。
 */
public final class DiscoverAdapter extends RecyclerView.Adapter<DiscoverAdapter.ViewHolder> {

    /** 订阅按钮点击回调。 */
    public interface Listener {
        void onSubscribeClicked(DiscoverItem item);
    }

    private final Listener listener;
    private final List<DiscoverItem> items = new ArrayList<>();
    private Set<String> subscribedFeedUrls = Collections.emptySet();

    public DiscoverAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<DiscoverItem> source, Set<String> subscribed) {
        items.clear();
        if (source != null) {
            items.addAll(source);
        }
        subscribedFeedUrls = subscribed == null
                ? Collections.emptySet() : new HashSet<>(subscribed);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemDiscoverBinding binding = ItemDiscoverBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position), subscribedFeedUrls, listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemDiscoverBinding binding;

        ViewHolder(ItemDiscoverBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(DiscoverItem item, Set<String> subscribedUrls, Listener listener) {
            binding.title.setText(item.getTitle());
            if (item.getAuthor().isEmpty()) {
                binding.author.setVisibility(View.GONE);
            } else {
                binding.author.setVisibility(View.VISIBLE);
                binding.author.setText(item.getAuthor());
            }
            String meta = buildMeta(item);
            if (meta.isEmpty()) {
                binding.meta.setVisibility(View.GONE);
            } else {
                binding.meta.setVisibility(View.VISIBLE);
                binding.meta.setText(meta);
            }
            if (item.getDescription().isEmpty()) {
                binding.description.setVisibility(View.GONE);
            } else {
                binding.description.setVisibility(View.VISIBLE);
                binding.description.setText(item.getDescription());
            }
            if (item.getImageUrl().isEmpty()) {
                binding.cover.setImageResource(R.drawable.ic_discover_placeholder);
            } else {
                Glide.with(binding.cover)
                        .load(item.getImageUrl())
                        .placeholder(R.drawable.ic_discover_placeholder)
                        .error(R.drawable.ic_discover_placeholder)
                        .into(binding.cover);
            }
            boolean subscribed = item.hasFeedUrl()
                    && subscribedUrls.contains(item.getFeedUrl().trim());
            binding.subscribe.setText(subscribed
                    ? R.string.feature_discover_subscribed
                    : R.string.feature_discover_subscribe);
            binding.subscribe.setEnabled(!subscribed);
            binding.subscribe.setOnClickListener(v -> {
                if (!subscribed) {
                    listener.onSubscribeClicked(item);
                }
            });
        }

        private String buildMeta(DiscoverItem item) {
            List<String> parts = new ArrayList<>();
            if (item.getRank() > 0) {
                parts.add(binding.getRoot().getContext().getString(
                        R.string.feature_discover_meta_rank, item.getRank()));
            }
            if (!item.getCategory().isEmpty()) {
                parts.add(item.getCategory());
            }
            if (item.getEpisodeCount() > 0) {
                parts.add(binding.getRoot().getContext().getString(
                        R.string.feature_discover_meta_episodes, item.getEpisodeCount()));
            }
            if (parts.isEmpty()) {
                return "";
            }
            String separator = binding.getRoot().getContext()
                    .getString(R.string.feature_discover_meta_separator);
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) {
                    builder.append(separator);
                }
                builder.append(parts.get(i));
            }
            return builder.toString();
        }
    }
}
