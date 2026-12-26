package com.localpodcast.core.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 播放倍速档位。
 *
 * <p>倍速范围 0.5x–3.0x，提供固定档位集合；调整后立即作用于当前播放且不中断，
 * 音调保持 1.0（不变调）。
 */
public final class PlaybackSpeed {

    /** 默认倍速。 */
    public static final float DEFAULT = 1.0f;

    /** 最小倍速。 */
    public static final float MIN = 0.5f;

    /** 最大倍速。 */
    public static final float MAX = 3.0f;

    /** 档位集合（升序）。 */
    public static final List<Float> PRESETS = Collections.unmodifiableList(Arrays.asList(
            0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f));

    private PlaybackSpeed() {
    }

    /**
     * 归一化倍速：越界截断到 [0.5, 3.0]，并吸附到最近的档位。
     */
    public static float normalize(float speed) {
        if (Float.isNaN(speed) || speed <= 0f) {
            return DEFAULT;
        }
        float clamped = Math.max(MIN, Math.min(MAX, speed));
        float best = PRESETS.get(0);
        float bestDistance = Math.abs(clamped - best);
        for (Float preset : PRESETS) {
            float distance = Math.abs(clamped - preset);
            if (distance < bestDistance) {
                best = preset;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** 是否为受支持的档位。 */
    public static boolean isPreset(float speed) {
        for (Float preset : PRESETS) {
            if (Math.abs(preset - speed) < 0.0001f) {
                return true;
            }
        }
        return false;
    }

    /** 档位列表（升序）。 */
    public static List<Float> presets() {
        return new ArrayList<>(PRESETS);
    }

    /** 档位的中文标签，例如“1.25x”。 */
    public static String label(float speed) {
        if (Math.abs(speed - Math.round(speed)) < 0.0001f) {
            return String.valueOf((int) Math.round(speed)) + "x";
        }
        return String.valueOf(speed) + "x";
    }
}
