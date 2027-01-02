package com.localpodcast.feature.notes;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.common.text.DurationText;
import com.localpodcast.core.model.Bookmark;
import com.localpodcast.core.model.Clip;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.EpisodeNote;
import com.localpodcast.core.model.EpisodeRelation;
import com.localpodcast.core.model.NoteImage;
import com.localpodcast.core.model.Tag;
import com.localpodcast.core.navigation.NavigationTarget;
import com.localpodcast.feature.notes.databinding.FragmentEpisodeNotesBinding;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 笔记与收藏页：每期节目的听后笔记、标签、图片附件、时间点书签、片段剪藏与节目关联。
 */
@AndroidEntryPoint
public class EpisodeNotesFragment extends Fragment {

    /** 剧集 id 参数名。 */
    public static final String ARG_EPISODE_ID = "episodeId";

    private FragmentEpisodeNotesBinding binding;
    private EpisodeNotesViewModel viewModel;
    private long episodeId;

    private final List<Tag> allTags = new ArrayList<>();
    private final List<Tag> currentNoteTags = new ArrayList<>();
    private final List<Tag> currentEpisodeTags = new ArrayList<>();
    private final List<Episode> allEpisodes = new ArrayList<>();

    private ActivityResultLauncher<String[]> imagePicker;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        imagePicker = registerForActivityResult(new ActivityResultContracts.OpenDocument(),
                this::onImagePicked);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentEpisodeNotesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(EpisodeNotesViewModel.class);
        episodeId = getArguments() == null ? 0L : getArguments().getLong(ARG_EPISODE_ID, 0L);
        viewModel.init(episodeId);

        binding.saveNoteButton.setOnClickListener(v ->
                viewModel.saveNote(binding.noteContent.getText().toString()));
        binding.addNoteTagButton.setOnClickListener(v -> showTagPicker(true));
        binding.addEpisodeTagButton.setOnClickListener(v -> showTagPicker(false));
        binding.manageTagsButton.setOnClickListener(v -> {
            AppNavigator navigator = NavigationTarget.from(requireActivity());
            if (navigator != null) {
                navigator.openTagManagement();
            }
        });
        binding.addImageButton.setOnClickListener(v -> pickImage());
        binding.addBookmarkButton.setOnClickListener(v -> showAddBookmarkDialog());
        binding.addClipButton.setOnClickListener(v -> showAddClipDialog());
        binding.addRelationButton.setOnClickListener(v -> showAddRelationDialog());

        viewModel.getNote().observe(getViewLifecycleOwner(), this::renderNote);
        viewModel.getNoteTags().observe(getViewLifecycleOwner(), tags -> {
            currentNoteTags.clear();
            if (tags != null) {
                currentNoteTags.addAll(tags);
            }
            renderTagGroup(binding.noteTagsGroup, currentNoteTags, true);
        });
        viewModel.getEpisodeTags().observe(getViewLifecycleOwner(), tags -> {
            currentEpisodeTags.clear();
            if (tags != null) {
                currentEpisodeTags.addAll(tags);
            }
            renderTagGroup(binding.episodeTagsGroup, currentEpisodeTags, false);
        });
        viewModel.getAllTags().observe(getViewLifecycleOwner(), tags -> {
            allTags.clear();
            if (tags != null) {
                allTags.addAll(tags);
            }
        });
        viewModel.getAllEpisodes().observe(getViewLifecycleOwner(), episodes -> {
            allEpisodes.clear();
            if (episodes != null) {
                allEpisodes.addAll(episodes);
            }
        });
        viewModel.getImages().observe(getViewLifecycleOwner(), this::renderImages);
        viewModel.getBookmarks().observe(getViewLifecycleOwner(), this::renderBookmarks);
        viewModel.getClips().observe(getViewLifecycleOwner(), this::renderClips);
        viewModel.getRelations().observe(getViewLifecycleOwner(), this::renderRelations);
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

    // ------------------------------------------------------------ 渲染

    private void renderNote(EpisodeNote note) {
        if (binding == null) {
            return;
        }
        if (binding.noteContent.hasFocus()) {
            return;
        }
        String content = note == null ? "" : note.getContent();
        if (!content.contentEquals(binding.noteContent.getText())) {
            binding.noteContent.setText(content);
            binding.noteContent.setSelection(content.length());
        }
    }

    private void renderTagGroup(ChipGroup group, List<Tag> tags, boolean forNote) {
        if (group == null) {
            return;
        }
        group.removeAllViews();
        for (Tag tag : tags) {
            Chip chip = new Chip(requireContext());
            chip.setText(tag.getName());
            chip.setCloseIconVisible(true);
            chip.setOnCloseIconClickListener(v -> {
                if (forNote) {
                    viewModel.removeNoteTag(tag.getId());
                } else {
                    viewModel.removeEpisodeTag(tag.getId());
                }
            });
            group.addView(chip);
        }
    }

    private void renderImages(List<NoteImage> images) {
        if (binding == null) {
            return;
        }
        binding.imagesContainer.removeAllViews();
        if (images == null) {
            return;
        }
        for (NoteImage image : images) {
            ImageView view = new ImageView(requireContext());
            int height = dp(180);
            view.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, height));
            view.setScaleType(ImageView.ScaleType.CENTER_CROP);
            view.setContentDescription(getString(R.string.feature_notes_images));
            Glide.with(this).load(image.getLocalPath()).into(view);
            view.setOnClickListener(v -> confirmDelete(() -> viewModel.deleteImage(image)));
            binding.imagesContainer.addView(view);
        }
    }

    private void renderBookmarks(List<Bookmark> bookmarks) {
        if (binding == null) {
            return;
        }
        binding.bookmarksContainer.removeAllViews();
        if (bookmarks == null) {
            return;
        }
        for (Bookmark bookmark : bookmarks) {
            String title = bookmark.getTitle() == null || bookmark.getTitle().isEmpty()
                    ? getString(R.string.feature_notes_bookmarks) : bookmark.getTitle();
            StringBuilder text = new StringBuilder();
            text.append(DurationText.formatShort(bookmark.getPositionMs()))
                    .append("  ").append(title);
            if (bookmark.getNote() != null && !bookmark.getNote().isEmpty()) {
                text.append("\n").append(bookmark.getNote());
            }
            TextView row = createRow(text.toString());
            row.setOnClickListener(v -> playFrom(bookmark.getPositionMs()));
            row.setOnLongClickListener(v -> {
                confirmDelete(() -> viewModel.deleteBookmark(bookmark.getId()));
                return true;
            });
            binding.bookmarksContainer.addView(row);
        }
        if (bookmarks.isEmpty()) {
            binding.bookmarksContainer.addView(createEmptyRow(
                    R.string.feature_notes_empty_list));
        }
    }

    private void renderClips(List<Clip> clips) {
        if (binding == null) {
            return;
        }
        binding.clipsContainer.removeAllViews();
        if (clips == null) {
            return;
        }
        for (Clip clip : clips) {
            StringBuilder text = new StringBuilder();
            text.append(DurationText.formatShort(clip.getStartMs()))
                    .append(" - ")
                    .append(DurationText.formatShort(clip.getEndMs()));
            if (clip.getTitle() != null && !clip.getTitle().isEmpty()) {
                text.append("  ").append(clip.getTitle());
            }
            if (clip.getNote() != null && !clip.getNote().isEmpty()) {
                text.append("\n").append(clip.getNote());
            }
            TextView row = createRow(text.toString());
            row.setOnClickListener(v -> playFrom(clip.getStartMs()));
            row.setOnLongClickListener(v -> {
                confirmDelete(() -> viewModel.deleteClip(clip.getId()));
                return true;
            });
            binding.clipsContainer.addView(row);
        }
        if (clips.isEmpty()) {
            binding.clipsContainer.addView(createEmptyRow(R.string.feature_notes_empty_list));
        }
    }

    private void renderRelations(List<EpisodeRelation> relations) {
        if (binding == null) {
            return;
        }
        binding.relationsContainer.removeAllViews();
        if (relations == null) {
            return;
        }
        for (EpisodeRelation relation : relations) {
            String title = relation.getRelatedEpisodeTitle() == null
                    || relation.getRelatedEpisodeTitle().isEmpty()
                    ? String.valueOf(relation.getRelatedEpisodeId()) : relation.getRelatedEpisodeTitle();
            StringBuilder text = new StringBuilder(title);
            if (relation.getNote() != null && !relation.getNote().isEmpty()) {
                text.append("\n").append(relation.getNote());
            }
            TextView row = createRow(text.toString());
            row.setOnClickListener(v -> openEpisode(relation.getRelatedEpisodeId()));
            row.setOnLongClickListener(v -> {
                confirmDelete(() -> viewModel.deleteRelation(relation.getId()));
                return true;
            });
            binding.relationsContainer.addView(row);
        }
        if (relations.isEmpty()) {
            binding.relationsContainer.addView(createEmptyRow(
                    R.string.feature_notes_empty_list));
        }
    }

    private TextView createRow(String text) {
        TextView row = new TextView(requireContext());
        row.setText(text);
        row.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
        row.setPadding(dp(8), dp(8), dp(8), dp(8));
        row.setBackgroundResource(android.R.drawable.list_selector_background);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private TextView createEmptyRow(int stringRes) {
        TextView row = new TextView(requireContext());
        row.setText(stringRes);
        row.setPadding(dp(8), dp(4), dp(8), dp(4));
        return row;
    }

    // ------------------------------------------------------------ 交互

    private void pickImage() {
        if (imagePicker != null) {
            imagePicker.launch(new String[]{"image/*"});
        }
    }

    private void onImagePicked(Uri uri) {
        if (uri == null || viewModel == null) {
            return;
        }
        String mimeType = null;
        try {
            mimeType = requireContext().getContentResolver().getType(uri);
        } catch (RuntimeException ignored) {
            // 类型未知时由存储层按默认图片类型处理。
        }
        viewModel.addImage(uri, mimeType);
    }

    private void showAddBookmarkDialog() {
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int padding = dp(20);
        container.setPadding(padding, padding / 2, padding, 0);
        EditText positionInput = new EditText(requireContext());
        positionInput.setHint(R.string.feature_notes_bookmark_position);
        positionInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText titleInput = new EditText(requireContext());
        titleInput.setHint(R.string.feature_notes_bookmark_title);
        EditText noteInput = new EditText(requireContext());
        noteInput.setHint(R.string.feature_notes_bookmark_note);
        container.addView(positionInput);
        container.addView(titleInput);
        container.addView(noteInput);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_notes_add_bookmark)
                .setView(container)
                .setNegativeButton(R.string.feature_notes_cancel, null)
                .setPositiveButton(R.string.feature_notes_add_bookmark, (dialog, which) -> {
                    long seconds = parseLong(positionInput.getText().toString());
                    viewModel.addBookmark(Math.max(0L, seconds) * 1000L,
                            titleInput.getText().toString(), noteInput.getText().toString());
                })
                .show();
    }

    private void showAddClipDialog() {
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int padding = dp(20);
        container.setPadding(padding, padding / 2, padding, 0);
        EditText startInput = new EditText(requireContext());
        startInput.setHint(R.string.feature_notes_clip_start);
        startInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText endInput = new EditText(requireContext());
        endInput.setHint(R.string.feature_notes_clip_end);
        endInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText titleInput = new EditText(requireContext());
        titleInput.setHint(R.string.feature_notes_clip_title);
        EditText noteInput = new EditText(requireContext());
        noteInput.setHint(R.string.feature_notes_clip_note);
        container.addView(startInput);
        container.addView(endInput);
        container.addView(titleInput);
        container.addView(noteInput);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_notes_add_clip)
                .setView(container)
                .setNegativeButton(R.string.feature_notes_cancel, null)
                .setPositiveButton(R.string.feature_notes_add_clip, (dialog, which) -> {
                    long start = parseLong(startInput.getText().toString()) * 1000L;
                    long end = parseLong(endInput.getText().toString()) * 1000L;
                    viewModel.addClip(start, end, titleInput.getText().toString(),
                            noteInput.getText().toString());
                })
                .show();
    }

    private void showAddRelationDialog() {
        List<Episode> candidates = new ArrayList<>();
        for (Episode episode : allEpisodes) {
            if (episode.id != episodeId) {
                candidates.add(episode);
            }
        }
        if (candidates.isEmpty()) {
            Snackbar.make(binding.getRoot(), R.string.feature_notes_relation_failed,
                    Snackbar.LENGTH_SHORT).show();
            return;
        }
        String[] titles = new String[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            Episode episode = candidates.get(i);
            titles[i] = episode.title == null ? String.valueOf(episode.id) : episode.title;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_notes_relation_choose)
                .setItems(titles, (dialog, which) -> showRelationNoteDialog(candidates.get(which).id))
                .show();
    }

    private void showRelationNoteDialog(long relatedEpisodeId) {
        EditText noteInput = new EditText(requireContext());
        noteInput.setHint(R.string.feature_notes_relation_title);
        int padding = dp(20);
        noteInput.setPadding(padding, dp(8), padding, 0);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_notes_add_relation)
                .setView(noteInput)
                .setNegativeButton(R.string.feature_notes_cancel, null)
                .setPositiveButton(R.string.feature_notes_add_relation, (dialog, which) ->
                        viewModel.addRelation(relatedEpisodeId, noteInput.getText().toString()))
                .show();
    }

    private void showTagPicker(boolean forNote) {
        List<Tag> current = forNote ? currentNoteTags : currentEpisodeTags;
        List<Tag> available = new ArrayList<>();
        for (Tag tag : allTags) {
            if (!containsTag(current, tag.getId())) {
                available.add(tag);
            }
        }
        if (available.isEmpty()) {
            Snackbar.make(binding.getRoot(), R.string.feature_notes_no_tags,
                    Snackbar.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[available.size()];
        for (int i = 0; i < available.size(); i++) {
            names[i] = available.get(i).getName();
        }
        boolean[] checked = new boolean[available.size()];
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_notes_tag_choose)
                .setMultiChoiceItems(names, checked, (dialog, which, isChecked) ->
                        checked[which] = isChecked)
                .setNegativeButton(R.string.feature_notes_cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    for (int i = 0; i < available.size(); i++) {
                        if (checked[i]) {
                            if (forNote) {
                                viewModel.addNoteTag(available.get(i).getId());
                            } else {
                                viewModel.addEpisodeTag(available.get(i).getId());
                            }
                        }
                    }
                })
                .show();
    }

    private static boolean containsTag(List<Tag> tags, long tagId) {
        for (Tag tag : tags) {
            if (tag.getId() == tagId) {
                return true;
            }
        }
        return false;
    }

    private void confirmDelete(Runnable action) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_notes_delete_confirm)
                .setNegativeButton(R.string.feature_notes_cancel, null)
                .setPositiveButton(R.string.feature_notes_delete, (dialog, which) -> action.run())
                .show();
    }

    private void playFrom(long positionMs) {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.playEpisodeFrom(episodeId, Math.max(0L, positionMs));
        }
    }

    private void openEpisode(long targetEpisodeId) {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.openEpisodeDetail(targetEpisodeId);
        }
    }

    private static long parseLong(String text) {
        if (text == null) {
            return 0L;
        }
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private int dp(int value) {
        return Math.round(value * requireContext().getResources().getDisplayMetrics().density);
    }
}
