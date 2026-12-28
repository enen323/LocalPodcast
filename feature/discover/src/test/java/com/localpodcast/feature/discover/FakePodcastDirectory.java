package com.localpodcast.feature.discover;

import com.localpodcast.core.model.DiscoverResult;
import com.localpodcast.core.model.repository.PodcastDirectory;

import java.util.ArrayList;
import java.util.List;

/**
 * 测试替身：内存中的在线目录。
 */
class FakePodcastDirectory implements PodcastDirectory {

    DiscoverResult result = DiscoverResult.success(new ArrayList<>());
    final List<String> requests = new ArrayList<>();
    final List<Integer> limits = new ArrayList<>();

    @Override
    public DiscoverResult fetch(String categoryKey, int limit) {
        requests.add(categoryKey);
        limits.add(limit);
        return result;
    }
}
