package com.adoud.s3.scanner;

public record ConfigResult<T>(
    ConfigState state,
    T value,
    String message
) {
    public static <T> ConfigResult<T> available(T value) {
        return new ConfigResult<>(ConfigState.AVAILABLE, value, null);
    }

    public static <T> ConfigResult<T> notConfigured(String message) {
        return new ConfigResult<>(ConfigState.NOT_CONFIGURED, null, message);
    }

    public static <T> ConfigResult<T> disabledByOwnership(String message) {
        return new ConfigResult<>(ConfigState.DISABLED_BY_OWNERSHIP, null, message);
    }

    public static <T> ConfigResult<T> unsupported(String message) {
        return new ConfigResult<>(ConfigState.UNSUPPORTED, null, message);
    }

    public static <T> ConfigResult<T> accessDenied(String message) {
        return new ConfigResult<>(ConfigState.ACCESS_DENIED, null, message);
    }

    public static <T> ConfigResult<T> error(String message) {
        return new ConfigResult<>(ConfigState.ERROR, null, message);
    }
}
