package com.realusecase.patterns.flyweight;

public class SharedObjectMapper {

  private final String config;

  public SharedObjectMapper(String config) {
    this.config = config;
  }

  public String getConfig() {
    return config;
  }

  public String serialize(Object value) {
    return "[" + config + "] " + String.valueOf(value);
  }
}
