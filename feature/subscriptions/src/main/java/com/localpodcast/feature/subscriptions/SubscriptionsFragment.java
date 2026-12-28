package com.localpodcast.feature.subscriptions;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.chip.Chip;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.FeedSummary;
import com.localpodcast.feature.subscriptions.databinding.FragmentSubscriptionsBinding;

import java.util.ArrayList;
import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 订阅首页：订阅列表、分类筛选、添加订阅、取消订阅、OPML 导入导出与刷新。
 */
@AndroidEntryPoint
public class SubscriptionsFragment extends Fragment implements SubscriptionAdapter.Listener {

    private FragmentSubscriptionsBinding binding;
    private SubscriptionsViewModel viewModel;
    private SubscriptionAdapter adapter;
    private ActivityResultLauncher<String[]> importLauncher;
    private String renderedCategorySignature = "";
    private Menu optionsMenu;
    private boolean discoverAvailable;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        importLauncher = registerForActivityResult(new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null && viewModel != null) {
                        viewModel.importOpml(uri);
                    }
                });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSubscriptionsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        adapter = new SubscriptionAdapter(this);
        binding.feedList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.feedList.setAdapter(adapter);

        viewModel = new ViewModelProvider(this).get(SubscriptionsViewModel.class);
        viewModel.getUiState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            String message = event == null ? null : event.consume();
            if (message != null && binding != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
            }
        });
        viewModel.getExportResults().observe(getViewLifecycleOwner(), event -> {
            OpmlExportOutcome outcome = event == null ? null : event.consume();
            if (outcome != null) {
                shareOpml(outcome);
            }
        });

        binding.swipeRefresh.setOnRefreshListener(() -> viewModel.refreshAll());
        binding.errorRetry.setOnClickListener(v -> viewModel.refreshAll());
        binding.addFab.setOnClickListener(v -> showAddSubscriptionDialog());
        binding.emptyAdd.setOnClickListener(v -> showAddSubscriptionDialog());
        binding.emptyImport.setOnClickListener(v -> launchImport());

        requireActivity().addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
                inflater.inflate(R.menu.subscriptions_menu, menu);
                optionsMenu = menu;
                updateDiscoverMenuItem();
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                int id = menuItem.getItemId();
                if (id == R.id.action_discover) {
                    AppNavigator navigator = getNavigator();
                    if (navigator != null) {
                        navigator.openDiscover();
                    }
                    return true;
                }
                if (id == R.id.action_refresh_all) {
                    viewModel.refreshAll();
                    return true;
                }
                if (id == R.id.action_import_opml) {
                    launchImport();
                    return true;
                }
                if (id == R.id.action_export_opml) {
                    viewModel.exportOpml();
                    return true;
                }
                if (id == R.id.action_manage_categories) {
                    showManageCategoriesDialog();
                    return true;
                }
                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewModel != null) {
            viewModel.refreshDiscoverAvailability();
        }
    }

    @Override
    public void onDestroyView() {
        binding = null;
        optionsMenu = null;
        super.onDestroyView();
    }

    // ------------------------------------------------------------ 列表交互

    @Override
    public void onFeedClicked(SubscriptionItemUi item) {
        AppNavigator navigator = getNavigator();
        if (navigator != null) {
            navigator.openFeedDetail(item.getFeedId());
        }
    }

    @Override
    public void onRefreshClicked(SubscriptionItemUi item) {
        viewModel.refreshFeed(item.getFeedId());
    }

    @Override
    public void onManageSourcesClicked(SubscriptionItemUi item) {
        onFeedClicked(item);
    }

    @Override
    public void onRemoveClicked(SubscriptionItemUi item) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_subscriptions_unsubscribe_title)
                .setMessage(R.string.feature_subscriptions_unsubscribe_message)
                .setNegativeButton(R.string.feature_subscriptions_cancel, null)
                .setPositiveButton(R.string.feature_subscriptions_unsubscribe,
                        (dialog, which) -> viewModel.unsubscribe(item.getFeedId()))
                .show();
    }

    // ------------------------------------------------------------ 状态渲染

    private void render(SubscriptionsUiState state) {
        if (binding == null || state == null) {
            return;
        }
        discoverAvailable = state.isDiscoverAvailable();
        updateDiscoverMenuItem();
        binding.swipeRefresh.setRefreshing(state.isRefreshing());
        List<SubscriptionItemUi> items = new ArrayList<>();
        for (FeedSummary summary : state.getVisibleFeeds()) {
            items.add(SubscriptionItemUi.from(summary));
        }
        adapter.submitList(items);

        boolean empty = state.isEmpty() || state.isFilteredEmpty();
        binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.feedList.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (state.isEmpty()) {
            binding.emptyTitle.setText(R.string.feature_subscriptions_empty_title);
            binding.emptyMessage.setText(R.string.feature_subscriptions_empty_message);
        } else if (state.isFilteredEmpty()) {
            binding.emptyTitle.setText(R.string.feature_subscriptions_empty_filtered);
            binding.emptyMessage.setText("");
        }

        if (state.getErrorMessage() == null || state.getErrorMessage().isEmpty()) {
            binding.errorContainer.setVisibility(View.GONE);
        } else {
            binding.errorContainer.setVisibility(View.VISIBLE);
            binding.errorMessage.setText(state.getErrorMessage());
        }
        renderCategories(state);
    }

    private void renderCategories(SubscriptionsUiState state) {
        StringBuilder signature = new StringBuilder();
        for (Category category : state.getCategories()) {
            signature.append(category.name).append(':').append(category.feedCount).append(';');
        }
        signature.append('|').append(state.getSelectedCategory());
        if (signature.toString().equals(renderedCategorySignature)) {
            return;
        }
        renderedCategorySignature = signature.toString();
        binding.categoryChips.removeAllViews();
        addCategoryChip(getString(R.string.feature_subscriptions_category_all), null,
                state.getSelectedCategory() == null);
        for (Category category : state.getCategories()) {
            addCategoryChip(category.name + " (" + category.feedCount + ")", category.name,
                    category.name.equals(state.getSelectedCategory()));
        }
    }

    private void addCategoryChip(String label, String category, boolean checked) {
        Chip chip = new Chip(requireContext());
        chip.setText(label);
        chip.setCheckable(true);
        chip.setChecked(checked);
        chip.setOnClickListener(v -> viewModel.selectCategory(category));
        binding.categoryChips.addView(chip);
    }

    // ------------------------------------------------------------ 操作入口

    private void showAddSubscriptionDialog() {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_add_subscription, null, false);
        TextInputEditText input = dialogView.findViewById(R.id.url_input);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_subscriptions_add_title)
                .setView(dialogView)
                .setNegativeButton(R.string.feature_subscriptions_cancel, null)
                .setPositiveButton(R.string.feature_subscriptions_confirm, null)
                .create();
        dialog.setOnShowListener(shown -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String url = input.getText() == null ? "" : input.getText().toString();
                    if (url.trim().isEmpty()) {
                        input.setError(getString(R.string.feature_subscriptions_url_empty));
                        return;
                    }
                    viewModel.addSubscription(url);
                    dialog.dismiss();
                }));
        dialog.show();
    }

    /** 分类管理：新建、排序、重命名与删除自定义分类（源分类不受影响）。 */
    private void showManageCategoriesDialog() {
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (24 * getResources().getDisplayMetrics().density);
        container.setPadding(padding, 0, padding, 0);

        TextInputEditText input = new TextInputEditText(requireContext());
        input.setHint(R.string.feature_categories_name_hint);
        container.addView(input);

        Button addButton = new Button(requireContext());
        addButton.setText(R.string.feature_categories_create);
        container.addView(addButton);

        LinearLayout rows = new LinearLayout(requireContext());
        rows.setOrientation(LinearLayout.VERTICAL);
        container.addView(rows);

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_categories_manage)
                .setView(container)
                .setNegativeButton(R.string.feature_categories_close, null)
                .create();
        dialog.setOnDismissListener(d ->
                viewModel.observeCustomCategories().removeObservers(getViewLifecycleOwner()));
        addButton.setOnClickListener(v -> {
            String name = input.getText() == null ? "" : input.getText().toString().trim();
            if (!name.isEmpty()) {
                viewModel.createCustomCategory(name);
                input.setText("");
            }
        });
        viewModel.observeCustomCategories().observe(getViewLifecycleOwner(),
                names -> renderCategoryRows(rows, names == null ? new ArrayList<>() : names));
        dialog.show();
    }

    private void renderCategoryRows(LinearLayout rows, List<String> names) {
        rows.removeAllViews();
        if (names.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText(R.string.feature_categories_empty);
            empty.setPadding(0, 16, 0, 16);
            rows.addView(empty);
            return;
        }
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView label = new TextView(requireContext());
            label.setText(name);
            label.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(label);
            row.addView(smallButton(R.string.feature_categories_move_up,
                    v -> viewModel.moveCustomCategory(name, -1)));
            row.addView(smallButton(R.string.feature_categories_move_down,
                    v -> viewModel.moveCustomCategory(name, 1)));
            row.addView(smallButton(R.string.feature_categories_rename,
                    v -> showRenameCategoryDialog(name)));
            row.addView(smallButton(R.string.feature_categories_delete,
                    v -> viewModel.deleteCustomCategory(name)));
            rows.addView(row);
        }
    }

    private Button smallButton(int textRes, View.OnClickListener listener) {
        Button button = new Button(requireContext());
        button.setText(textRes);
        button.setMinWidth(0);
        button.setPadding(8, 0, 8, 0);
        button.setOnClickListener(listener);
        return button;
    }

    private void showRenameCategoryDialog(String oldName) {
        TextInputEditText input = new TextInputEditText(requireContext());
        input.setText(oldName);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_categories_rename)
                .setView(input)
                .setNegativeButton(R.string.feature_subscriptions_cancel, null)
                .setPositiveButton(R.string.feature_subscriptions_confirm,
                        (dialog, which) -> viewModel.renameCustomCategory(
                                oldName, input.getText() == null ? "" : input.getText().toString()))
                .show();
    }

    private void launchImport() {
        importLauncher.launch(new String[]{"text/xml", "application/xml", "text/x-opml", "*/*"});
    }

    private void shareOpml(OpmlExportOutcome outcome) {
        if (binding == null) {
            return;
        }
        try {
            Uri uri = OpmlShare.uriForFile(requireContext(), outcome.getFile());
            Intent intent = OpmlShare.createShareIntent(requireContext(), uri);
            startActivity(Intent.createChooser(intent,
                    getString(R.string.feature_subscriptions_share_title)));
        } catch (RuntimeException e) {
            Snackbar.make(binding.getRoot(), R.string.feature_subscriptions_opml_export_failed,
                    Snackbar.LENGTH_LONG).show();
        }
    }

    /** 离线或关闭发现时隐藏入口菜单项。 */
    private void updateDiscoverMenuItem() {
        if (optionsMenu == null) {
            return;
        }
        MenuItem item = optionsMenu.findItem(R.id.action_discover);
        if (item != null) {
            item.setVisible(discoverAvailable);
        }
    }

    private AppNavigator getNavigator() {
        if (getActivity() instanceof AppNavigator) {
            return (AppNavigator) getActivity();
        }
        return null;
    }
}
