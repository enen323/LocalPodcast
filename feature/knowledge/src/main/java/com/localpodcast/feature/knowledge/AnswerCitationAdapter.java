package com.localpodcast.feature.knowledge;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.localpodcast.core.common.text.DurationText;
import com.localpodcast.core.model.knowledge.AnswerCitation;
import com.localpodcast.feature.knowledge.databinding.ItemAnswerCitationBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * 问答证据引用列表：显示剧集标题、时间戳与摘录，点击跳转到对应播放位置。
 */
public final class AnswerCitationAdapter
        extends RecyclerView.Adapter<AnswerCitationAdapter.CitationViewHolder> {

    /** 引用点击回调。 */
    public interface Listener {
        void onCitationClicked(AnswerCitation citation);
    }

    private final List<AnswerCitation> citations = new ArrayList<>();
    private final Listener listener;

    public AnswerCitationAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<AnswerCitation> values) {
        citations.clear();
        if (values != null) {
            citations.addAll(values);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CitationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        return new CitationViewHolder(
                ItemAnswerCitationBinding.inflate(inflater, parent, false), listener, citations);
    }

    @Override
    public void onBindViewHolder(@NonNull CitationViewHolder holder, int position) {
        holder.bind(citations.get(position));
    }

    @Override
    public int getItemCount() {
        return citations.size();
    }

    static final class CitationViewHolder extends RecyclerView.ViewHolder {

        private final ItemAnswerCitationBinding binding;
        private final Listener listener;
        private final List<AnswerCitation> citations;

        CitationViewHolder(ItemAnswerCitationBinding binding, Listener listener,
                           List<AnswerCitation> citations) {
            super(binding.getRoot());
            this.binding = binding;
            this.listener = listener;
            this.citations = citations;
            binding.getRoot().setOnClickListener(view -> {
                int position = getBindingAdapterPosition();
                if (position == RecyclerView.NO_POSITION || listener == null) {
                    return;
                }
                listener.onCitationClicked(citations.get(position));
            });
        }

        void bind(AnswerCitation citation) {
            binding.citationEpisode.setText(citation.getEpisodeTitle());
            binding.citationTime.setText(DurationText.formatShort(citation.getStartMs()));
            binding.citationExcerpt.setText(citation.getExcerpt());
        }
    }
}
