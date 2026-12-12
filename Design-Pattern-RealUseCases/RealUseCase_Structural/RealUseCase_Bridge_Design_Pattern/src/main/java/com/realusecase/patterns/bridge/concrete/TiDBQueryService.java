package com.realusecase.patterns.bridge.concrete;

import com.realusecase.patterns.bridge.IDBSpecificQueryService;

public class TiDBQueryService implements IDBSpecificQueryService {

  @Override
  public String runQuery(String query) {
    return "tidb result of [" + query + "]";
  }
}
