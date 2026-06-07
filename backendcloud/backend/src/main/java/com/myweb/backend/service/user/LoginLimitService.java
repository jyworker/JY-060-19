package com.myweb.backend.service.user;

public interface LoginLimitService {

    boolean isRateLimited(String ip, String username);

    boolean isRegisterRateLimited(String ip);

    boolean isCaptchaRequired(String ip, String username);

    void recordLoginFailure(String ip, String username);

    void recordLoginSuccess(String ip, String username);

    int getLoginFailureCount(String ip, String username);
}
