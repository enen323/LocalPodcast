package com.localpodcast.core.network;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.localpodcast.core.model.DiscoverItem;
import com.localpodcast.core.model.DiscoverResult;
import com.localpodcast.core.model.repository.DiscoverSettingsRepository;
import com.localpodcast.core.model.repository.PodcastDirectory;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * 基于 iTunes Search API 与 Apple Marketing Tools 热门榜单的播客目录实现。
 *
 * <p>请求只携带分类词、数量与国家/地区参数，不上传任何本地订阅或设备信息；
 * 结果仅作为候选展示，不会直接写入本地订阅库。
 */
public final class ItunesPodcastDirectory implements PodcastDirectory {

    /** 默认热门榜单基地址（Apple Marketing Tools RSS）。 */
    public static final String DEFAULT_CHART_BASE_URL = "https://rss.applemarketingtools.com/";

    private static final int DEFAULT_LIMIT = 25;
    private static final int MAX_LIMIT = 50;
    private static final String USER_AGENT = "LocalPodcast/1.0 (Android)";

    private final OkHttpClient client;
    private final DiscoverSettingsRepository settings;
    private final String chartBaseUrl;

    public ItunesPodcastDirectory(OkHttpClient client, DiscoverSettingsRepository settings) {
        this(client, settings, DEFAULT_CHART_BASE_URL);
    }

    public ItunesPodcastDirectory(OkHttpClient client, DiscoverSettingsRepository settings,
                                  String chartBaseUrl) {
        this.client = client;
        this.settings = settings;
        this.chartBaseUrl = chartBaseUrl == null || chartBaseUrl.trim().isEmpty()
                ? DEFAULT_CHART_BASE_URL : chartBaseUrl.trim();
    }

    @Override
    public DiscoverResult fetch(String categoryKey, int limit) {
        String key = categoryKey == null ? "" : categoryKey.trim();
        int safeLimit = Math.max(1, Math.min(limit <= 0 ? DEFAULT_LIMIT : limit, MAX_LIMIT));
        String baseUrl = settings == null
                ? DiscoverSettingsRepository.DEFAULT_DIRECTORY_BASE_URL
                : settings.getDirectoryBaseUrl();
        String country = settings == null
                ? DiscoverSettingsRepository.DEFAULT_DIRECTORY_COUNTRY
                : settings.getDirectoryCountry();
        try {
            if (CATEGORY_TOP.equalsIgnoreCase(key)) {
                return fetchTop(baseUrl, country, safeLimit);
            }
            return fetchSearch(baseUrl, country, resolveTerm(key), safeLimit);
        } catch (RuntimeException e) {
            return DiscoverResult.failed("目录数据解析失败");
        }
    }

    /** 分类标识到目录搜索词的映射。 */
    static String resolveTerm(String categoryKey) {
        if (categoryKey == null) {
            return "podcast";
        }
        String key = categoryKey.trim().toUpperCase(Locale.ROOT);
        if (key.isEmpty()) {
            return "podcast";
        }
        switch (key) {
            case "TECHNOLOGY":
                return "technology";
            case "NEWS":
                return "news";
            case "COMEDY":
                return "comedy";
            case "BUSINESS":
                return "business";
            case "EDUCATION":
                return "education";
            case "HEALTH":
                return "health";
            case "SPORTS":
                return "sports";
            case "ARTS":
                return "arts";
            case "SCIENCE":
                return "science";
            case "HISTORY":
                return "history";
            case "MUSIC":
                return "music";
            case "TRUE_CRIME":
                return "true crime";
            default:
                return categoryKey.trim();
        }
    }

    private DiscoverResult fetchSearch(String baseUrl, String country, String term, int limit) {
        HttpUrl base = HttpUrl.parse(baseUrl);
        if (base == null) {
            return DiscoverResult.failed("目录源地址无效");
        }
        HttpUrl url = base.newBuilder()
                .addPathSegments("search")
                .addQueryParameter("media", "podcast")
                .addQueryParameter("entity", "podcast")
                .addQueryParameter("term", term)
                .addQueryParameter("limit", String.valueOf(limit))
                .addQueryParameter("country", normalizeCountry(country))
                .build();
        HttpResult response = get(url);
        if (!response.isSuccess()) {
            return DiscoverResult.failed(response.error);
        }
        JsonObject root = parseObject(response.body);
        if (root == null) {
            return DiscoverResult.failed("目录数据解析失败");
        }
        JsonArray results = getArray(root, "results");
        if (results == null) {
            return DiscoverResult.failed("目录数据解析失败");
        }
        List<DiscoverItem> items = new ArrayList<>();
        for (JsonElement element : results) {
            if (element == null || !element.isJsonObject()) {
                continue;
            }
            DiscoverItem item = parseSearchItem(element.getAsJsonObject());
            if (item != null) {
                items.add(item);
            }
        }
        return DiscoverResult.success(items);
    }

    private DiscoverResult fetchTop(String baseUrl, String country, int limit) {
        String region = normalizeCountry(country);
        HttpUrl chartBase = HttpUrl.parse(chartBaseUrl);
        if (chartBase == null) {
            return DiscoverResult.failed("目录源地址无效");
        }
        HttpUrl chartUrl = chartBase.newBuilder()
                .addPathSegments("api/v2/" + region + "/podcasts/top/" + limit + "/podcasts.json")
                .build();
        HttpResult chartResponse = get(chartUrl);
        if (!chartResponse.isSuccess()) {
            return DiscoverResult.failed(chartResponse.error);
        }
        JsonObject root = parseObject(chartResponse.body);
        JsonObject feed = root == null ? null : getObject(root, "feed");
        JsonArray chartResults = feed == null ? null : getArray(feed, "results");
        if (chartResults == null) {
            return DiscoverResult.failed("目录数据解析失败");
        }
        Map<String, JsonObject> chartEntries = new LinkedHashMap<>();
        for (JsonElement element : chartResults) {
            if (element == null || !element.isJsonObject()) {
                continue;
            }
            JsonObject entry = element.getAsJsonObject();
            String id = firstNonBlank(stringValue(entry, "id"), stringValue(entry, "collectionId"));
            if (!id.isEmpty()) {
                chartEntries.put(id, entry);
            }
        }
        if (chartEntries.isEmpty()) {
            return DiscoverResult.success(new ArrayList<>());
        }

        HttpUrl lookupBase = HttpUrl.parse(baseUrl);
        if (lookupBase == null) {
            return DiscoverResult.failed("目录源地址无效");
        }
        HttpUrl lookupUrl = lookupBase.newBuilder()
                .addPathSegments("lookup")
                .addQueryParameter("id", String.join(",", chartEntries.keySet()))
                .addQueryParameter("entity", "podcast")
                .addQueryParameter("country", region)
                .build();
        HttpResult lookupResponse = get(lookupUrl);
        if (!lookupResponse.isSuccess()) {
            return DiscoverResult.failed(lookupResponse.error);
        }
        JsonObject lookupRoot = parseObject(lookupResponse.body);
        JsonArray lookupResults = lookupRoot == null ? null : getArray(lookupRoot, "results");
        if (lookupResults == null) {
            return DiscoverResult.failed("目录数据解析失败");
        }
        Map<String, JsonObject> lookupById = new LinkedHashMap<>();
        for (JsonElement element : lookupResults) {
            if (element == null || !element.isJsonObject()) {
                continue;
            }
            JsonObject object = element.getAsJsonObject();
            String id = firstNonBlank(stringValue(object, "collectionId"), stringValue(object, "trackId"));
            if (!id.isEmpty()) {
                lookupById.put(id, object);
            }
        }

        List<DiscoverItem> items = new ArrayList<>();
        int rank = 0;
        for (Map.Entry<String, JsonObject> entry : chartEntries.entrySet()) {
            rank++;
            JsonObject chart = entry.getValue();
            JsonObject lookup = lookupById.get(entry.getKey());
            JsonObject meta = lookup == null ? chart : lookup;
            String title = firstNonBlank(stringValue(meta, "collectionName"),
                    stringValue(meta, "trackName"), stringValue(chart, "name"));
            String feedUrl = firstNonBlank(stringValue(meta, "feedUrl"), stringValue(chart, "feedUrl"));
            if (title.isEmpty() || feedUrl.isEmpty()) {
                continue;
            }
            String author = firstNonBlank(stringValue(meta, "artistName"), stringValue(chart, "artistName"));
            String description = firstNonBlank(stringValue(meta, "description"),
                    stringValue(meta, "shortDescription"));
            String imageUrl = firstNonBlank(stringValue(meta, "artworkUrl600"),
                    stringValue(meta, "artworkUrl100"), stringValue(chart, "artworkUrl100"));
            String category = firstNonBlank(stringValue(meta, "primaryGenreName"),
                    firstGenreName(meta), firstGenreName(chart));
            int episodeCount = intValue(meta, "trackCount", 0);
            items.add(new DiscoverItem(entry.getKey(), title, author, description, imageUrl,
                    feedUrl, category, episodeCount, rank));
        }
        if (items.isEmpty()) {
            return DiscoverResult.failed("热门榜单暂无可订阅节目");
        }
        return DiscoverResult.success(items);
    }

    private DiscoverItem parseSearchItem(JsonObject object) {
        String feedUrl = firstNonBlank(stringValue(object, "feedUrl"), stringValue(object, "feedurl"));
        String title = firstNonBlank(stringValue(object, "collectionName"),
                stringValue(object, "trackName"), stringValue(object, "name"));
        if (feedUrl.isEmpty() || title.isEmpty()) {
            return null;
        }
        String id = firstNonBlank(stringValue(object, "collectionId"),
                stringValue(object, "trackId"), feedUrl);
        String author = stringValue(object, "artistName");
        String description = firstNonBlank(stringValue(object, "description"),
                stringValue(object, "shortDescription"));
        String imageUrl = firstNonBlank(stringValue(object, "artworkUrl600"),
                stringValue(object, "artworkUrl100"), stringValue(object, "artworkUrl60"),
                stringValue(object, "artworkUrl30"));
        String category = firstNonBlank(stringValue(object, "primaryGenreName"), firstGenreName(object));
        int episodeCount = intValue(object, "trackCount", 0);
        return new DiscoverItem(id, title, author, description, imageUrl, feedUrl,
                category, episodeCount, 0);
    }

    private HttpResult get(HttpUrl url) {
        if (client == null) {
            return HttpResult.error("网络不可用，请检查网络连接");
        }
        Request request = new Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .build();
        try (Response response = client.newCall(request).execute()) {
            int code = response.code();
            if (!response.isSuccessful()) {
                return HttpResult.error("目录服务返回 HTTP " + code);
            }
            ResponseBody body = response.body();
            if (body == null) {
                return HttpResult.error("目录服务返回空数据");
            }
            return HttpResult.success(body.string());
        } catch (SocketTimeoutException e) {
            return HttpResult.error("目录服务请求超时");
        } catch (IOException e) {
            return HttpResult.error("网络不可用，请检查网络连接");
        } catch (RuntimeException e) {
            return HttpResult.error("目录服务请求失败");
        }
    }

    private static JsonObject parseObject(String body) {
        try {
            JsonElement element = JsonParser.parseString(body);
            return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static JsonObject getObject(JsonObject object, String key) {
        if (object == null) {
            return null;
        }
        JsonElement element = object.get(key);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    private static JsonArray getArray(JsonObject object, String key) {
        if (object == null) {
            return null;
        }
        JsonElement element = object.get(key);
        return element != null && element.isJsonArray() ? element.getAsJsonArray() : null;
    }

    private static String stringValue(JsonObject object, String key) {
        if (object == null) {
            return "";
        }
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

    private static int intValue(JsonObject object, String key, int fallback) {
        if (object == null) {
            return fallback;
        }
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return fallback;
        }
        try {
            return element.getAsInt();
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private static String firstGenreName(JsonObject object) {
        if (object == null) {
            return "";
        }
        JsonElement genres = object.get("genres");
        if (genres != null && genres.isJsonArray()) {
            for (JsonElement element : genres.getAsJsonArray()) {
                if (element == null) {
                    continue;
                }
                if (element.isJsonObject()) {
                    String name = stringValue(element.getAsJsonObject(), "name");
                    if (!name.trim().isEmpty()) {
                        return name;
                    }
                } else if (element.isJsonPrimitive()) {
                    String name = element.getAsString();
                    if (!name.trim().isEmpty()) {
                        return name;
                    }
                }
            }
        }
        return "";
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return "";
        }
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }
        return "";
    }

    private static String normalizeCountry(String country) {
        if (country == null) {
            return DiscoverSettingsRepository.DEFAULT_DIRECTORY_COUNTRY;
        }
        String trimmed = country.trim().toLowerCase(Locale.ROOT);
        if (trimmed.length() != 2) {
            return DiscoverSettingsRepository.DEFAULT_DIRECTORY_COUNTRY;
        }
        for (int i = 0; i < trimmed.length(); i++) {
            if (!Character.isLetter(trimmed.charAt(i))) {
                return DiscoverSettingsRepository.DEFAULT_DIRECTORY_COUNTRY;
            }
        }
        return trimmed;
    }

    private static final class HttpResult {
        private final String body;
        private final String error;

        private HttpResult(String body, String error) {
            this.body = body;
            this.error = error;
        }

        static HttpResult success(String body) {
            return new HttpResult(body, null);
        }

        static HttpResult error(String error) {
            return new HttpResult(null, error);
        }

        boolean isSuccess() {
            return error == null;
        }
    }
}
