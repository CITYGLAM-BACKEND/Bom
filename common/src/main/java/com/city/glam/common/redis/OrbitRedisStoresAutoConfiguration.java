package com.city.glam.common.redis;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;

/** {@link OrbitRedisStores} for every service with a Redis connection (all services that depend on {@code common}). */
@AutoConfiguration(afterName = "org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration")
@ConditionalOnClass(LettuceConnectionFactory.class)
@EnableConfigurationProperties(OrbitRedisDatabases.class)
public class OrbitRedisStoresAutoConfiguration {

    @Bean
    @ConditionalOnBean(LettuceConnectionFactory.class)
    @ConditionalOnMissingBean
    OrbitRedisStores redisStores(LettuceConnectionFactory connectionFactory, OrbitRedisDatabases databases) {
        return new OrbitRedisStores(connectionFactory, databases);
    }
}
