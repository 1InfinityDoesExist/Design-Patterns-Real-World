package com.realusecase.patterns.facade;

import java.util.Arrays;
import java.util.List;

public class QueryService {

  public List<String> execute(String databaseType, String query) {
    return Arrays.asList(databaseType + "-id-1", databaseType + "-id-2");
  }
}
