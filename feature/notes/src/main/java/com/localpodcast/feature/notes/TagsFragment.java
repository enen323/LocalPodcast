package com.localpodcast.feature.notes;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.localpodcast.core.model.Tag;
import com.localpodcast.feature.notes.databinding.FragmentTagsBinding;

import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 标签管理页：新建、重命名与删除标签。
 */
@AndroidEntryPoint
public class TagsFragment extends Fragment {

    private FragmentTagsBinding binding;
    private TagsViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTagsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(TagsViewModel.class);
        binding.addTagButton.setOnClickListener(v -> {
            viewModel.createTag(binding.tagNameInput.getText().toString(),
                    binding.tagColorInput.getText().toString());
            binding.tagNameInput.setText("");
            binding.tagColorInput.setText("");
        });
        viewModel.getTags().observe(getViewLifecycleOwner(), this::renderTags);
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            String message = event == null ? null : event.consume();
            if (message != null && binding != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private void renderTags(List<Tag> tags) {
        if (binding == null) {
            return;
        }
        binding.tagsContainer.removeAllViews();
        if (tags == null) {
            return;
        }
        for (Tag tag : tags) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(4), 0, dp(4));

            TextView name = new TextView(requireContext());
            name.setText(tag.getName());
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(name);

            Button rename = new Button(requireContext());
            rename.setText(R.string.feature_notes_tag_rename);
            rename.setOnClickListener(v -> showRenameDialog(tag));
            row.addView(rename);

            Button delete = new Button(requireContext());
            delete.setText(R.string.feature_notes_delete);
            delete.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.feature_notes_delete_confirm)
                    .setNegativeButton(R.string.feature_notes_cancel, null)
                    .setPositiveButton(R.string.feature_notes_delete,
                            (dialog, which) -> viewModel.deleteTag(tag.getId()))
                    .show());
            row.addView(delete);

            binding.tagsContainer.addView(row);
        }
        if (tags.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText(R.string.feature_notes_empty_list);
            binding.tagsContainer.addView(empty);
        }
    }

    private void showRenameDialog(Tag tag) {
        EditText input = new EditText(requireContext());
        input.setText(tag.getName());
        int padding = dp(20);
        input.setPadding(padding, dp(8), padding, 0);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_notes_tag_rename)
                .setView(input)
                .setNegativeButton(R.string.feature_notes_cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) ->
                        viewModel.renameTag(tag.getId(), input.getText().toString()))
                .show();
    }

    private int dp(int value) {
        return Math.round(value * requireContext().getResources().getDisplayMetrics().density);
    }
}
