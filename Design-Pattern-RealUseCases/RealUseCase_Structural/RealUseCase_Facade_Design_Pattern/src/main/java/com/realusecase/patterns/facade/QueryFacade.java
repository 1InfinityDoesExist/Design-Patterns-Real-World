package com.realusecase.patterns.facade;

import java.util.List;
import java.util.Set;

public class QueryFacade {

  private final QueryService queryService = new QueryService();
  private final RedisSetMerger redisSetMerger = new RedisSetMerger();
  private final VersionResolver versionResolver = new VersionResolver();

  public Set<String> executeAndIntersect(String schemaId, String queryA, String queryB) {
    String version = versionResolver.resolve(schemaId);
    System.out.println("resolved version: " + version);
    List<String> resultsA = queryService.execute("mongo", queryA);
    List<String> resultsB = queryService.execute("mongo", queryB);
    return redisSetMerger.intersect(resultsA, resultsB);
  }
}
