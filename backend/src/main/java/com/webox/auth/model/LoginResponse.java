package com.webox.auth.model;

public record LoginResponse(String token, UserDTO user) {
}
