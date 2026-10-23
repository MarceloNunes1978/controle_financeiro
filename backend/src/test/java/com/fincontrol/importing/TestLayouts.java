package com.fincontrol.importing;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

/** Carrega o {@code import-layouts.yml} real para os testes unitarios dos parsers. */
public final class TestLayouts {

  private TestLayouts() {}

  public static ImportProperties load() {
    try {
      StandardEnvironment env = new StandardEnvironment();
      for (PropertySource<?> source :
          new YamlPropertySourceLoader()
              .load("layouts", new ClassPathResource("import-layouts.yml"))) {
        env.getPropertySources().addLast(source);
      }
      return Binder.get(env).bind("app.import", ImportProperties.class).get();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  public static InputStream fixture(String path) {
    InputStream in = TestLayouts.class.getResourceAsStream("/fixtures/" + path);
    if (in == null) {
      throw new IllegalArgumentException("fixture não encontrada: " + path);
    }
    return in;
  }
}
