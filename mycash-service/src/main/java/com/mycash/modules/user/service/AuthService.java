package com.mycash.modules.user.service;

import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mycash.config.JwtProperties;
import com.mycash.error.ApiException;
import com.mycash.modules.user.dto.LoginRequest;
import com.mycash.modules.user.dto.RefreshRequest;
import com.mycash.modules.user.dto.RegisterRequest;
import com.mycash.modules.user.dto.TokenResponse;
import com.mycash.modules.user.entity.User;
import com.mycash.modules.user.mapper.UserMapper;
import com.mycash.security.JwtService;
import com.mycash.security.UserPrincipal;

@Service
public class AuthService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;

    public AuthService(
            UserMapper userMapper,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            JwtProperties jwtProperties) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
    }

    @Transactional
    public TokenResponse register(RegisterRequest request) {
        if (userMapper.countByUsername(request.username()) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "USERNAME_EXISTS", "用户名已存在");
        }
        User user = new User();
        user.setUsername(request.username());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setNickname(
                request.nickname() == null || request.nickname().isBlank()
                        ? request.username()
                        : request.nickname().trim());
        Instant now = Instant.now();
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        userMapper.insert(user);
        return issueTokens(UserPrincipal.from(user));
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest request) {
        User user = userMapper.selectByUsername(request.username());
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "用户名或密码错误");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "用户名或密码错误");
        }
        return issueTokens(UserPrincipal.from(user));
    }

    @Transactional(readOnly = true)
    public TokenResponse refresh(RefreshRequest request) {
        String token = request.refreshToken();
        try {
            if (!jwtService.isRefreshToken(token) || jwtService.isTokenExpired(token)) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "刷新令牌无效或已过期");
            }
            String username = jwtService.extractUsername(token);
            User user = userMapper.selectByUsername(username);
            if (user == null) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "刷新令牌无效或已过期");
            }
            return issueTokens(UserPrincipal.from(user));
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "刷新令牌无效或已过期");
        }
    }

    private TokenResponse issueTokens(UserPrincipal principal) {
        return new TokenResponse(
                jwtService.generateAccessToken(principal),
                jwtService.generateRefreshToken(principal),
                "Bearer",
                jwtProperties.accessExpirationMs() / 1000);
    }
}
