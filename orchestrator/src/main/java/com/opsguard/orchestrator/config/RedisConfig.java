package com.opsguard.orchestrator.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.databind.jsontype.PolymorphicTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

import java.time.Duration;

/**
 * Redis 缓存配置。
 * <p>提供基于 Redis 的 {@link RedisCacheManager}，value 用 JSON 序列化，支持
 * {@code IncidentRecord}（含 {@code java.time.Instant}）等对象缓存。
 * 配合 {@code @Cacheable} 加速工单查询。
 */
@Configuration
@EnableCaching
public class RedisConfig {

    /**
     * 声明 Redis 缓存管理器。
     * <ul>
     *   <li>默认缓存 5 分钟过期</li>
     *   <li>key: String；value: JSON（带类型信息）。{@code ObjectMapper} 注册
     *       {@code JavaTimeModule} 以支持 {@code Instant}/{@code LocalDateTime}</li>
     * </ul>
     *
     * @param factory Redis 连接工厂（由 spring-data-redis 自动配置提供）
     * @return RedisCacheManager
     */
    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory factory) {
        // 复用 Spring Boot 已注册 JavaTimeModule 能力的 ObjectMapper 配置
        // 放行业务模型与 java.util 集合（缓存 List/Map 等）
        PolymorphicTypeValidator ptv = BasicPolymorphicTypeValidator.builder()
                .allowIfSubType("com.opsguard.core.model.")
                .allowIfSubType("java.util.")
                .allowIfSubType("java.time.")
                .build();
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.activateDefaultTyping(ptv, ObjectMapper.DefaultTyping.NON_FINAL,
                com.fasterxml.jackson.annotation.JsonTypeInfo.As.PROPERTY);

        GenericJackson2JsonRedisSerializer serializer =
                new GenericJackson2JsonRedisSerializer(mapper);

        RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(serializer))
                .entryTtl(Duration.ofMinutes(5))   // 5 分钟过期
                .disableCachingNullValues();

        return RedisCacheManager.builder(factory)
                .cacheDefaults(config)
                .build();
    }
}
