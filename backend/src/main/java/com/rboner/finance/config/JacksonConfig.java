package com.rboner.finance.config;

import java.math.BigDecimal;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.ToStringSerializer;

@Configuration(proxyBeanMethods = false)
public class JacksonConfig {

    /**
     * Money leaves the API as a string ("150.75") so no client parses it into a binary floating point number.
     */
    @Bean
    JsonMapperBuilderCustomizer bigDecimalAsString() {
        SimpleModule module = new SimpleModule("money");
        module.addSerializer(BigDecimal.class, ToStringSerializer.instance);
        return builder -> builder.addModule(module);
    }
}
