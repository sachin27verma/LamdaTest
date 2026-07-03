package com.aiframework.api;

import com.aiframework.feign.LoginFeignClient;
import com.aiframework.model.LoginRequest;
import com.aiframework.model.LoginResponse;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final LoginFeignClient loginFeignClient;

    public LoginResponse login(String username, String password) {
        LoginRequest request = LoginRequest.builder()
                .username(username)
                .password(password)
                .build();
        log.debug("Calling POST /auth/login for user: {}", username);
        ResponseEntity<LoginResponse> response = loginFeignClient.login(request);
        LoginResponse body = response.getBody();
        log.debug("Login response status: {}", response.getStatusCode());
        return body;
    }

    public int loginRaw(String username, String password) {
        try {
            ResponseEntity<LoginResponse> response = loginFeignClient.login(
                    LoginRequest.builder().username(username).password(password).build());
            return response.getStatusCode().value();
        } catch (FeignException e) {
            return e.status();
        }
    }

    public void logout(String token) {
        try {
            loginFeignClient.logout("Bearer " + token);
            log.debug("Logout successful");
        } catch (FeignException e) {
            log.warn("Logout returned: {}", e.status());
        }
    }
}
