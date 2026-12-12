package com.realusecase.patterns.bridge;

import java.util.Arrays;
import java.util.stream.Collectors;

public class BatchQueryExecutor extends AbstractQueryExecutor {

  public BatchQueryExecutor(IDBSpecificQueryService queryService) {
    super(queryService);
  }

  @Override
  public String execute(String query) {
    return Arrays.stream(query.split(","))
        .map(String::trim)
        .map(queryService::runQuery)
        .collect(Collectors.joining("; "));
  }
}
