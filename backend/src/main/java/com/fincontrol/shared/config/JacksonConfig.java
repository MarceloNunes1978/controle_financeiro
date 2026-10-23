package com.fincontrol.shared.config;

import java.math.BigDecimal;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.StdSerializer;

@Configuration
public class JacksonConfig {

  /**
   * Valores monetarios saem como string decimal ("1234.50") para que o cliente JavaScript nunca
   * perca precisao convertendo para double.
   */
  @Bean
  JsonMapperBuilderCustomizer bigDecimalAsPlainString() {
    SimpleModule module = new SimpleModule("money");
    module.addSerializer(BigDecimal.class, new BigDecimalPlainSerializer());
    return builder -> builder.addModule(module);
  }

  static final class BigDecimalPlainSerializer extends StdSerializer<BigDecimal> {

    BigDecimalPlainSerializer() {
      super(BigDecimal.class);
    }

    @Override
    public void serialize(BigDecimal value, JsonGenerator gen, SerializationContext ctxt) {
      gen.writeString(value.toPlainString());
    }
  }
}
