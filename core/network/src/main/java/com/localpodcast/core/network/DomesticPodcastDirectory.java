package com.localpodcast.core.network;

import android.content.Context;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.localpodcast.core.model.DiscoverItem;
import com.localpodcast.core.model.DiscoverResult;
import com.localpodcast.core.model.repository.PodcastDirectory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 内置国内播客 RSS 精选目录。
 *
 * <p>目录数据来自公开收录的国内播客 RSS 源（喜马拉雅、荔枝、蜻蜓、小宇宙/声动等托管），
 * 内置在安装包中，因此打开发现页即可展示推荐；订阅时仍通过 {@code FeedRepository.subscribe()}
 * 按条目的真实 RSS 地址抓取解析，不依赖境外目录接口。
 */
public final class DomesticPodcastDirectory implements PodcastDirectory {

    private static final String KEY_TOP = CATEGORY_TOP;

    /** 分类关键词映射：匹配标题、作者、简介与标签。 */
    private static final Map<String, String[]> CATEGORY_KEYWORDS = new LinkedHashMap<>();

    static {
        CATEGORY_KEYWORDS.put("TECHNOLOGY", new String[]{
                "科技", "技术", "数码", "互联网", "人工智能", "芯片", "硅谷", "极客",
                "软件", "编程", "商业科技", "it科技"
        });
        CATEGORY_KEYWORDS.put("NEWS", new String[]{
                "新闻", "资讯", "时事", "时政", "头条", "早7点", "国际", "热搜",
                "评论", "观察", "晚报"
        });
        CATEGORY_KEYWORDS.put("COMEDY", new String[]{
                "喜剧", "搞笑", "娱乐", "脱口秀", "吐槽", "闲聊", "开心", "笑话",
                "leisure", "相声", "段子"
        });
        CATEGORY_KEYWORDS.put("BUSINESS", new String[]{
                "商业", "财经", "投资", "创业", "职场", "理财", "增长", "消费",
                "business", "搞钱", "生意", "经济"
        });
        CATEGORY_KEYWORDS.put("EDUCATION", new String[]{
                "教育", "知识", "学习", "读书", "language", "语言", "英语", "课程",
                "申论", "公考", "科普", "人文"
        });
        CATEGORY_KEYWORDS.put("HEALTH", new String[]{
                "健康", "心理", "医疗", "健身", "养生", "疗愈", "心灵", "睡眠",
                "运动", "health"
        });
        CATEGORY_KEYWORDS.put("SPORTS", new String[]{
                "体育", "运动", "足球", "篮球", "赛事", "跑步", "健身"
        });
        CATEGORY_KEYWORDS.put("ARTS", new String[]{
                "艺术", "文化", "电影", "影视", "文学", "设计", "建筑", "戏剧",
                "生活与艺术", "arts", "阅读", "故事"
        });
        CATEGORY_KEYWORDS.put("SCIENCE", new String[]{
                "科学", "科普", "自然", "宇宙", "物理", "探索", "dscience", "地理"
        });
        CATEGORY_KEYWORDS.put("HISTORY", new String[]{
                "历史", "人文历史", "野史", "考古", "人文", "朝代"
        });
        CATEGORY_KEYWORDS.put("MUSIC", new String[]{
                "音乐", "dj", "歌曲", "舞曲", "rock", "music", "调频"
        });
    }

    private final List<CatalogEntry> entries;
    private final boolean parsedSuccessfully;

    /** 从安装包内置资源加载目录。 */
    public DomesticPodcastDirectory(Context context) {
        this(readCatalog(context));
    }

    /** 从 JSON 文本加载目录（便于测试与替换数据）。 */
    public DomesticPodcastDirectory(String catalogJson) {
        List<CatalogEntry> loaded = new ArrayList<>();
        boolean ok = true;
        try {
            JsonElement rootElement = JsonParser.parseString(catalogJson == null ? "" : catalogJson);
            if (rootElement == null || !rootElement.isJsonObject()) {
                ok = false;
            } else {
                JsonObject root = rootElement.getAsJsonObject();
                JsonElement podcasts = root.get("podcasts");
                if (podcasts == null || !podcasts.isJsonArray()) {
                    ok = false;
                } else {
                    JsonArray array = podcasts.getAsJsonArray();
                    for (JsonElement element : array) {
                        if (element == null || !element.isJsonObject()) {
                            continue;
                        }
                        CatalogEntry entry = parseEntry(element.getAsJsonObject());
                        if (entry != null) {
                            loaded.add(entry);
                        }
                    }
                }
            }
        } catch (RuntimeException e) {
            ok = false;
        }
        loaded.sort((left, right) -> Integer.compare(right.popularity, left.popularity));
        this.entries = Collections.unmodifiableList(loaded);
        this.parsedSuccessfully = ok;
    }

    @Override
    public DiscoverResult fetch(String categoryKey, int limit) {
        if (!parsedSuccessfully) {
            return DiscoverResult.failed("内置目录数据解析失败");
        }
        int safeLimit = limit <= 0 ? 25 : Math.min(limit, 100);
        String key = categoryKey == null ? KEY_TOP : categoryKey.trim().toUpperCase(Locale.ROOT);
        boolean top = key.isEmpty() || KEY_TOP.equals(key);
        String[] keywords = CATEGORY_KEYWORDS.get(key);
        List<CatalogEntry> matched = new ArrayList<>();
        for (CatalogEntry entry : entries) {
            if (top) {
                matched.add(entry);
            } else if (keywords == null) {
                if (entry.searchText.contains(key.toLowerCase(Locale.ROOT))) {
                    matched.add(entry);
                }
            } else if (entry.matches(keywords)) {
                matched.add(entry);
            }
        }
        matched.sort((left, right) -> Integer.compare(right.popularity, left.popularity));
        if (!top && matched.isEmpty()) {
            // 分类过窄时回退到热门列表，避免页面空白
            matched.addAll(entries);
        }
        List<DiscoverItem> items = new ArrayList<>();
        int count = Math.min(safeLimit, matched.size());
        for (int i = 0; i < count; i++) {
            CatalogEntry entry = matched.get(i);
            items.add(new DiscoverItem(
                    entry.id,
                    entry.title,
                    entry.author,
                    entry.description,
                    entry.cover,
                    entry.rssUrl,
                    entry.displayCategory(),
                    0,
                    top ? i + 1 : 0));
        }
        return DiscoverResult.success(items);
    }

    private static CatalogEntry parseEntry(JsonObject object) {
        String rssUrl = stringValue(object, "rssUrl").trim();
        String title = stringValue(object, "title").trim();
        if (rssUrl.isEmpty() || title.isEmpty()) {
            return null;
        }
        List<String> tags = new ArrayList<>();
        JsonElement tagsElement = object.get("tags");
        if (tagsElement != null && tagsElement.isJsonArray()) {
            for (JsonElement tag : tagsElement.getAsJsonArray()) {
                if (tag != null && tag.isJsonPrimitive()) {
                    String name = tag.getAsString().trim();
                    if (!name.isEmpty()) {
                        tags.add(name);
                    }
                }
            }
        }
        int popularity = 0;
        JsonElement pop = object.get("popularity");
        if (pop != null && pop.isJsonPrimitive()) {
            try {
                popularity = pop.getAsInt();
            } catch (RuntimeException ignored) {
                popularity = 0;
            }
        }
        return new CatalogEntry(
                stringValue(object, "id"),
                title,
                stringValue(object, "author"),
                stringValue(object, "description"),
                stringValue(object, "cover"),
                rssUrl,
                stringValue(object, "platform"),
                tags,
                popularity);
    }

    private static String stringValue(JsonObject object, String key) {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return "";
        }
        try {
            return element.getAsString();
        } catch (RuntimeException e) {
            return "";
        }
    }

    private static String readCatalog(Context context) {
        if (context == null) {
            return "";
        }
        Context appContext = context.getApplicationContext();
        Context target = appContext == null ? context : appContext;
        try (InputStream input = target.getResources().openRawResource(R.raw.domestic_podcasts)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            return "";
        }
    }

    private static final class CatalogEntry {
        private final String id;
        private final String title;
        private final String author;
        private final String description;
        private final String cover;
        private final String rssUrl;
        private final String platform;
        private final List<String> tags;
        private final int popularity;
        private final String searchText;

        CatalogEntry(String id, String title, String author, String description, String cover,
                     String rssUrl, String platform, List<String> tags, int popularity) {
            this.id = id;
            this.title = title;
            this.author = author;
            this.description = description;
            this.cover = cover;
            this.rssUrl = rssUrl;
            this.platform = platform;
            this.tags = tags;
            this.popularity = popularity;
            this.searchText = (title + " " + author + " " + description + " "
                    + String.join(" ", tags)).toLowerCase(Locale.ROOT);
        }

        boolean matches(String[] keywords) {
            for (String keyword : keywords) {
                if (searchText.contains(keyword.toLowerCase(Locale.ROOT))) {
                    return true;
                }
            }
            return false;
        }

        String displayCategory() {
            for (String tag : tags) {
                if (!tag.trim().isEmpty() && !"播客".equals(tag)) {
                    return tag.trim();
                }
            }
            return platform;
        }
    }
}
