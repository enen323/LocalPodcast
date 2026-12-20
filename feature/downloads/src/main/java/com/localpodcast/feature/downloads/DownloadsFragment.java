package com.localpodcast.feature.downloads;

import android.os.Bundle;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.model.DownloadTaskItem;
import com.localpodcast.core.navigation.NavigationTarget;
import com.localpodcast.feature.downloads.databinding.FragmentDownloadsBinding;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 下载管理页：按状态分组展示下载任务，展示已用空间与配额，
 * 并提供暂停、继续、取消、重试与删除操作。
 *
 * <p>任务状态由 Room 的 LiveData 驱动，界面自动刷新。
 */
@AndroidEntryPoint
public class DownloadsFragment extends Fragment implements DownloadAdapter.Listener {

    private FragmentDownloadsBinding binding;
    private DownloadAdapter adapter;
    private DownloadsViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDownloadsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        adapter = new DownloadAdapter(this);
        binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.list.setAdapter(adapter);

        viewModel = new ViewModelProvider(this).get(DownloadsViewModel.class);
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            String message = event.consume();
            if (message != null && binding != null) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });

        binding.quota.setOnClickListener(v -> {
            AppNavigator navigator = NavigationTarget.from(requireActivity());
            if (navigator != null) {
                navigator.openSettings();
            }
        });

        binding.filterGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds == null || checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.filter_downloading) {
                viewModel.selectFilter(DownloadFilter.DOWNLOADING);
            } else if (id == R.id.filter_queued) {
                viewModel.selectFilter(DownloadFilter.QUEUED);
            } else if (id == R.id.filter_paused) {
                viewModel.selectFilter(DownloadFilter.PAUSED);
            } else if (id == R.id.filter_completed) {
                viewModel.selectFilter(DownloadFilter.COMPLETED);
            } else if (id == R.id.filter_failed) {
                viewModel.selectFilter(DownloadFilter.FAILED);
            } else {
                viewModel.selectFilter(DownloadFilter.ALL);
            }
        });
    }

    /** 渲染界面状态。 */
    private void render(DownloadsUiState state) {
        if (binding == null || state == null) {
            return;
        }
        adapter.submitList(state.getItems());
        binding.progress.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
        binding.empty.setVisibility(!state.isLoading() && state.isEmpty() ? View.VISIBLE : View.GONE);
        binding.list.setVisibility(state.isLoading() || state.isEmpty() ? View.GONE : View.VISIBLE);
        String used = Formatter.formatFileSize(requireContext(), state.getUsedBytes());
        String quota = Formatter.formatFileSize(requireContext(), state.getQuotaBytes());
        binding.usage.setText(getString(R.string.feature_downloads_usage_format, used, quota));
    }

    @Override
    public void onPauseClicked(DownloadTaskItem item) {
        viewModel.pause(item.getEpisodeId());
    }

    @Override
    public void onResumeClicked(DownloadTaskItem item) {
        viewModel.resume(item.getEpisodeId());
    }

    @Override
    public void onCancelClicked(DownloadTaskItem item) {
        viewModel.cancel(item.getEpisodeId());
    }

    @Override
    public void onRetryClicked(DownloadTaskItem item) {
        viewModel.retry(item.getEpisodeId());
    }

    @Override
    public void onDeleteClicked(DownloadTaskItem item) {
        if (viewModel.isCurrentlyPlaying(item.getEpisodeId())) {
            // 正在播放的剧集：先提示，确认后安全删除并切回在线播放。
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.feature_downloads_delete_confirm_title)
                    .setMessage(R.string.feature_downloads_delete_confirm_message)
                    .setNegativeButton(R.string.feature_downloads_cancel, null)
                    .setPositiveButton(R.string.feature_downloads_delete_confirm,
                            (dialog, which) -> viewModel.delete(item.getEpisodeId()))
                    .show();
            return;
        }
        viewModel.delete(item.getEpisodeId());
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
