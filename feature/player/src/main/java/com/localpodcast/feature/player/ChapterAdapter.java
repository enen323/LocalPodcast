package com.localpodcast.feature.player;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.localpodcast.core.common.text.DurationText;
import com.localpodcast.core.model.Chapter;
import com.localpodcast.feature.player.databinding.ItemChapterBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * 章节列表适配器：展示章节标题与起始时间，并高亮当前播放所在章节。
 */
public class ChapterAdapter extends RecyclerView.Adapter<ChapterAdapter.ChapterViewHolder> {

    /** 章节点击回调。 */
    public interface Listener {

        /** 点击章节，跳转到该章节起点。 */
        void onChapterClicked(Chapter chapter);
    }

    private final List<Chapter> chapters = new ArrayList<>();
    private final Listener listener;
    private int currentIndex = -1;

    public ChapterAdapter(Listener listener) {
        this.listener = listener;
    }

    /** 更新章节列表。 */
    public void submit(List<Chapter> newChapters) {
        chapters.clear();
        if (newChapters != null) {
            chapters.addAll(newChapters);
        }
        notifyDataSetChanged();
    }

    /** 更新当前章节高亮位置。 */
    public void setCurrentIndex(int index) {
        if (index == currentIndex) {
            return;
        }
        int previous = currentIndex;
        currentIndex = index;
        if (previous >= 0 && previous < chapters.size()) {
            notifyItemChanged(previous);
        }
        if (currentIndex >= 0 && currentIndex < chapters.size()) {
            notifyItemChanged(currentIndex);
        }
    }

    @NonNull
    @Override
    public ChapterViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        return new ChapterViewHolder(ItemChapterBinding.inflate(inflater, parent, false),
                listener, chapters);
    }

    @Override
    public void onBindViewHolder(@NonNull ChapterViewHolder holder, int position) {
        holder.bind(chapters.get(position), position == currentIndex);
    }

    @Override
    public int getItemCount() {
        return chapters.size();
    }

    /** 章节条目视图。 */
    static class ChapterViewHolder extends RecyclerView.ViewHolder {

        private final ItemChapterBinding binding;
        private final Listener listener;
        private final List<Chapter> chapters;

        ChapterViewHolder(ItemChapterBinding binding, Listener listener, List<Chapter> chapters) {
            super(binding.getRoot());
            this.binding = binding;
            this.listener = listener;
            this.chapters = chapters;
            binding.getRoot().setOnClickListener(view -> {
                int position = getBindingAdapterPosition();
                if (position == RecyclerView.NO_POSITION || listener == null) {
                    return;
                }
                Chapter chapter = chapters.get(position);
                if (chapter != null) {
                    listener.onChapterClicked(chapter);
                }
            });
        }

        void bind(Chapter chapter, boolean active) {
            binding.chapterTitle.setText(chapter.getTitle());
            binding.chapterStart.setText(DurationText.formatShort(chapter.getStartMs()));
            binding.getRoot().setSelected(active);
        }
    }
}
