package com.opsguard.orchestrator.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Spring Security 配置。
 * <p>由 {@code app.security.enabled} 控制（默认 false）：
 * <ul>
 *   <li>{@code false}：全放行（与未接入 Security 行为一致，不影响快速演示）；</li>
 *   <li>{@code true}：启用 JWT 鉴权——除 {@code /api/auth/**}（登录）外，所有接口需
 *       <code>Authorization: Bearer &lt;token&gt;</code>。</li>
 * </ul>
 * 认证基于自定义 {@link JwtAuthFilter} 的 JWT，不依赖 Spring Security 默认账号，
 * 故以空 UserDetailsService 抑制自动生成的默认密码。
 */
@Configuration
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    @Value("${app.security.enabled:false}")
    private boolean enabled;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    /** 明确定义空 UserDetailsService，抑制 Spring Security 自动生成的默认用户/密码 */
    @Bean
    public UserDetailsService userDetailsService() {
        return new InMemoryUserDetailsManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        // 无状态（JWT），关 CSRF
        http.csrf(csrf -> csrf.disable())
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (enabled) {
            // 开启：JWT 鉴权（登录接口放行，其余需认证）
            http.authorizeHttpRequests(auth -> auth
                    .requestMatchers("/api/auth/**").permitAll()          // 登录放行
                    .requestMatchers("/actuator/**").permitAll()
                    .anyRequest().authenticated()                          // 其余需登录（JWT）
            );
        } else {
            // 关闭：全放行
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        }

        // 先执行 JWT 过滤器（解析 token 注入认证信息），再进入授权
        http.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
