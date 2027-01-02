package com.localpodcast.feature.notes;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.localpodcast.core.model.PlaybackState;
import com.localpodcast.core.model.SubtitleCue;
import com.localpodcast.feature.notes.databinding.FragmentTranscriptBinding;

import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 文字稿展示页：完整文字稿列表 + 点击文字跳转到对应音频位置。
 */
@AndroidEntryPoint
public class TranscriptFragment extends Fragment {

    /** 剧集 id 参数名。 */
    public static final String ARG_EPISODE_ID = "episodeId";

    private FragmentTranscriptBinding binding;
    private TranscriptViewModel viewModel;
    private TranscriptAdapter adapter;
    private long lastPositionMs;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTranscriptBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(TranscriptViewModel.class);
        long episodeId = getArguments() == null ? 0L : getArguments().getLong(ARG_EPISODE_ID, 0L);

        adapter = new TranscriptAdapter(viewModel::seekToCue);
        binding.transcriptList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.transcriptList.setAdapter(adapter);

        viewModel.getLoading().observe(getViewLifecycleOwner(), value -> renderStatus());
        viewModel.getStatus().observe(getViewLifecycleOwner(), value -> renderStatus());
        viewModel.getCues().observe(getViewLifecycleOwner(), cues -> {
            adapter.submit(cues);
            viewModel.updatePosition(lastPositionMs);
            renderStatus();
        });
        viewModel.getCurrentIndex().observe(getViewLifecycleOwner(), index -> {
            if (index != null) {
                adapter.setCurrentIndex(index);
            }
        });
        viewModel.getPlaybackState().observe(getViewLifecycleOwner(), state -> {
            lastPositionMs = state == null ? 0L : state.getPositionMs();
            viewModel.updatePosition(lastPositionMs);
        });

        viewModel.load(episodeId);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private void renderStatus() {
        if (binding == null) {
            return;
        }
        boolean loading = Boolean.TRUE.equals(viewModel.getLoading().getValue());
        String status = viewModel.getStatus().getValue();
        List<SubtitleCue> cues = viewModel.getCues().getValue();
        binding.transcriptLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) {
            binding.transcriptStatus.setVisibility(View.VISIBLE);
            binding.transcriptStatus.setText(R.string.feature_notes_transcript_loading);
            binding.transcriptList.setVisibility(View.GONE);
            return;
        }
        if (status != null && !status.isEmpty()) {
            binding.transcriptStatus.setVisibility(View.VISIBLE);
            binding.transcriptStatus.setText(status);
            binding.transcriptList.setVisibility(View.GONE);
            return;
        }
        if (cues == null || cues.isEmpty()) {
            binding.transcriptStatus.setVisibility(View.VISIBLE);
            binding.transcriptStatus.setText(R.string.feature_notes_transcript_empty);
            binding.transcriptList.setVisibility(View.GONE);
            return;
        }
        binding.transcriptStatus.setVisibility(View.GONE);
        binding.transcriptList.setVisibility(View.VISIBLE);
    }
}
