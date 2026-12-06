package com.stockpulse.user.dto;

import java.util.List;

public record UserResponse(
        String id,
        String email,
        String fullName,
        boolean emailVerified,
        List<String> roles
) {
}
