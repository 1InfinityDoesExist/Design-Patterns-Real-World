package com.realusecase.patterns.singleton;

public final class ObjectMapperSingleton {

  private ObjectMapperSingleton() {}

  private static final class InstanceHolder {
    private static final ObjectMapperSingleton INSTANCE = new ObjectMapperSingleton();
  }

  public static ObjectMapperSingleton getInstance() {
    return InstanceHolder.INSTANCE;
  }

  public String serialize(Object value) {
    return String.valueOf(value);
  }
}
