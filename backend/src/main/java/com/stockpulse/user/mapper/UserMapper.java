package com.stockpulse.user.mapper;

import com.stockpulse.user.domain.User;
import com.stockpulse.user.dto.UserResponse;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId().toString(),
                user.getEmail(),
                user.getFullName(),
                user.isEmailVerified(),
                user.getRoles().stream()
                        .map(role -> role.getName().name())
                        .sorted()
                        .toList());
    }
}
