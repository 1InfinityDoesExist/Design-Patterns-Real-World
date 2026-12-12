package com.realusecase.patterns.decorator;

import java.util.HashMap;
import java.util.Map;

public class CaffeineCache implements ICache {

  private final Map<String, String> store = new HashMap<>();

  @Override
  public String get(String key) {
    return store.get(key);
  }

  @Override
  public void put(String key, String value) {
    store.put(key, value);
  }
}
