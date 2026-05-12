package com.mycash.modules.user.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mycash.error.ApiException;
import com.mycash.modules.user.dto.UserResponse;
import com.mycash.modules.user.entity.User;
import com.mycash.modules.user.mapper.UserMapper;
import com.mycash.security.UserPrincipal;

@Service
public class UserService {

    private final UserMapper userMapper;

    public UserService(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(UserPrincipal principal) {
        User user = userMapper.selectById(principal.id());
        if (user == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "用户不存在");
        }
        return new UserResponse(user.getId(), user.getUsername(), user.getNickname(), user.getCreatedAt());
    }
}
