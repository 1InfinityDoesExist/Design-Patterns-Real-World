package com.realusecase.patterns.bridge;

public abstract class AbstractQueryExecutor {

  protected final IDBSpecificQueryService queryService;

  protected AbstractQueryExecutor(IDBSpecificQueryService queryService) {
    this.queryService = queryService;
  }

  public abstract String execute(String query);
}
