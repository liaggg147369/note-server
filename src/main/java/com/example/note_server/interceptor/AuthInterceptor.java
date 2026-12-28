package com.example.note_server.interceptor;

import com.example.note_server.util.JwtUtil;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录拦截器：请求进入 Controller 之前先验票（Authorization: Bearer <token>）。
 * 验票通过返回 true 放行；失败直接写出 401 JSON 并返回 false，Controller 不会被调用。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;

    public AuthInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 跨域预检请求不带 token，直接放行
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            writeUnauthorized(response, "未登录，请先登录");
            return false;
        }

        String token = header.substring("Bearer ".length()).trim();
        try {
            Long userId = jwtUtil.parseUserId(token);
            // 把用户 id 放进请求属性，后面 Controller 里用 request.getAttribute("userId") 就能取到
            request.setAttribute("userId", userId);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            writeUnauthorized(response, "登录已过期或 token 无效，请重新登录");
            return false;
        }
    }

    /** 与统一返回体保持一致：HTTP 200，业务码 code=401 */
    private void writeUnauthorized(HttpServletResponse response, String message) throws Exception {
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"code\":401,\"message\":\"" + message + "\",\"data\":null}");
    }
}
