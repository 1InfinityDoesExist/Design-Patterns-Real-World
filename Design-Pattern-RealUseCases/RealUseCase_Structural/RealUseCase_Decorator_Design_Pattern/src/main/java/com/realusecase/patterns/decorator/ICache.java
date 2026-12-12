package com.realusecase.patterns.decorator;

public interface ICache {

  String get(String key);

  void put(String key, String value);
}
