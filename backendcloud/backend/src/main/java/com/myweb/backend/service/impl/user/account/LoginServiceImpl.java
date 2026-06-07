package com.myweb.backend.service.impl.user.account;

import com.myweb.backend.pojo.User;
import com.myweb.backend.service.impl.utils.UserDetailsImpl;
import com.myweb.backend.service.user.CodeServer;
import com.myweb.backend.service.user.LoginLimitService;
import com.myweb.backend.service.user.account.LoginService;
import com.myweb.backend.utils.IpUtil;
import com.myweb.backend.utils.JwtUtil;
import com.myweb.backend.utils.form.LoginForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;

@Service
public class LoginServiceImpl implements LoginService {

    private static final String UNIFIED_ERROR_MESSAGE = "用户名或密码错误";
    private static final String RATE_LIMIT_MESSAGE = "操作过于频繁，请稍后再试";

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private CodeServer codeServer;

    @Autowired
    private LoginLimitService loginLimitService;

    @Override
    public Map<String, String> getToken(LoginForm loginForm) {
        Map<String, String> map = new HashMap<>();
        String username = loginForm.getUsername();
        String password = loginForm.getPassword();
        String ip = getClientIp();

        if (loginLimitService.isRateLimited(ip, username)) {
            map.put("success_message", RATE_LIMIT_MESSAGE);
            return map;
        }

        boolean captchaRequired = loginLimitService.isCaptchaRequired(ip, username);
        if (captchaRequired) {
            if (!codeServer.checkKaptcha(loginForm.getUuid(), loginForm.getCode())) {
                loginLimitService.recordLoginFailure(ip, username);
                map.put("success_message", UNIFIED_ERROR_MESSAGE);
                return map;
            }
        } else {
            if (loginForm.getUuid() != null && loginForm.getCode() != null) {
                if (!codeServer.checkKaptcha(loginForm.getUuid(), loginForm.getCode())) {
                    loginLimitService.recordLoginFailure(ip, username);
                    map.put("success_message", UNIFIED_ERROR_MESSAGE);
                    return map;
                }
            }
        }

        try {
            UsernamePasswordAuthenticationToken authenticationToken =
                    new UsernamePasswordAuthenticationToken(username, password);

            Authentication authenticate = authenticationManager.authenticate(authenticationToken);

            UserDetailsImpl loginuser = (UserDetailsImpl) authenticate.getPrincipal();
            User user = loginuser.getUser();
            String jwt = JwtUtil.createJWT(user.getId().toString());

            loginLimitService.recordLoginSuccess(ip, username);

            map.put("success_message", "success");
            map.put("token", jwt);
            return map;
        } catch (AuthenticationException e) {
            loginLimitService.recordLoginFailure(ip, username);
            map.put("success_message", UNIFIED_ERROR_MESSAGE);
            return map;
        }
    }

    private String getClientIp() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return "unknown";
        }
        HttpServletRequest request = attributes.getRequest();
        return IpUtil.getClientIp(request);
    }
}
