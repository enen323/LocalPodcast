package com.localpodcast.core.playback;

import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.model.SleepTimerOption;

/**
 * 睡眠定时器。
 *
 * <p>固定时长定时到点后触发回调（暂停播放并保留进度，定时器自动清除）；
 * “本集结束”在剧集播放结束时触发。时钟可注入，便于单测倒计时与到期行为。
 */
public final class SleepTimerController {

    private final Clock clock;
    private SleepTimerOption option = SleepTimerOption.OFF;
    private long startedAtMs;
    private long endAtMs;

    public SleepTimerController(Clock clock) {
        this.clock = clock;
    }

    /**
     * 启动定时器。
     */
    public void start(SleepTimerOption target) {
        this.option = target == null ? SleepTimerOption.OFF : target;
        if (this.option.isTimed()) {
            this.startedAtMs = clock.nowMillis();
            this.endAtMs = startedAtMs + this.option.getDurationMs();
        } else {
            this.startedAtMs = 0L;
            this.endAtMs = 0L;
        }
    }

    /** 取消定时器。 */
    public void cancel() {
        this.option = SleepTimerOption.OFF;
        this.startedAtMs = 0L;
        this.endAtMs = 0L;
    }

    /** 当前选项。 */
    public SleepTimerOption getOption() {
        return option;
    }

    /** 定时器是否处于激活状态。 */
    public boolean isActive() {
        return option != SleepTimerOption.OFF;
    }

    /**
     * 剩余时间（毫秒）。
     *
     * <p>“本集结束”没有固定剩余时间，返回 0。
     */
    public long getRemainingMs() {
        if (!option.isTimed()) {
            return 0L;
        }
        return Math.max(0L, endAtMs - clock.nowMillis());
    }

    /** 固定时长定时是否已经到期。 */
    public boolean isExpired() {
        return option.isTimed() && clock.nowMillis() >= endAtMs;
    }

    /** 定时开始时间戳。 */
    public long getStartedAtMs() {
        return startedAtMs;
    }
}
