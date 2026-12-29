package com.localpodcast.feature.player;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.localpodcast.core.common.text.DurationText;
import com.localpodcast.core.model.Bookmark;
import com.localpodcast.feature.player.databinding.ItemBookmarkBinding;

/**
 * 时间点书签列表适配器：展示时间点与备注，支持点击跳转与删除。
 */
public class BookmarkAdapter extends ListAdapter<Bookmark, BookmarkAdapter.BookmarkViewHolder> {

    /** 书签操作回调。 */
    public interface Listener {
        /** 点击书签跳转到对应时间点。 */
        void onSelect(Bookmark bookmark);

        /** 删除书签。 */
        void onDelete(Bookmark bookmark);
    }

    private final Listener listener;

    public BookmarkAdapter(Listener listener) {
        super(new DiffUtil.ItemCallback<Bookmark>() {
            @Override
            public boolean areItemsTheSame(@NonNull Bookmark oldItem, @NonNull Bookmark newItem) {
                return oldItem.getId() == newItem.getId();
            }

            @Override
            public boolean areContentsTheSame(@NonNull Bookmark oldItem,
                                              @NonNull Bookmark newItem) {
                return oldItem.equals(newItem);
            }
        });
        this.listener = listener;
    }

    @NonNull
    @Override
    public BookmarkViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemBookmarkBinding binding = ItemBookmarkBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new BookmarkViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull BookmarkViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    class BookmarkViewHolder extends RecyclerView.ViewHolder {

        private final ItemBookmarkBinding binding;

        BookmarkViewHolder(ItemBookmarkBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(Bookmark bookmark) {
            String time = DurationText.formatShort(bookmark.getPositionMs());
            String note = bookmark.getNote();
            String text = note == null || note.isEmpty()
                    ? time
                    : binding.getRoot().getContext().getString(
                            R.string.feature_player_bookmark_item, time, note);
            binding.bookmarkText.setText(text);
            binding.getRoot().setOnClickListener(view -> listener.onSelect(bookmark));
            binding.bookmarkDelete.setOnClickListener(view -> listener.onDelete(bookmark));
        }
    }
}
