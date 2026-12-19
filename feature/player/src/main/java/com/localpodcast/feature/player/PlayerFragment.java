package com.localpodcast.feature.player;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.localpodcast.feature.player.databinding.FragmentPlayerBinding;
import dagger.hilt.android.AndroidEntryPoint;

/**
 * 播放器页占位实现。
 *
 * <p>M0 骨架阶段只提供标题、占位文案与加载状态，业务逻辑在后续里程碑补齐。
 */
@AndroidEntryPoint
public class PlayerFragment extends Fragment {

    private FragmentPlayerBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPlayerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.placeholderTitle.setText(R.string.feature_player_title);
        binding.placeholderMessage.setText(R.string.feature_player_message);

        PlayerViewModel viewModel = new ViewModelProvider(this).get(PlayerViewModel.class);
        viewModel.getLoading().observe(getViewLifecycleOwner(), loading -> {
            if (binding == null) {
                return;
            }
            binding.placeholderProgress.setVisibility(
                    Boolean.TRUE.equals(loading) ? View.VISIBLE : View.GONE);
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
