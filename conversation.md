# 对话记录：登录注册安全加固

## 日期
2026-06-07

## 用户需求
LoginServiceImpl 与 RegisterServiceImpl 当前对"用户不存在"和"密码错误"返回了可区分的提示，存在用户名枚举风险；登录接口缺少失败次数限流。请按 OWASP 建议统一错误响应、增加基于 IP + 用户名的 Redis 滑动窗口限流，并兼容 KaptchaConfig 在失败次数过阈值时强制要求验证码，不破坏现有前端流程。

## 解决方案与实施

### 1. 项目探索与分析
- 定位到核心文件：`LoginServiceImpl.java`、`RegisterServiceImpl.java`、`KaptchaConfig.java`、`RedisConfig.java`
- 分析现有流程：
  - 登录：验证验证码 → Spring Security 认证 → 生成 JWT
  - 注册：参数校验 → 用户名查重 → 创建用户
  - 前端：Vue + Vuex，通过 `success_message` 字段判断结果

### 2. 新增文件

#### [IpUtil.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-060/JY-060-19/backendcloud/backend/src/main/java/com/myweb/backend/utils/IpUtil.java)
IP 工具类，支持多种代理头（X-Forwarded-For、Proxy-Client-IP、X-Real-IP 等）获取真实客户端 IP。

#### [LoginLimitService.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-060/JY-060-19/backendcloud/backend/src/main/java/com/myweb/backend/service/user/LoginLimitService.java)
限流服务接口，定义以下方法：
- `isRateLimited(ip, username)` - 登录滑动窗口限流检查
- `isRegisterRateLimited(ip)` - 注册滑动窗口限流检查
- `isCaptchaRequired(ip, username)` - 是否需要验证码检查
- `recordLoginFailure(ip, username)` - 记录登录失败
- `recordLoginSuccess(ip, username)` - 记录登录成功（清除计数）
- `getLoginFailureCount(ip, username)` - 获取失败次数

#### [LoginLimitServiceImpl.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-060/JY-060-19/backendcloud/backend/src/main/java/com/myweb/backend/service/impl/user/LoginLimitServiceImpl.java)
限流服务实现：
- **滑动窗口算法**：基于 Redis ZSet 实现，精确时间窗口
- **登录限流**：IP + 用户名维度，60秒内最多10次请求
- **注册限流**：IP 维度，1小时内最多5次请求
- **失败计数**：30分钟过期，累计失败次数
- **验证码阈值**：失败≥3次强制要求验证码

### 3. 修改文件

#### [LoginServiceImpl.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-060/JY-060-19/backendcloud/backend/src/main/java/com/myweb/backend/service/impl/user/account/LoginServiceImpl.java)
- **统一错误响应**：所有认证失败（用户不存在、密码错误、验证码错误）均返回"用户名或密码错误"，消除用户名枚举风险
- **限流检查**：登录前先检查滑动窗口限流，超限制返回"操作过于频繁，请稍后再试"
- **智能验证码**：
  - 失败次数 < 3次：验证码可选（兼容前端原有流程）
  - 失败次数 ≥ 3次：强制验证验证码
- **计数更新**：登录成功清除失败计数，登录失败增加计数

#### [RegisterServiceImpl.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-060/JY-060-19/backendcloud/backend/src/main/java/com/myweb/backend/service/impl/user/account/RegisterServiceImpl.java)
- 增加基于 IP 的注册限流（1小时5次），防止批量用户名枚举攻击

#### [UserDetailsServiceImpl.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-060/JY-060-19/backendcloud/backend/src/main/java/com/myweb/backend/service/impl/user/UserDetailsServiceImpl.java)
- 异常处理标准化：使用 Spring Security 标准 `UsernameNotFoundException`，异常消息为空，防止信息泄露

### 4. 安全改进要点

| 改进项 | 说明 |
|--------|------|
| 用户名枚举防护 | 统一错误消息，攻击者无法区分用户不存在/密码错误 |
| 暴力破解防护 | IP + 用户名维度限流，60秒10次 |
| 验证码渐进式 | 失败3次后强制验证码，平衡用户体验与安全 |
| 批量注册防护 | IP 维度注册限流，1小时5次 |
| 失败计数持久化 | Redis 存储，30分钟过期 |
| 前端兼容性 | API 接口完全兼容，无需修改前端代码 |

### 5. 验证结果
- Maven 编译通过，无错误
- 所有接口响应格式保持一致（`success_message` 字段）
