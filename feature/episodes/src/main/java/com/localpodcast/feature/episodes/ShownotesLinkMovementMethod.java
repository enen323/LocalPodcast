package com.localpodcast.feature.episodes;

import android.text.Layout;
import android.text.Spannable;
import android.text.method.LinkMovementMethod;
import android.text.style.URLSpan;
import android.view.MotionEvent;
import android.widget.TextView;

/**
 * shownotes 的链接点击处理：区分普通链接与时间戳链接。
 */
public final class ShownotesLinkMovementMethod extends LinkMovementMethod {

    /** 链接点击回调。 */
    public interface Handler {

        /**
         * 处理链接点击。
         *
         * @return true 表示已处理（不再交给浏览器），false 表示按默认方式处理
         */
        boolean onLinkClicked(String url);
    }

    private final Handler handler;

    public ShownotesLinkMovementMethod(Handler handler) {
        this.handler = handler;
    }

    @Override
    public boolean onTouchEvent(TextView widget, Spannable buffer, MotionEvent event) {
        if (event != null && event.getAction() == MotionEvent.ACTION_UP) {
            String url = urlAt(widget, buffer, event);
            if (url != null && handler.onLinkClicked(url)) {
                return true;
            }
        }
        return super.onTouchEvent(widget, buffer, event);
    }

    private static String urlAt(TextView widget, Spannable buffer, MotionEvent event) {
        Layout layout = widget.getLayout();
        if (layout == null) {
            return null;
        }
        int x = (int) event.getX() - widget.getTotalPaddingLeft() + widget.getScrollX();
        int y = (int) event.getY() - widget.getTotalPaddingTop() + widget.getScrollY();
        int line = layout.getLineForVertical(y);
        if (line < 0 || line >= layout.getLineCount()) {
            return null;
        }
        int offset = layout.getOffsetForHorizontal(line, x);
        URLSpan[] spans = buffer.getSpans(offset, offset, URLSpan.class);
        return spans.length == 0 ? null : spans[0].getURL();
    }
}
