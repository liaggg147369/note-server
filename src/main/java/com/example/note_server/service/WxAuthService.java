package com.example.note_server.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.note_server.common.BusinessException;
import com.example.note_server.dto.LoginResponse;
import com.example.note_server.entity.User;
import com.example.note_server.mapper.UserMapper;
import com.example.note_server.util.JwtUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 微信小程序登录：code → 微信服务器换 openid → 自动注册/登录 → 签发我们自己的 JWT
 *
 * 安全要点：AppSecret 只留在后端（环境变量注入），绝不能写进小程序前端；
 * 小程序只把一次性 code 传过来，code 用完即失效。
 */
@Service
public class WxAuthService {

    private static final Logger log = LoggerFactory.getLogger(WxAuthService.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestClient restClient = RestClient.create();

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;

    @Value("${wx.app-id:}")
    private String appId;
    @Value("${wx.app-secret:}")
    private String appSecret;
    // 默认调微信官方接口；本地联调时可用 --wx.jscode2session-url 指向模拟服务
    @Value("${wx.jscode2session-url:https://api.weixin.qq.com/sns/jscode2session}")
    private String jscode2sessionUrl;

    public WxAuthService(UserMapper userMapper, JwtUtil jwtUtil) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
    }

    public LoginResponse wxLogin(String code) {
        if (!StringUtils.hasText(appId) || !StringUtils.hasText(appSecret)) {
            throw new BusinessException(500, "尚未配置微信 AppID / AppSecret，请在后端环境变量中设置 WX_APP_ID 和 WX_APP_SECRET");
        }

        String url = UriComponentsBuilder.fromUriString(jscode2sessionUrl)
                .queryParam("appid", appId)
                .queryParam("secret", appSecret)
                .queryParam("js_code", code)
                .queryParam("grant_type", "authorization_code")
                .toUriString();

        String body;
        try {
            body = restClient.get().uri(url).retrieve().body(String.class);
        } catch (Exception e) {
            log.warn("调用微信 jscode2session 失败", e);
            throw new BusinessException(502, "连接微信服务器失败，请稍后重试");
        }

        JsonNode json;
        try {
            json = objectMapper.readTree(body);
        } catch (Exception e) {
            log.warn("微信返回内容不是合法 JSON: {}", body);
            throw new BusinessException(502, "微信服务器返回异常");
        }

        if (json.has("errcode") && json.get("errcode").asInt() != 0) {
            log.warn("微信登录失败: {}", body);
            throw new BusinessException(401, "微信登录失败：" + json.path("errmsg").asText("code 无效"));
        }

        String openid = json.path("openid").asText("");
        if (!StringUtils.hasText(openid)) {
            throw new BusinessException(401, "微信登录失败：未获取到 openid");
        }

        // 首次微信登录自动注册；之后同一个 openid 直接登录原账号
        User user = userMapper.selectOne(new QueryWrapper<User>().eq("openid", openid));
        if (user == null) {
            user = new User();
            user.setOpenid(openid);
            user.setUsername("wx_" + openid.substring(Math.max(0, openid.length() - 16)));
            user.setPassword(""); // 微信用户不走密码登录
            user.setNickname("微信用户");
            userMapper.insert(user);
            log.info("微信用户首次登录，自动注册 userId={}", user.getId());
        }

        String token = jwtUtil.createToken(user.getId(), user.getUsername());
        return new LoginResponse(token, user.getId(), user.getUsername(), user.getNickname());
    }
}
