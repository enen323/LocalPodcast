package com.localpodcast.feature.player;

import android.content.Context;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.core.model.PlaybackSpeed;
import com.localpodcast.core.model.SleepTimerOption;

import java.util.ArrayList;
import java.util.List;

/**
 * 播放器页的设置对话框。
 *
 * <p>集中处理倍速、睡眠定时、字幕与播放增强（全局设置 + 每订阅覆盖）的选项收集，
 * 最终以领域模型回调给 ViewModel，避免界面层直接拼装设置值。
 */
public final class PlayerSettingsDialogs {

    /** 跳过时长可选值（秒）。 */
    private static final int[] SKIP_SECONDS = {0, 15, 30, 60, 120};

    /** 音量增强可选值（dB）。 */
    private static final int[] VOLUME_BOOST_DB = {0, 3, 6};

    /** 暂停后自动回退可选值（秒）。 */
    private static final int[] RESUME_BACK_SECONDS = {0, 5, 10, 15, 30};

    private PlayerSettingsDialogs() {
    }

    /** 倍速选择回调。 */
    public interface SpeedCallback {

        /** 用户选择的倍速。 */
        void onSpeedSelected(float speed);
    }

    /** 睡眠定时选择回调。 */
    public interface SleepTimerCallback {

        /** 用户选择的定时选项；关闭时为 {@link SleepTimerOption#OFF}。 */
        void onSleepTimerSelected(SleepTimerOption option);
    }

    /** 字幕操作回调。 */
    public interface SubtitleCallback {

        /** 字幕开关变化。 */
        void onSubtitlesToggled(boolean enabled);

        /** 用户选择本地字幕文件。 */
        void onPickLocalSubtitle();
    }

    /** 播放增强变更回调。 */
    public interface EnhancementsCallback {

        /** 全局播放增强设置变化。 */
        void onGlobalChanged(PlaybackEnhancements enhancements);

        /** 每订阅播放偏好覆盖变化。 */
        void onFeedChanged(PlaybackPreferences preferences);

        /** 播放场景变化。 */
        default void onSceneChanged(PlaybackScene scene) {
        }
    }

    /**
     * 倍速选择对话框。
     *
     * @param current  当前倍速
     * @param callback 选择回调
     */
    public static void showSpeed(Context context, float current, SpeedCallback callback) {
        List<Float> presets = PlaybackSpeed.presets();
        String[] labels = new String[presets.size()];
        int checked = 0;
        for (int i = 0; i < presets.size(); i++) {
            labels[i] = PlaybackSpeed.label(presets.get(i));
            if (Math.abs(presets.get(i) - current) < 0.0001f) {
                checked = i;
            }
        }
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.feature_player_speed_dialog_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (callback != null) {
                        callback.onSpeedSelected(presets.get(which));
                    }
                })
                .setNegativeButton(R.string.feature_player_option_off, null)
                .show();
    }

    /**
     * 睡眠定时选择对话框。
     *
     * @param current  当前选项
     * @param callback 选择回调
     */
    public static void showSleepTimer(Context context, SleepTimerOption current,
                                      SleepTimerCallback callback) {
        SleepTimerOption[] options = SleepTimerOption.values();
        String[] labels = new String[options.length];
        int checked = 0;
        for (int i = 0; i < options.length; i++) {
            labels[i] = sleepTimerLabel(context, options[i]);
            if (options[i] == current) {
                checked = i;
            }
        }
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.feature_player_sleep_timer_dialog_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (callback != null) {
                        callback.onSleepTimerSelected(options[which]);
                    }
                })
                .show();
    }

    /**
     * 字幕操作对话框：开关字幕与选择本地字幕文件。
     *
     * @param hasSubtitles 是否存在可用字幕
     * @param enabled      字幕开关状态
     * @param callback     回调
     */
    public static void showSubtitles(Context context, boolean hasSubtitles, boolean enabled,
                                     SubtitleCallback callback) {
        List<String> labels = new ArrayList<>();
        List<Integer> actions = new ArrayList<>();
        if (hasSubtitles) {
            labels.add(context.getString(enabled
                    ? R.string.feature_player_subtitles_off
                    : R.string.feature_player_subtitles_on));
            actions.add(0);
        }
        labels.add(context.getString(R.string.feature_player_subtitles_pick));
        actions.add(1);
        if (!hasSubtitles) {
            labels.add(0, context.getString(R.string.feature_player_subtitles_unavailable));
            actions.add(0, 2);
        }
        String[] items = labels.toArray(new String[0]);
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.feature_player_subtitles)
                .setItems(items, (dialog, which) -> {
                    int action = actions.get(which);
                    if (callback == null) {
                        return;
                    }
                    if (action == 0) {
                        callback.onSubtitlesToggled(!enabled);
                    } else if (action == 1) {
                        callback.onPickLocalSubtitle();
                    }
                })
                .show();
    }

    /**
     * 播放增强对话框：全局设置与每订阅覆盖。
     *
     * @param context  上下文
     * @param global   当前全局设置
     * @param feed     当前订阅覆盖
     * @param callback 变更回调
     */
    public static void showEnhancements(Context context, PlaybackEnhancements global,
                                        PlaybackPreferences feed, EnhancementsCallback callback) {
        showEnhancements(context, PlaybackScene.NONE, global, feed, callback);
    }

    /**
     * 播放增强对话框（带当前播放场景）。
     *
     * @param context  上下文
     * @param scene    当前播放场景
     * @param global   当前全局设置
     * @param feed     当前订阅覆盖
     * @param callback 变更回调
     */
    public static void showEnhancements(Context context, PlaybackScene scene,
                                        PlaybackEnhancements global,
                                        PlaybackPreferences feed, EnhancementsCallback callback) {
        PlaybackEnhancements currentGlobal = global == null
                ? PlaybackEnhancements.defaults() : global;
        PlaybackPreferences currentFeed = feed == null
                ? PlaybackPreferences.followGlobal() : feed;
        PlaybackScene currentScene = PlaybackScene.normalize(scene);
        List<String> labels = new ArrayList<>();
        List<Integer> actions = new ArrayList<>();

        labels.add(context.getString(R.string.feature_player_scene)
                + "：" + sceneLabel(context, currentScene));
        actions.add(11);
        labels.add(context.getString(R.string.feature_player_enhancement_default_speed)
                + "：" + PlaybackSpeed.label(currentGlobal.getDefaultSpeed()));
        actions.add(0);
        labels.add(context.getString(R.string.feature_player_enhancement_skip_intro)
                + "：" + secondsLabel(context, currentGlobal.getSkipIntroMs()));
        actions.add(1);
        labels.add(context.getString(R.string.feature_player_enhancement_skip_outro)
                + "：" + secondsLabel(context, currentGlobal.getSkipOutroMs()));
        actions.add(2);
        labels.add(context.getString(R.string.feature_player_enhancement_skip_silence)
                + "：" + context.getString(currentGlobal.isSkipSilence()
                ? R.string.feature_player_option_on : R.string.feature_player_option_off));
        actions.add(3);
        labels.add(context.getString(R.string.feature_player_enhancement_volume_boost)
                + "：" + context.getString(R.string.feature_player_enhancement_db,
                currentGlobal.getVolumeBoostDb()));
        actions.add(4);
        labels.add(context.getString(R.string.feature_player_enhancement_resume_back)
                + "：" + secondsLabel(context, currentGlobal.getResumeAfterPauseMs()));
        actions.add(5);

        labels.add(context.getString(R.string.feature_player_feed_preferences)
                + "：" + context.getString(R.string.feature_player_enhancement_default_speed)
                + " " + feedSpeedLabel(currentFeed.getPlaybackSpeedOverride()));
        actions.add(6);
        labels.add(context.getString(R.string.feature_player_feed_preferences)
                + "：" + context.getString(R.string.feature_player_enhancement_skip_intro)
                + " " + feedSecondsLabel(context, currentFeed.getSkipIntroMs()));
        actions.add(7);
        labels.add(context.getString(R.string.feature_player_feed_preferences)
                + "：" + context.getString(R.string.feature_player_enhancement_skip_outro)
                + " " + feedSecondsLabel(context, currentFeed.getSkipOutroMs()));
        actions.add(8);
        labels.add(context.getString(R.string.feature_player_feed_preferences)
                + "：" + context.getString(R.string.feature_player_enhancement_skip_silence)
                + " " + feedToggleLabel(context, currentFeed.getSkipSilenceOverride()));
        actions.add(9);
        labels.add(context.getString(R.string.feature_player_feed_preferences)
                + "：" + context.getString(R.string.feature_player_enhancement_volume_boost)
                + " " + feedVolumeLabel(context, currentFeed.getVolumeBoostDbOverride()));
        actions.add(10);

        String[] items = labels.toArray(new String[0]);
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.feature_player_enhancements_title)
                .setItems(items, (dialog, which) -> {
                    int action = actions.get(which);
                    dialog.dismiss();
                    handleEnhancementAction(context, action, currentScene, currentGlobal, currentFeed,
                            callback);
                })
                .show();
    }

    /** 处理播放增强项的选择。 */
    private static void handleEnhancementAction(Context context, int action,
                                                PlaybackScene scene,
                                                PlaybackEnhancements global,
                                                PlaybackPreferences feed,
                                                EnhancementsCallback callback) {
        if (callback == null) {
            return;
        }
        switch (action) {
            case 11:
                showScene(context, scene, callback::onSceneChanged);
                break;
            case 0:
                showSpeed(context, global.getDefaultSpeed(), speed -> callback.onGlobalChanged(
                        copyGlobal(global, speed, global.getSkipIntroMs(), global.getSkipOutroMs(),
                                global.isSkipSilence(), global.getVolumeBoostDb(),
                                global.getResumeAfterPauseMs())));
                break;
            case 1:
                showSeconds(context, SKIP_SECONDS, global.getSkipIntroMs(),
                        seconds -> callback.onGlobalChanged(copyGlobal(global,
                                global.getDefaultSpeed(), seconds, global.getSkipOutroMs(),
                                global.isSkipSilence(), global.getVolumeBoostDb(),
                                global.getResumeAfterPauseMs())));
                break;
            case 2:
                showSeconds(context, SKIP_SECONDS, global.getSkipOutroMs(),
                        seconds -> callback.onGlobalChanged(copyGlobal(global,
                                global.getDefaultSpeed(), global.getSkipIntroMs(), seconds,
                                global.isSkipSilence(), global.getVolumeBoostDb(),
                                global.getResumeAfterPauseMs())));
                break;
            case 3:
                callback.onGlobalChanged(copyGlobal(global, global.getDefaultSpeed(),
                        global.getSkipIntroMs(), global.getSkipOutroMs(),
                        !global.isSkipSilence(), global.getVolumeBoostDb(),
                        global.getResumeAfterPauseMs()));
                break;
            case 4:
                showLevels(context, VOLUME_BOOST_DB, global.getVolumeBoostDb(),
                        "dB", level -> callback.onGlobalChanged(copyGlobal(global,
                                global.getDefaultSpeed(), global.getSkipIntroMs(),
                                global.getSkipOutroMs(), global.isSkipSilence(), level,
                                global.getResumeAfterPauseMs())));
                break;
            case 5:
                showSeconds(context, RESUME_BACK_SECONDS, global.getResumeAfterPauseMs(),
                        seconds -> callback.onGlobalChanged(copyGlobal(global,
                                global.getDefaultSpeed(), global.getSkipIntroMs(),
                                global.getSkipOutroMs(), global.isSkipSilence(),
                                global.getVolumeBoostDb(), seconds)));
                break;
            case 6:
                showSpeed(context, feed.getPlaybackSpeedOverride() == null
                                ? global.getDefaultSpeed() : feed.getPlaybackSpeedOverride(),
                        speed -> callback.onFeedChanged(new PlaybackPreferences(
                                speed, feed.getSkipIntroMs(), feed.getSkipOutroMs(),
                                feed.getSkipSilenceOverride(), feed.getVolumeBoostDbOverride())));
                break;
            case 7:
                showSeconds(context, SKIP_SECONDS,
                        feed.getSkipIntroMs() == null ? 0 : feed.getSkipIntroMs().intValue(),
                        seconds -> callback.onFeedChanged(new PlaybackPreferences(
                                feed.getPlaybackSpeedOverride(),
                                seconds < 0 ? null : Long.valueOf(seconds),
                                feed.getSkipOutroMs(), feed.getSkipSilenceOverride(),
                                feed.getVolumeBoostDbOverride())),
                        true);
                break;
            case 8:
                showSeconds(context, SKIP_SECONDS,
                        feed.getSkipOutroMs() == null ? 0 : feed.getSkipOutroMs().intValue(),
                        seconds -> callback.onFeedChanged(new PlaybackPreferences(
                                feed.getPlaybackSpeedOverride(), feed.getSkipIntroMs(),
                                seconds < 0 ? null : Long.valueOf(seconds),
                                feed.getSkipSilenceOverride(), feed.getVolumeBoostDbOverride())),
                        true);
                break;
            case 9:
                showFollowGlobalToggle(context, feed.getSkipSilenceOverride(),
                        value -> callback.onFeedChanged(new PlaybackPreferences(
                                feed.getPlaybackSpeedOverride(), feed.getSkipIntroMs(),
                                feed.getSkipOutroMs(), value, feed.getVolumeBoostDbOverride())));
                break;
            case 10:
                showFollowGlobalLevels(context, feed.getVolumeBoostDbOverride(), VOLUME_BOOST_DB,
                        "dB", value -> callback.onFeedChanged(new PlaybackPreferences(
                                feed.getPlaybackSpeedOverride(), feed.getSkipIntroMs(),
                                feed.getSkipOutroMs(), feed.getSkipSilenceOverride(), value)));
                break;
            default:
                break;
        }
    }

    /** 秒数选择对话框。 */
    private static void showSeconds(Context context, int[] options, int currentMs,
                                    SecondsCallback callback) {
        showSeconds(context, options, currentMs, callback, false);
    }

    /**
     * 秒数选择对话框。
     *
     * @param allowFollowGlobal 是否提供“跟随全局”选项；提供时回调可能收到 -1
     */
    private static void showSeconds(Context context, int[] options, int currentMs,
                                    SecondsCallback callback, boolean allowFollowGlobal) {
        List<String> labels = new ArrayList<>();
        List<Integer> values = new ArrayList<>();
        if (allowFollowGlobal) {
            labels.add(context.getString(R.string.feature_player_option_follow_global));
            values.add(-1);
        }
        for (int option : options) {
            labels.add(context.getString(R.string.feature_player_enhancement_seconds, option));
            values.add(option * 1000);
        }
        new MaterialAlertDialogBuilder(context)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    dialog.dismiss();
                    if (callback != null) {
                        callback.onSecondsSelected(values.get(which));
                    }
                })
                .show();
    }

    /** 档位选择对话框（带单位）。 */
    private static void showLevels(Context context, int[] options, int current, String unit,
                                   LevelCallback callback) {
        List<String> labels = new ArrayList<>();
        for (int option : options) {
            labels.add(option + " " + unit);
        }
        new MaterialAlertDialogBuilder(context)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    dialog.dismiss();
                    if (callback != null) {
                        callback.onLevelSelected(options[which]);
                    }
                })
                .show();
    }

    /** “跟随全局 / 开启 / 关闭”选择对话框。 */
    private static void showFollowGlobalToggle(Context context, Boolean current,
                                               FollowGlobalToggleCallback callback) {
        String follow = context.getString(R.string.feature_player_option_follow_global);
        String on = context.getString(R.string.feature_player_option_on);
        String off = context.getString(R.string.feature_player_option_off);
        String[] labels = {follow, on, off};
        new MaterialAlertDialogBuilder(context)
                .setItems(labels, (dialog, which) -> {
                    dialog.dismiss();
                    if (callback == null) {
                        return;
                    }
                    if (which == 0) {
                        callback.onToggleSelected(null);
                    } else {
                        callback.onToggleSelected(Boolean.valueOf(which == 1));
                    }
                })
                .show();
    }

    /** “跟随全局 + 档位”选择对话框。 */
    private static void showFollowGlobalLevels(Context context, Integer current, int[] options,
                                               String unit, FollowGlobalLevelCallback callback) {
        List<String> labels = new ArrayList<>();
        List<Integer> values = new ArrayList<>();
        labels.add(context.getString(R.string.feature_player_option_follow_global));
        values.add(-1);
        for (int option : options) {
            labels.add(option + " " + unit);
            values.add(option);
        }
        new MaterialAlertDialogBuilder(context)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    dialog.dismiss();
                    if (callback == null) {
                        return;
                    }
                    int value = values.get(which);
                    callback.onLevelSelected(value < 0 ? null : Integer.valueOf(value));
                })
                .show();
    }

    private static PlaybackEnhancements copyGlobal(PlaybackEnhancements source, float speed,
                                                   int skipIntro, int skipOutro, boolean skipSilence,
                                                   int volumeBoost, int resumeBack) {
        return new PlaybackEnhancements(speed, skipIntro, skipOutro, skipSilence, volumeBoost,
                resumeBack);
    }

    private static String secondsLabel(Context context, int millis) {
        if (millis <= 0) {
            return context.getString(R.string.feature_player_option_off);
        }
        return context.getString(R.string.feature_player_enhancement_seconds, millis / 1000);
    }

    private static String feedSecondsLabel(Context context, Long millis) {
        if (millis == null) {
            return context.getString(R.string.feature_player_option_follow_global);
        }
        return secondsLabel(context, millis.intValue());
    }

    private static String feedSpeedLabel(Float speed) {
        if (speed == null) {
            return "—";
        }
        return PlaybackSpeed.label(speed.floatValue());
    }

    private static String feedToggleLabel(Context context, Boolean value) {
        if (value == null) {
            return context.getString(R.string.feature_player_option_follow_global);
        }
        return context.getString(value.booleanValue()
                ? R.string.feature_player_option_on : R.string.feature_player_option_off);
    }

    private static String feedVolumeLabel(Context context, Integer value) {
        if (value == null) {
            return context.getString(R.string.feature_player_option_follow_global);
        }
        return context.getString(R.string.feature_player_enhancement_db, value.intValue());
    }

    /** 播放场景选择对话框。 */
    private static void showScene(Context context, PlaybackScene current, SceneCallback callback) {
        PlaybackScene[] scenes = PlaybackScene.values();
        String[] labels = new String[scenes.length];
        int checked = 0;
        for (int i = 0; i < scenes.length; i++) {
            labels[i] = sceneOptionLabel(context, scenes[i]);
            if (scenes[i] == current) {
                checked = i;
            }
        }
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.feature_player_scene_dialog_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (callback != null) {
                        callback.onSceneSelected(scenes[which]);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** 播放场景短标签。 */
    public static String sceneLabel(Context context, PlaybackScene scene) {
        PlaybackScene target = PlaybackScene.normalize(scene);
        switch (target) {
            case COMMUTE:
                return context.getString(R.string.feature_player_scene_commute);
            case BEDSIDE:
                return context.getString(R.string.feature_player_scene_bedside);
            case WORKOUT:
                return context.getString(R.string.feature_player_scene_workout);
            default:
                return context.getString(R.string.feature_player_scene_none);
        }
    }

    /** 播放场景选项标签（含参数摘要）。 */
    public static String sceneOptionLabel(Context context, PlaybackScene scene) {
        PlaybackScene target = PlaybackScene.normalize(scene);
        switch (target) {
            case COMMUTE:
                return context.getString(R.string.feature_player_scene_option_commute);
            case BEDSIDE:
                return context.getString(R.string.feature_player_scene_option_bedside);
            case WORKOUT:
                return context.getString(R.string.feature_player_scene_option_workout);
            default:
                return context.getString(R.string.feature_player_scene_option_none);
        }
    }

    /** 播放场景选择回调。 */
    private interface SceneCallback {
        void onSceneSelected(PlaybackScene scene);
    }

    /** 睡眠定时选项标签。 */
    public static String sleepTimerLabel(Context context, SleepTimerOption option) {
        if (option == null || option == SleepTimerOption.OFF) {
            return context.getString(R.string.feature_player_option_off);
        }
        if (option.isEndOfEpisode()) {
            return context.getString(R.string.feature_player_sleep_timer_end_of_episode);
        }
        return context.getString(R.string.feature_player_enhancement_seconds,
                option.getDurationMs() / 60000L);
    }

    /** 秒数选择回调。 */
    private interface SecondsCallback {

        /** 用户选择的秒数（毫秒）；“跟随全局”时为 -1。 */
        void onSecondsSelected(int millis);
    }

    /** 档位选择回调。 */
    private interface LevelCallback {

        /** 用户选择的档位。 */
        void onLevelSelected(int level);
    }

    /** 跟随全局开关回调。 */
    private interface FollowGlobalToggleCallback {

        /** 用户选择的开关值；null 表示跟随全局。 */
        void onToggleSelected(Boolean value);
    }

    /** 跟随全局档位回调。 */
    private interface FollowGlobalLevelCallback {

        /** 用户选择的档位；null 表示跟随全局。 */
        void onLevelSelected(Integer value);
    }
}
