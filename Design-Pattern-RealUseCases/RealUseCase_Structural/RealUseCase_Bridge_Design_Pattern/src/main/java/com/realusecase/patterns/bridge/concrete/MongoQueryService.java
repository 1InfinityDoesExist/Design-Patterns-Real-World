package com.realusecase.patterns.bridge.concrete;

import com.realusecase.patterns.bridge.IDBSpecificQueryService;

public class MongoQueryService implements IDBSpecificQueryService {

  @Override
  public String runQuery(String query) {
    return "mongo result of [" + query + "]";
  }
}
