package com.city.glam.common.message;

import com.city.glam.common.redis.OrbitRedisStores;
import com.city.glam.common.redis.OrbitRedisStoresAutoConfiguration;
import com.city.glam.common.web.OrbitApiResponses;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Picked up automatically by every service that depends on {@code common}: a {@link OrbitMessageReader} that reads the
 * response messages from Redis database 2 ({@link OrbitRedisStores#messages()}), and the {@link OrbitApiResponses} builder that uses it. Without Redis every message is
 * the code itself. Writing to Redis is done only by Master-Data-Service ({@link OrbitRedisMessagePublisher}).
 */
@AutoConfiguration(after = OrbitRedisStoresAutoConfiguration.class)
@EnableConfigurationProperties(OrbitMessageProperties.class)
public class OrbitMessagesAutoConfiguration {

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnBean(OrbitRedisStores.class)
    @ConditionalOnProperty(prefix = "cityglam.messages", name = "enabled", havingValue = "true", matchIfMissing = true)
    static class RedisMessages {

        @Bean
        @ConditionalOnMissingBean
        OrbitMessageReader messageReader(OrbitRedisStores redis, OrbitMessageProperties properties) {
            return new OrbitRedisMessageReader(redis.messages(), properties.keyPrefix(), properties.cacheTtl());
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    static class ServletResponses {

        @Bean
        @ConditionalOnMissingBean
        OrbitApiResponses apiResponses(ObjectProvider<OrbitMessageReader> reader) {
            return new OrbitApiResponses(reader.getIfAvailable(() -> OrbitMessageReader.CODES_ONLY));
        }
    }
}
