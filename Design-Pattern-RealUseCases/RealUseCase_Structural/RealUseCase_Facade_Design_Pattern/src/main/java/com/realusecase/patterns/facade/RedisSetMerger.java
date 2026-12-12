package com.realusecase.patterns.facade;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class RedisSetMerger {

  public Set<String> intersect(List<String> firstResultIds, List<String> secondResultIds) {
    Set<String> result = new LinkedHashSet<>(firstResultIds);
    result.retainAll(secondResultIds);
    return result;
  }
}
