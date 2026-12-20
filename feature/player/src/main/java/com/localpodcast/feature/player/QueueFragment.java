package com.localpodcast.feature.player;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.localpodcast.feature.player.databinding.FragmentQueueBinding;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 播放队列页。
 *
 * <p>展示队列条目并高亮当前播放项，支持拖动排序、移除单项与清空队列；
 * 队列数据来自播放核心（持久化在 Room），操作后界面自动刷新。
 */
@AndroidEntryPoint
public class QueueFragment extends Fragment {

    private FragmentQueueBinding binding;
    private QueueViewModel viewModel;
    private QueueAdapter adapter;
    private ItemTouchHelper touchHelper;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentQueueBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(QueueViewModel.class);

        adapter = new QueueAdapter(new QueueAdapter.Listener() {
            @Override
            public void onItemClicked(com.localpodcast.core.model.QueueEntry entry) {
                viewModel.playItem(entry.getEpisodeId());
            }

            @Override
            public void onRemoveClicked(com.localpodcast.core.model.QueueEntry entry) {
                viewModel.remove(entry.getEpisodeId());
            }

            @Override
            public void onStartDrag(RecyclerView.ViewHolder holder) {
                if (touchHelper != null) {
                    touchHelper.startDrag(holder);
                }
            }
        });
        binding.queueList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.queueList.setAdapter(adapter);

        touchHelper = new ItemTouchHelper(new ItemTouchHelper.Callback() {
            @Override
            public int getMovementFlags(@NonNull RecyclerView recyclerView,
                                        @NonNull RecyclerView.ViewHolder viewHolder) {
                return makeMovementFlags(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0);
            }

            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView,
                                  @NonNull RecyclerView.ViewHolder viewHolder,
                                  @NonNull RecyclerView.ViewHolder target) {
                int from = viewHolder.getBindingAdapterPosition();
                int to = target.getBindingAdapterPosition();
                if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) {
                    return false;
                }
                viewModel.move(from, to);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                // 队列项不通过滑动删除，删除入口在条目右侧的移除按钮。
            }
        });
        touchHelper.attachToRecyclerView(binding.queueList);

        binding.clearButton.setOnClickListener(v -> viewModel.clear());

        viewModel.getState().observe(getViewLifecycleOwner(), state -> {
            if (binding == null || state == null) {
                return;
            }
            adapter.submitList(state.getEntries());
            adapter.setCurrentEpisodeId(state.getCurrentEpisodeId());
            binding.emptyText.setVisibility(state.isEmpty() ? View.VISIBLE : View.GONE);
            binding.clearButton.setEnabled(!state.isEmpty());
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
