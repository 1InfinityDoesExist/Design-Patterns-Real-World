package com.realusecase.patterns.decorator;

public class MultiLevelCache implements ICache {

  private final ICache l0;
  private final ICache l1;

  public MultiLevelCache(ICache l0, ICache l1) {
    this.l0 = l0;
    this.l1 = l1;
  }

  @Override
  public String get(String key) {
    String value = l0.get(key);
    if (value != null) {
      System.out.println("L0 hit: " + key);
      return value;
    }
    value = l1.get(key);
    if (value != null) {
      System.out.println("L1 hit, promoting to L0: " + key);
      l0.put(key, value);
    }
    return value;
  }

  @Override
  public void put(String key, String value) {
    l0.put(key, value);
    l1.put(key, value);
  }
}
