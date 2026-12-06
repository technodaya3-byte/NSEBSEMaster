package com.stockpulse.user.controller;

import com.stockpulse.common.api.ApiResponse;
import com.stockpulse.user.dto.UserResponse;
import com.stockpulse.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public ApiResponse<UserResponse> me(@AuthenticationPrincipal String email) {
        return ApiResponse.ok(userService.getCurrentUser(email));
    }
}
