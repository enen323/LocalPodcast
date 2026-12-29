package com.localpodcast.feature.notes;

import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.localpodcast.core.common.text.DurationText;
import com.localpodcast.core.model.SubtitleCue;
import com.localpodcast.feature.notes.databinding.ItemTranscriptCueBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * 文字稿列表适配器：展示时间戳与文本，高亮当前播放所在句。
 */
public class TranscriptAdapter extends RecyclerView.Adapter<TranscriptAdapter.CueViewHolder> {

    /** 条目点击回调。 */
    public interface Listener {

        /** 点击某句文字稿。 */
        void onCueClicked(SubtitleCue cue);
    }

    private final List<SubtitleCue> cues = new ArrayList<>();
    private final Listener listener;
    private int currentIndex = -1;

    public TranscriptAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<SubtitleCue> newCues) {
        cues.clear();
        if (newCues != null) {
            cues.addAll(newCues);
        }
        notifyDataSetChanged();
    }

    public void setCurrentIndex(int index) {
        if (index == currentIndex) {
            return;
        }
        int previous = currentIndex;
        currentIndex = index;
        if (previous >= 0 && previous < cues.size()) {
            notifyItemChanged(previous);
        }
        if (currentIndex >= 0 && currentIndex < cues.size()) {
            notifyItemChanged(currentIndex);
        }
    }

    public int getCurrentIndex() {
        return currentIndex;
    }

    @NonNull
    @Override
    public CueViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        return new CueViewHolder(ItemTranscriptCueBinding.inflate(inflater, parent, false),
                listener, cues);
    }

    @Override
    public void onBindViewHolder(@NonNull CueViewHolder holder, int position) {
        holder.bind(cues.get(position), position == currentIndex);
    }

    @Override
    public int getItemCount() {
        return cues.size();
    }

    /** 文字稿条目视图。 */
    static class CueViewHolder extends RecyclerView.ViewHolder {

        private final ItemTranscriptCueBinding binding;
        private final Listener listener;
        private final List<SubtitleCue> cues;

        CueViewHolder(ItemTranscriptCueBinding binding, Listener listener,
                      List<SubtitleCue> cues) {
            super(binding.getRoot());
            this.binding = binding;
            this.listener = listener;
            this.cues = cues;
            binding.getRoot().setOnClickListener(view -> {
                int position = getBindingAdapterPosition();
                if (position == RecyclerView.NO_POSITION || listener == null) {
                    return;
                }
                listener.onCueClicked(cues.get(position));
            });
        }

        void bind(SubtitleCue cue, boolean active) {
            binding.cueTime.setText(DurationText.formatShort(cue.getStartMs()));
            binding.cueText.setText(cue.getText());
            binding.cueText.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
            binding.getRoot().setSelected(active);
            binding.getRoot().setAlpha(active ? 1.0f : 0.8f);
        }
    }
}
