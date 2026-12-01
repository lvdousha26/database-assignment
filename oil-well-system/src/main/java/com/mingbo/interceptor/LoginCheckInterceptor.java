package com.mingbo.interceptor;

import com.alibaba.fastjson.JSONObject;
import com.auth0.jwt.interfaces.Claim;
import com.mingbo.pojo.Result;
import com.mingbo.service.RedisService;
import com.mingbo.util.JwtUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class LoginCheckInterceptor implements HandlerInterceptor {

    /** 请求属性名：控制器用它们获取已认证身份，避免信任请求体。 */
    public static final String LOGIN_USER_ID = "loginUserId";
    public static final String LOGIN_USERNAME = "loginUsername";

    @Autowired
    private RedisService redisService;

    @Value("${app.debug-mode:false}")
    private boolean debugMode;

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) {
            return true;
        }

        String url = req.getRequestURL().toString();
        log.info("请求的url: {}", url);

        if (debugMode) {
            try {
                String jwt = req.getHeader("token");
                String userId = "debug";
                if (StringUtils.hasLength(jwt)) {
                    try {
                        Map<String, Claim> claims = JwtUtils.parseJWT(jwt);
                        userId = claims.get("id").asString();
                        req.setAttribute(LOGIN_USER_ID, claims.get("id").asLong());
                        if (claims.get("username") != null) {
                            req.setAttribute(LOGIN_USERNAME, claims.get("username").asString());
                        }
                    } catch (Exception ignored) {}
                }
                redisService.sAdd("online:users", userId);
                redisService.expire("online:users", 5, TimeUnit.MINUTES);
            } catch (Exception e) {
                log.warn("记录在线用户失败", e);
            }
            return true;
        }

        String jwt = req.getHeader("token");
        if (!StringUtils.hasLength(jwt)) {
            log.info("请求头token为空,返回未登录的信息");
            Result error = Result.error("NOT_LOGIN");
            String notLogin = JSONObject.toJSONString(error);
            resp.getWriter().write(notLogin);
            return false;
        }

        try {
            JwtUtils.parseJWT(jwt);
        } catch (Exception e) {
            log.info("解析令牌失败, 返回未登录错误信息");
            Result error = Result.error("NOT_LOGIN");
            String notLogin = JSONObject.toJSONString(error);
            resp.getWriter().write(notLogin);
            return false;
        }

        try {
            String userId = JwtUtils.parseJWT(jwt).get("id").asString();
            redisService.sAdd("online:users", userId);
            redisService.expire("online:users", 5, TimeUnit.MINUTES);

            // 令牌已验证通过，把身份放进请求属性：控制器要用这里的值定位用户，
            // 不能相信请求体或查询参数里自报的 username/id。
            Map<String, Claim> claims = JwtUtils.parseJWT(jwt);
            Claim idClaim = claims.get("id");
            Claim nameClaim = claims.get("username");
            if (idClaim != null) {
                req.setAttribute(LOGIN_USER_ID, idClaim.asLong());
            }
            if (nameClaim != null) {
                req.setAttribute(LOGIN_USERNAME, nameClaim.asString());
            }
        } catch (Exception e) {
            log.warn("记录在线用户失败", e);
        }

        return true;
    }
}
