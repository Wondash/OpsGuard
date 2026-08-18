package com.opsguard.orchestrator.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 认证接口：POST /api/auth/login 用账号密码换取 JWT。
 * <p>demo 内置两类角色（含密码明文；生产改查用户表 + BCrypt 加密）：
 * <ul>
 *   <li>值班员(operator / operator123)  -> role=OPERATOR</li>
 *   <li>领导(leader / leader123)        -> role=LEADER</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final JwtUtil jwtUtil;

    public AuthController(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    /** 登录请求体 */
    public record LoginRequest(String username, String password) {}

    /** 登录响应：token + 用户名 + 角色 */
    public record LoginResponse(String token, String username, String role) {}

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest req) {
        String role = authenticate(req.username(), req.password());
        if (role == null) {
            throw new com.opsguard.core.exception.OpsGuardException("用户名或密码错误");
        }
        String token = jwtUtil.generate(req.username(), role);
        log.info("[认证] 用户 {} 登录成功，角色 {}", req.username(), role);
        return new LoginResponse(token, req.username(), role);
    }

    /** 内置用户校验：返回角色；无效返回 null */
    private String authenticate(String username, String password) {
        if ("operator".equals(username) && "operator123".equals(password)) return "OPERATOR";
        if ("leader".equals(username) && "leader123".equals(password)) return "LEADER";
        return null;
    }
}
