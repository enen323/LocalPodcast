package com.localpodcast.app;

import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.localpodcast.app.databinding.ActivityMainBinding;
import com.localpodcast.core.common.navigation.AppNavigator;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 唯一的 Activity，承载 Navigation 图与底部导航。
 *
 * <p>底部导航连接订阅、剧集、收藏、下载与统计；设置与播放器通过工具栏菜单进入。
 * 跨页面跳转由本 Activity 实现 {@link AppNavigator} 契约完成，功能模块之间不互相依赖。
 */
@AndroidEntryPoint
public class MainActivity extends AppCompatActivity implements AppNavigator {

    /** 订阅 id 参数名。 */
    public static final String ARG_FEED_ID = "feedId";

    /** 剧集 id 参数名。 */
    public static final String ARG_EPISODE_ID = "episodeId";

    /** 播放位置参数名（毫秒）。 */
    public static final String ARG_POSITION_MS = "positionMs";

    private ActivityMainBinding binding;
    private NavController navController;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment != null) {
            navController = navHostFragment.getNavController();
            NavigationUI.setupWithNavController(binding.bottomNavigation, navController);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_settings) {
            if (navController != null) {
                navController.navigate(R.id.settingsFragment);
            }
            return true;
        }
        if (item.getItemId() == R.id.action_search) {
            openSearch();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void openFeedDetail(long feedId) {
        Bundle args = new Bundle();
        args.putLong(ARG_FEED_ID, feedId);
        navigate(R.id.feedDetailFragment, args);
    }

    @Override
    public void openEpisodeDetail(long episodeId) {
        Bundle args = new Bundle();
        args.putLong(ARG_EPISODE_ID, episodeId);
        navigate(R.id.episodeDetailFragment, args);
    }

    @Override
    public void openSearch() {
        navigate(R.id.searchFragment, null);
    }

    @Override
    public void openFavorites() {
        navigate(R.id.favoritesFragment, null);
    }

    @Override
    public void openPlayer(long episodeId, long positionMs) {
        Bundle args = new Bundle();
        args.putLong(ARG_EPISODE_ID, episodeId);
        args.putLong(ARG_POSITION_MS, positionMs);
        navigate(R.id.playerFragment, args);
    }

    @Override
    public void openSettings() {
        navigate(R.id.settingsFragment, null);
    }

    private void navigate(int destinationId, Bundle args) {
        if (navController == null) {
            return;
        }
        if (args == null) {
            navController.navigate(destinationId);
        } else {
            navController.navigate(destinationId, args);
        }
    }
}
