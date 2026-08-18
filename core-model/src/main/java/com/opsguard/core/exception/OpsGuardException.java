package com.opsguard.core.exception;

/**
 * 平台通用业务异常。
 * <p>用于编排链路中抛出"需要人工升级 / 参数非法"之类可读业务错误，
 * 由各 REST 控制器的异常处理器统一转成友好 JSON。
 */
public class OpsGuardException extends RuntimeException {

    /** 供升级人工等业务中断场景使用 */
    public OpsGuardException(String message) {
        super(message);
    }

    public OpsGuardException(String message, Throwable cause) {
        super(message, cause);
    }
}
