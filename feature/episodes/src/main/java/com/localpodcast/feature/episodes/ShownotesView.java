package com.localpodcast.feature.episodes;

import android.content.Context;
import android.text.Html;
import android.util.AttributeSet;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.localpodcast.core.parser.shownotes.ShownotesContent;

import java.util.List;

/**
 * shownotes 展示视图：正文用 TextView 渲染，图片用 Glide 加载（失败显示占位图）。
 */
public class ShownotesView extends LinearLayout {

    public ShownotesView(Context context) {
        super(context);
        setOrientation(VERTICAL);
    }

    public ShownotesView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
    }

    public ShownotesView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);
    }

    /**
     * 展示清洗后的 shownotes。
     *
     * @param content  清洗后的内容
     * @param handler  链接点击处理
     */
    public void setContent(ShownotesContent content, ShownotesLinkMovementMethod.Handler handler) {
        removeAllViews();
        if (content == null) {
            return;
        }
        String html = content.getHtml();
        if (html != null && !html.trim().isEmpty()) {
            TextView text = new TextView(getContext());
            text.setText(Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY));
            text.setMovementMethod(new ShownotesLinkMovementMethod(handler));
            text.setTextIsSelectable(true);
            LayoutParams textParams = new LayoutParams(LayoutParams.MATCH_PARENT,
                    LayoutParams.WRAP_CONTENT);
            addView(text, textParams);
        }
        List<String> images = content.getImageUrls();
        for (String url : images) {
            ImageView image = new ImageView(getContext());
            image.setAdjustViewBounds(true);
            image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            Glide.with(this)
                    .load(url)
                    .placeholder(R.drawable.ic_image_placeholder)
                    .error(R.drawable.ic_image_placeholder)
                    .into(image);
            LayoutParams imageParams = new LayoutParams(LayoutParams.MATCH_PARENT,
                    LayoutParams.WRAP_CONTENT);
            imageParams.topMargin = (int) getResources().getDimension(R.dimen.feature_episodes_image_spacing);
            addView(image, imageParams);
        }
    }

    /** 清空内容。 */
    public void clearContent() {
        removeAllViews();
        if (getParent() instanceof ViewGroup) {
            // 保持布局参数一致，避免父容器高度抖动
            requestLayout();
        }
    }
}
