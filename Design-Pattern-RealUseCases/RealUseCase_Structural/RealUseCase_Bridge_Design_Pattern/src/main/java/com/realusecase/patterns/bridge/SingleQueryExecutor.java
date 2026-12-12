package com.realusecase.patterns.bridge;

public class SingleQueryExecutor extends AbstractQueryExecutor {

  public SingleQueryExecutor(IDBSpecificQueryService queryService) {
    super(queryService);
  }

  @Override
  public String execute(String query) {
    return queryService.runQuery(query);
  }
}
