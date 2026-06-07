package com.myweb.backend.service.impl.user;

import com.myweb.backend.service.user.LoginLimitService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
public class LoginLimitServiceImpl implements LoginLimitService {

    private static final String LOGIN_LIMIT_KEY_PREFIX = "login:limit:";
    private static final String LOGIN_FAILURE_KEY_PREFIX = "login:failure:";
    private static final String REGISTER_LIMIT_KEY_PREFIX = "register:limit:";

    private static final int RATE_LIMIT_WINDOW_SECONDS = 60;
    private static final int RATE_LIMIT_MAX_REQUESTS = 10;
    private static final int REGISTER_RATE_LIMIT_WINDOW_SECONDS = 3600;
    private static final int REGISTER_RATE_LIMIT_MAX_REQUESTS = 5;

    private static final int CAPTCHA_THRESHOLD = 3;
    private static final int FAILURE_EXPIRE_MINUTES = 30;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Override
    public boolean isRateLimited(String ip, String username) {
        String key = buildLimitKey(ip, username);
        return checkRateLimit(key, RATE_LIMIT_WINDOW_SECONDS, RATE_LIMIT_MAX_REQUESTS);
    }

    @Override
    public boolean isRegisterRateLimited(String ip) {
        String key = REGISTER_LIMIT_KEY_PREFIX + ip;
        return checkRateLimit(key, REGISTER_RATE_LIMIT_WINDOW_SECONDS, REGISTER_RATE_LIMIT_MAX_REQUESTS);
    }

    private boolean checkRateLimit(String key, int windowSeconds, int maxRequests) {
        long now = System.currentTimeMillis();
        long windowStart = now - windowSeconds * 1000L;

        ZSetOperations<String, Object> zSetOps = redisTemplate.opsForZSet();
        zSetOps.removeRangeByScore(key, 0, windowStart);
        Long count = zSetOps.zCard(key);

        if (count != null && count >= maxRequests) {
            return true;
        }

        zSetOps.add(key, now, now);
        redisTemplate.expire(key, windowSeconds + 1, TimeUnit.SECONDS);
        return false;
    }

    @Override
    public boolean isCaptchaRequired(String ip, String username) {
        int failureCount = getLoginFailureCount(ip, username);
        return failureCount >= CAPTCHA_THRESHOLD;
    }

    @Override
    public void recordLoginFailure(String ip, String username) {
        String key = buildFailureKey(ip, username);
        redisTemplate.opsForValue().increment(key, 1);
        redisTemplate.expire(key, FAILURE_EXPIRE_MINUTES, TimeUnit.MINUTES);
    }

    @Override
    public void recordLoginSuccess(String ip, String username) {
        String key = buildFailureKey(ip, username);
        redisTemplate.delete(key);
    }

    @Override
    public int getLoginFailureCount(String ip, String username) {
        String key = buildFailureKey(ip, username);
        Object count = redisTemplate.opsForValue().get(key);
        if (count == null) {
            return 0;
        }
        if (count instanceof Number) {
            return ((Number) count).intValue();
        }
        try {
            return Integer.parseInt(count.toString());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String buildLimitKey(String ip, String username) {
        return LOGIN_LIMIT_KEY_PREFIX + ip + ":" + username;
    }

    private String buildFailureKey(String ip, String username) {
        return LOGIN_FAILURE_KEY_PREFIX + ip + ":" + username;
    }
}
