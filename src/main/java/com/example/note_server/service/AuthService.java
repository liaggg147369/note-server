package com.example.note_server.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.note_server.common.BusinessException;
import com.example.note_server.dto.LoginRequest;
import com.example.note_server.dto.LoginResponse;
import com.example.note_server.entity.User;
import com.example.note_server.mapper.UserMapper;
import com.example.note_server.util.JwtUtil;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthService(UserMapper userMapper, JwtUtil jwtUtil) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
    }

    public LoginResponse login(LoginRequest req) {
        User user = userMapper.selectOne(
                new QueryWrapper<User>().eq("username", req.getUsername()));
        // 用户不存在或密码不对，统一提示，不告诉对方到底是哪个错了
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        String token = jwtUtil.createToken(user.getId(), user.getUsername());
        return new LoginResponse(token, user.getId(), user.getUsername(), user.getNickname());
    }
}
