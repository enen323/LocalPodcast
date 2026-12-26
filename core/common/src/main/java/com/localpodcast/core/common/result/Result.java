package com.localpodcast.core.common.result;

/**
 * 与业务无关的最小结果包装：成功携带一个值，失败携带一个异常。
 *
 * <p>M0 骨架占位，后续 Repository 层统一使用该类型表达成功/失败。
 */
public final class Result<T> {

    private final T value;
    private final Throwable error;

    private Result(T value, Throwable error) {
        this.value = value;
        this.error = error;
    }

    public static <T> Result<T> success(T value) {
        return new Result<>(value, null);
    }

    public static <T> Result<T> failure(Throwable error) {
        if (error == null) {
            throw new IllegalArgumentException("error must not be null");
        }
        return new Result<>(null, error);
    }

    public boolean isSuccess() {
        return error == null;
    }

    public boolean isFailure() {
        return error != null;
    }

    public T getValue() {
        if (error != null) {
            throw new IllegalStateException("Result is a failure: " + error.getMessage(), error);
        }
        return value;
    }

    public Throwable getError() {
        if (error == null) {
            throw new IllegalStateException("Result is a success");
        }
        return error;
    }
}
