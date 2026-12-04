package com.gametime.Backend.config;

import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

import java.time.Duration;
import java.util.Map;

@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        RedisSerializer<Object> valueSerializer = GenericJacksonJsonRedisSerializer.builder()
                .enableDefaultTyping(BasicPolymorphicTypeValidator.builder()
                        .allowIfSubType("com.gametime.Backend.response.")
                        .allowIfSubType("java.util.")
                        .allowIfSubType("java.time.")
                        .allowIfSubType("java.math.")
                        .build())
                .build();
        RedisCacheConfiguration catalogConfig = redisCacheConfiguration(Duration.ofSeconds(10), valueSerializer);
        RedisCacheConfiguration questionConfig = redisCacheConfiguration(Duration.ofMinutes(5), valueSerializer);

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(catalogConfig)
                .withInitialCacheConfigurations(Map.of(
                        CacheNames.TOURNAMENT_READS, catalogConfig,
                        CacheNames.PUBLIC_TOURNAMENT_QUESTIONS, questionConfig))
                .transactionAware()
                .build();
    }

    private RedisCacheConfiguration redisCacheConfiguration(Duration ttl, RedisSerializer<Object> valueSerializer) {
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(ttl)
                .disableCachingNullValues()
                .serializeKeysWith(SerializationPair.fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(SerializationPair.fromSerializer(valueSerializer));
    }
}
