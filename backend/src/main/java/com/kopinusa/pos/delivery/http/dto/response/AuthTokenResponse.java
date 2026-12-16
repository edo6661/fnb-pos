package com.kopinusa.pos.delivery.http.dto.response;

public record AuthTokenResponse(
        String accessToken,
        String tokenType,
        UserResponse user
) {
}
