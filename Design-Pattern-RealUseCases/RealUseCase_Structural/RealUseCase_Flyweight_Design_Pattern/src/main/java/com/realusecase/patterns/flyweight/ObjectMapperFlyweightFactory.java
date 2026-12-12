package com.realusecase.patterns.flyweight;

import java.util.HashMap;
import java.util.Map;

public class ObjectMapperFlyweightFactory {

  private static final Map<String, SharedObjectMapper> POOL = new HashMap<>();

  private ObjectMapperFlyweightFactory() {}

  public static synchronized SharedObjectMapper forConfig(String config) {
    return POOL.computeIfAbsent(config, SharedObjectMapper::new);
  }
}
