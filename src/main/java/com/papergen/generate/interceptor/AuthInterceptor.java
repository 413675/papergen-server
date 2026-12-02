package com.papergen.generate.interceptor;

import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.papergen.generate.constant.AuthConstant;
import com.papergen.generate.constant.UserConstant;
import com.papergen.generate.context.PapergenContext;
import com.papergen.generate.domain.entity.SysUser;
import com.papergen.generate.service.SysUserService;
import com.papergen.generate.util.JwtUtil;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录拦截器：从 Authorization 头或 Cookie 解析 JWT，校验通过后把用户写入 PapergenContext。
 * 未携带令牌、令牌无效或账号不可用时，不拦截请求，而是回落到公共体验账号（user_id = 0），
 * 这样系统无需注册登录也能直接使用，数据统一归属到体验账号下。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private SysUserService sysUserService;

    @Value("${papergen.jwt.cookie-name:papergen_token}")
    private String cookieName;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        SysUser user = null;
        String token = resolveToken(request);
        if (StringUtils.hasText(token)) {
            try {
                DecodedJWT jwt = jwtUtil.verify(token);
                Long userId = Long.valueOf(jwt.getSubject());
                SysUser found = sysUserService.getById(userId);
                if (found != null && Integer.valueOf(UserConstant.STATUS_ENABLED).equals(found.getStatus())) {
                    user = found;
                }
            } catch (JWTVerificationException | IllegalArgumentException e) {
                // 令牌无效按未登录处理，继续回落到体验账号
            }
        }

        PapergenContext.set(user != null ? user : guestUser());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        PapergenContext.clear();
    }

    /**
     * 公共体验账号：不落库校验，直接构造内存对象，保证未登录请求也有稳定的 user_id = 0
     */
    private SysUser guestUser() {
        SysUser guest = new SysUser();
        guest.setSysUserId(UserConstant.GUEST_USER_ID);
        guest.setUsername(UserConstant.GUEST_USERNAME);
        guest.setDisplayName(UserConstant.GUEST_DISPLAY_NAME);
        guest.setRole(UserConstant.DEFAULT_ROLE);
        guest.setStatus(UserConstant.STATUS_ENABLED);
        return guest;
    }


    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith(AuthConstant.BEARER_PREFIX)) {
            return header.substring(AuthConstant.BEARER_PREFIX.length()).trim();
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (cookieName.equals(cookie.getName()) && StringUtils.hasText(cookie.getValue())) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }
}
