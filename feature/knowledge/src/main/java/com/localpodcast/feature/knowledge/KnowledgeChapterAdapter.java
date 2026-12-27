package com.localpodcast.feature.knowledge;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.localpodcast.core.common.text.DurationText;
import com.localpodcast.core.model.knowledge.KnowledgeChapter;
import com.localpodcast.feature.knowledge.databinding.ItemKnowledgeChapterBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * 自动章节列表适配器：点击章节跳转到对应播放位置。
 */
public final class KnowledgeChapterAdapter
        extends RecyclerView.Adapter<KnowledgeChapterAdapter.ChapterViewHolder> {

    /** 章节点击回调。 */
    public interface Listener {
        void onChapterClicked(KnowledgeChapter chapter);
    }

    private final List<KnowledgeChapter> chapters = new ArrayList<>();
    private final Listener listener;

    public KnowledgeChapterAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<KnowledgeChapter> values) {
        chapters.clear();
        if (values != null) {
            chapters.addAll(values);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ChapterViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        return new ChapterViewHolder(
                ItemKnowledgeChapterBinding.inflate(inflater, parent, false), listener, chapters);
    }

    @Override
    public void onBindViewHolder(@NonNull ChapterViewHolder holder, int position) {
        holder.bind(chapters.get(position), position + 1);
    }

    @Override
    public int getItemCount() {
        return chapters.size();
    }

    static final class ChapterViewHolder extends RecyclerView.ViewHolder {

        private final ItemKnowledgeChapterBinding binding;
        private final Listener listener;
        private final List<KnowledgeChapter> chapters;

        ChapterViewHolder(ItemKnowledgeChapterBinding binding, Listener listener,
                          List<KnowledgeChapter> chapters) {
            super(binding.getRoot());
            this.binding = binding;
            this.listener = listener;
            this.chapters = chapters;
            binding.getRoot().setOnClickListener(view -> {
                int position = getBindingAdapterPosition();
                if (position == RecyclerView.NO_POSITION || listener == null) {
                    return;
                }
                listener.onChapterClicked(chapters.get(position));
            });
        }

        void bind(KnowledgeChapter chapter, int index) {
            binding.chapterIndex.setText(String.valueOf(index));
            binding.chapterTitle.setText(chapter.getTitle());
            binding.chapterTime.setText(DurationText.formatShort(chapter.getStartMs()));
            binding.chapterSummary.setText(chapter.getSummary());
        }
    }
}
