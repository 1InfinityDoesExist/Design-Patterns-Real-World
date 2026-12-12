package com.realusecase.patterns;

import com.realusecase.patterns.bridge.BatchQueryExecutor;
import com.realusecase.patterns.bridge.SingleQueryExecutor;
import com.realusecase.patterns.bridge.concrete.MongoQueryService;
import com.realusecase.patterns.bridge.concrete.TiDBQueryService;

public class BridgeDesignPattern {

  public static void main(String[] args) {
    System.out.println(new SingleQueryExecutor(new TiDBQueryService()).execute("select 1"));
    System.out.println(new SingleQueryExecutor(new MongoQueryService()).execute("find all"));
    System.out.println(new BatchQueryExecutor(new TiDBQueryService()).execute("select 1,select 2"));
    System.out.println(
        new BatchQueryExecutor(new MongoQueryService()).execute("find all,find one"));
  }
}
