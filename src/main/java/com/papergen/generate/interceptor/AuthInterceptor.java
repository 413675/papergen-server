package com.papergen.generate.interceptor;

import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Duration;
import java.util.regex.Pattern;

/**
 * 登录拦截器：从 Authorization 头或 Cookie 解析 JWT，校验通过后把用户写入 PapergenContext。
 * 未登录时按浏览器携带的 X-Guest-Id 生成独立的匿名访客账号，数据按 owner_id 自然隔离；
 * 没有访客标识的裸请求才回落到公共体验账号（user_id = 0）。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    /**
     * 标准 UUID 格式，防止伪造任意字符串创建账号
     */
    private static final Pattern GUEST_ID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

    /**
     * 访客账号缓存，避免每次请求都查库
     */
    private final Cache<String, SysUser> guestCache = Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterWrite(Duration.ofHours(6))
            .build();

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
                // 令牌无效按未登录处理，继续回落到访客账号
            }
        }
        if (user == null) {
            user = resolveGuestUser(request.getHeader(AuthConstant.GUEST_ID_HEADER));
        }

        PapergenContext.set(user != null ? user : sharedGuestUser());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        PapergenContext.clear();
    }

    /**
     * 按浏览器访客标识解析账号，标识非法时返回 null，由调用方回落到公共体验账号
     */
    private SysUser resolveGuestUser(String guestId) {
        if (!StringUtils.hasText(guestId)) {
            return null;
        }
        String id = guestId.trim().toLowerCase();
        if (!GUEST_ID_PATTERN.matcher(id).matches()) {
            return null;
        }
        return guestCache.get(id, this::loadOrCreateGuest);
    }

    /**
     * 查询或创建匿名访客账号；并发首次创建时依赖 username 唯一索引兜底
     */
    private SysUser loadOrCreateGuest(String guestId) {
        String username = UserConstant.GUEST_USERNAME_PREFIX + guestId;
        SysUser existing = findByUsername(username);
        if (existing != null) {
            return existing;
        }
        SysUser guest = new SysUser();
        guest.setUsername(username);
        guest.setPasswordHash(UserConstant.GUEST_PASSWORD_HASH);
        guest.setDisplayName(UserConstant.GUEST_DISPLAY_NAME_PREFIX + guestId.substring(0, 8));
        guest.setRole(UserConstant.DEFAULT_ROLE);
        guest.setStatus(UserConstant.STATUS_ENABLED);
        try {
            sysUserService.save(guest);
            return guest;
        } catch (DuplicateKeyException e) {
            return findByUsername(username);
        }
    }

    private SysUser findByUsername(String username) {
        return sysUserService.lambdaQuery().eq(SysUser::getUsername, username).one();
    }

    /**
     * 公共体验账号：无访客标识的请求兜底使用，保证上下文里始终有 user_id = 0
     */
    private SysUser sharedGuestUser() {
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
