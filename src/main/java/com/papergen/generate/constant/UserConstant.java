package com.papergen.generate.constant;

/**
 * 用户相关常量
 */
public final class UserConstant {

    /**
     * 注册时的默认角色
     */
    public static final String DEFAULT_ROLE = "user";

    /**
     * 账号状态：正常
     */
    public static final int STATUS_ENABLED = 1;

    /**
     * 公共体验账号 ID：未登录时默认使用，所有游客数据都归属到该账号
     */
    public static final Long GUEST_USER_ID = 0L;

    /**
     * 公共体验账号登录名
     */
    public static final String GUEST_USERNAME = "guest";

    /**
     * 公共体验账号显示名称
     */
    public static final String GUEST_DISPLAY_NAME = "公共体验账号";

    private UserConstant() {
    }
}
