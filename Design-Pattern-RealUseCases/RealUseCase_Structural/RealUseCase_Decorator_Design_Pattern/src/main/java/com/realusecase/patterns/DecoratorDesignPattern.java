package com.realusecase.patterns;

import com.realusecase.patterns.decorator.CaffeineCache;
import com.realusecase.patterns.decorator.ICache;
import com.realusecase.patterns.decorator.MultiLevelCache;

public class DecoratorDesignPattern {

  public static void main(String[] args) {
    ICache cache = new MultiLevelCache(new CaffeineCache(), new CaffeineCache());
    cache.put("k1", "v1");
    System.out.println(cache.get("k1"));
    System.out.println(cache.get("k1"));
  }
}
