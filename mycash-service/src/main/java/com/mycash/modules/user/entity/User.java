package com.mycash.modules.user.entity;

import java.time.Instant;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class User {

    private Long id;
    private String username;
    private String passwordHash;
    private String nickname;
    private Instant createdAt;
    private Instant updatedAt;
}
