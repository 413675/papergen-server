package com.papergen.generate.constant;

/**
 * 认证相关常量
 */
public final class AuthConstant {

    /**
     * Authorization 请求头的 Bearer 前缀
     */
    public static final String BEARER_PREFIX = "Bearer ";

    /**
     * 匿名访客标识请求头：每个浏览器一个 UUID，用于隔离未登录用户的数据
     */
    public static final String GUEST_ID_HEADER = "X-Guest-Id";

    private AuthConstant() {
    }
}
