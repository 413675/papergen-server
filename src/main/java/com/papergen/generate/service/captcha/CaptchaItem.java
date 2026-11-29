package com.papergen.generate.service.captcha;

/**
 * 验证码答案，过期时间由 Caffeine 统一管理
 */
public record CaptchaItem(int answerX) {

}
