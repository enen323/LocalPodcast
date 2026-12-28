package com.localpodcast.feature.episodes;

import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.localpodcast.feature.episodes.databinding.FragmentEpisodesBinding;
import com.localpodcast.feature.episodes.databinding.FragmentEpisodeDetailBinding;
import com.localpodcast.feature.episodes.databinding.FragmentFavoritesBinding;
import com.localpodcast.feature.episodes.databinding.FragmentFeedDetailBinding;
import com.localpodcast.feature.episodes.databinding.FragmentSearchBinding;
import com.localpodcast.feature.episodes.databinding.ItemEpisodeBinding;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

/**
 * 验证剧集相关布局能被 ViewBinding 正确解析。
 */
@RunWith(AndroidJUnit4.class)
@Config(sdk = 34)
public class EpisodesLayoutTest {

    @Test
    public void episodesLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        FragmentEpisodesBinding binding =
                FragmentEpisodesBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.filterAll);
        assertNotNull(binding.filterUnplayed);
        assertNotNull(binding.filterDownloaded);
        assertNotNull(binding.filterFavorite);
        assertNotNull(binding.categoryChips);
        assertNotNull(binding.swipeRefresh);
        assertNotNull(binding.episodeList);
        assertNotNull(binding.emptyMessage);
        assertNotNull(binding.loadingMore);
    }

    @Test
    public void feedDetailLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        FragmentFeedDetailBinding binding =
                FragmentFeedDetailBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.feedCover);
        assertNotNull(binding.feedTitle);
        assertNotNull(binding.feedDescription);
        assertNotNull(binding.feedCategories);
        assertNotNull(binding.unsubscribeButton);
        assertNotNull(binding.episodeList);
        assertNotNull(binding.emptyState);
    }

    @Test
    public void episodeDetailLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        FragmentEpisodeDetailBinding binding =
                FragmentEpisodeDetailBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.title);
        assertNotNull(binding.feedTitle);
        assertNotNull(binding.published);
        assertNotNull(binding.duration);
        assertNotNull(binding.size);
        assertNotNull(binding.downloadState);
        assertNotNull(binding.progress);
        assertNotNull(binding.progressText);
        assertNotNull(binding.favoriteButton);
        assertNotNull(binding.chaptersButton);
        assertNotNull(binding.transcriptButton);
        assertNotNull(binding.knowledgeAskButton);
        assertNotNull(binding.cardContent);
        assertNotNull(binding.cardEmpty);
        assertNotNull(binding.summaryText);
        assertNotNull(binding.keywordsGroup);
        assertNotNull(binding.personsText);
        assertNotNull(binding.booksText);
        assertNotNull(binding.linksContainer);
        assertNotNull(binding.chaptersContainer);
        assertNotNull(binding.missingState);
    }

    @Test
    public void searchAndFavoritesLayoutsInflateWithViewBinding() {
        Context context = themedContext();

        FragmentSearchBinding search = FragmentSearchBinding.inflate(LayoutInflater.from(context));
        assertNotNull(search.getRoot());
        assertNotNull(search.searchInput);
        assertNotNull(search.clearButton);
        assertNotNull(search.searchList);
        assertNotNull(search.emptyState);

        FragmentFavoritesBinding favorites =
                FragmentFavoritesBinding.inflate(LayoutInflater.from(context));
        assertNotNull(favorites.getRoot());
        assertNotNull(favorites.favoriteList);
        assertNotNull(favorites.emptyState);
    }

    @Test
    public void episodeItemLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        ItemEpisodeBinding binding = ItemEpisodeBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.title);
        assertNotNull(binding.feedTitle);
        assertNotNull(binding.date);
        assertNotNull(binding.duration);
        assertNotNull(binding.videoBadge);
        assertNotNull(binding.downloadState);
        assertNotNull(binding.progress);
        assertNotNull(binding.progressText);
        assertNotNull(binding.favorite);
    }

    /** Material 组件需要 Material3 主题才能正确解析。 */
    private static Context themedContext() {
        return new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                com.google.android.material.R.style.Theme_Material3_DayNight);
    }
}
