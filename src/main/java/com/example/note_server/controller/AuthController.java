package com.example.note_server.controller;

import com.example.note_server.common.Result;
import com.example.note_server.dto.LoginRequest;
import com.example.note_server.dto.LoginResponse;
import com.example.note_server.dto.WxLoginRequest;
import com.example.note_server.service.AuthService;
import com.example.note_server.service.WxAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "登录认证", description = "账号密码登录，换取 JWT")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final WxAuthService wxAuthService;

    public AuthController(AuthService authService, WxAuthService wxAuthService) {
        this.authService = authService;
        this.wxAuthService = wxAuthService;
    }

    @Operation(summary = "账号密码登录")
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest req) {
        return Result.ok(authService.login(req));
    }

    @Operation(summary = "微信小程序登录（code 换 openid）")
    @PostMapping("/wx-login")
    public Result<LoginResponse> wxLogin(@Valid @RequestBody WxLoginRequest req) {
        return Result.ok(wxAuthService.wxLogin(req.getCode()));
    }
}
