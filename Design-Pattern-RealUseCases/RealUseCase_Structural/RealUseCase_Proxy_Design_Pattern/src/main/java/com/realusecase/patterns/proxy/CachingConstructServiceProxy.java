package com.realusecase.patterns.proxy;

import java.util.HashMap;
import java.util.Map;

public class CachingConstructServiceProxy implements IConstructService {

  private final IConstructService delegate;
  private final Map<String, String> cache = new HashMap<>();

  public CachingConstructServiceProxy(IConstructService delegate) {
    this.delegate = delegate;
  }

  @Override
  public String fetch(String id) {
    return cache.computeIfAbsent(id, delegate::fetch);
  }
}
