package com.localpodcast.feature.player;

import android.content.Context;
import android.text.InputType;
import android.widget.EditText;
import android.widget.FrameLayout;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.localpodcast.core.common.text.DurationText;

/**
 * 书签相关对话框：添加书签时收集备注。
 */
public final class BookmarkDialogs {

    /** 备注保存回调。 */
    public interface OnNoteSaved {
        /** 用户确认保存，备注可为空字符串。 */
        void onNoteSaved(String note);
    }

    private BookmarkDialogs() {
    }

    /** 弹出添加书签对话框，展示当前保存的时间点并收集可选备注。 */
    public static void showAddBookmark(Context context, long positionMs, OnNoteSaved callback) {
        if (context == null || callback == null) {
            return;
        }
        EditText input = new EditText(context);
        input.setHint(R.string.feature_player_bookmark_note_hint);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMaxLines(3);
        int horizontalPadding = Math.round(20 * context.getResources().getDisplayMetrics().density);
        FrameLayout container = new FrameLayout(context);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        params.leftMargin = horizontalPadding;
        params.rightMargin = horizontalPadding;
        params.topMargin = horizontalPadding / 2;
        input.setLayoutParams(params);
        container.addView(input);

        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.feature_player_bookmark_add_title)
                .setMessage(context.getString(R.string.feature_player_bookmark_add_message,
                        DurationText.formatShort(positionMs)))
                .setView(container)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.feature_player_bookmark_save,
                        (dialog, which) -> callback.onNoteSaved(input.getText() == null
                                ? "" : input.getText().toString()))
                .show();
    }
}
