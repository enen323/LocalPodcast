package com.localpodcast.core.common.event;

/**
 * 一次性事件包装：LiveData 重复投递时只消费一次。
 *
 * <p>用于“添加订阅成功”“导入完成”等提示消息，避免配置变更后重复弹出。
 *
 * @param <T> 事件负载类型
 */
public final class Event<T> {

    private final T content;
    private boolean handled;

    public Event(T content) {
        this.content = content;
    }

    /** 取事件内容；已消费过则返回 null。 */
    public T consume() {
        if (handled) {
            return null;
        }
        handled = true;
        return content;
    }

    /** 事件内容（不改变消费状态）。 */
    public T peek() {
        return content;
    }

    /** 是否已被消费。 */
    public boolean isHandled() {
        return handled;
    }
}
