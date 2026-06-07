package com.myweb.backend.service.impl.user.account;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.myweb.backend.mapper.UserMapper;
import com.myweb.backend.mapper.UserSkillMapper;
import com.myweb.backend.mapper.UserSkinMapper;
import com.myweb.backend.mapper.UserUsingSkillMapper;
import com.myweb.backend.pojo.User;
import com.myweb.backend.pojo.UserSkill;
import com.myweb.backend.pojo.UserSkin;
import com.myweb.backend.pojo.UserUsingSkill;
import com.myweb.backend.service.user.LoginLimitService;
import com.myweb.backend.service.user.account.RegisterService;
import com.myweb.backend.utils.IpUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


@Service
public class RegisterServiceImpl implements RegisterService {

    private static final String RATE_LIMIT_MESSAGE = "操作过于频繁，请稍后再试";

    @Autowired
    private UserMapper userMapper;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private UserSkinMapper userSkinMapper;
    @Autowired
    private UserSkillMapper userSkillMapper;
    @Autowired
    private UserUsingSkillMapper userUsingSkillMapper;
    @Autowired
    private LoginLimitService loginLimitService;

    @Override
    public Map<String, String> register(String username, String password, String confirmedPassword) {
        Map<String, String> map = new HashMap<>();
        String ip = getClientIp();

        if (loginLimitService.isRegisterRateLimited(ip)) {
            map.put("success_message", RATE_LIMIT_MESSAGE);
            return map;
        }

        if (username == null) {
            map.put("success_message", "用户不能为空");
            return map;
        }

        if (password == null || confirmedPassword == null) {
            map.put("success_message", "密码不能为空");
            return map;
        }
        if (password.length() == 0 || confirmedPassword.length() == 0) {
            map.put("success_message", "密码不能为空");
            return map;
        }
        if (username.length() >= 100) {
            map.put("success_message", "用户名长度不能超100");
            return map;
        }
        if (password.length() >= 100) {
            map.put("success_message", "密码长度不能超过100");
            return map;
        }

        if (!password.equals(confirmedPassword)) {
            map.put("success_message", "两次密码输入不一致");
            return map;
        }

        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", username);

        List<User> users = userMapper.selectList(queryWrapper);

        if (!users.isEmpty()) {
            map.put("success_message", "用户名已存在");
            return map;
        }
        String photo = "https://cdn.acwing.com/media/user/profile/photo/114553_lg_4052a8b40c.jpg";
        String encodePassword = passwordEncoder.encode(password);

        User user = new User(null, username, encodePassword, 1500, photo, null, 0, 0, null);
        userMapper.insert(user);
        User user1 = userMapper.selectOne(queryWrapper);
        UserSkin userSkin = new UserSkin(null, user1.getId(), 6);
        UserSkill userSkill = new UserSkill(null, user1.getId(), null);
        userSkinMapper.insert(userSkin);
        userSkillMapper.insert(userSkill);

        UserUsingSkill userUsingSkill = new UserUsingSkill(null, user.getId(), null, null, null);
        userUsingSkillMapper.insert(userUsingSkill);
        map.put("success_message", "success");
        return map;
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
