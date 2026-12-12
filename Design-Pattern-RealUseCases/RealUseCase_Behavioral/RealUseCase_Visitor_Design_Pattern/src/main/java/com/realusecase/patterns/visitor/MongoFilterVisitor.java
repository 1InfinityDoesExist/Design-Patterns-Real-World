package com.realusecase.patterns.visitor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MongoFilterVisitor extends AbstractFilterVisitor<Map<String, Object>> {

  @Override
  protected Map<String, Object> visitCondition(Condition condition) {
    Map<String, Object> node = new LinkedHashMap<>();
    node.put(condition.getField(), condition.getValue());
    return node;
  }

  @Override
  protected Map<String, Object> combine(String logicalOperator, List<Map<String, Object>> parts) {
    Map<String, Object> node = new LinkedHashMap<>();
    node.put("$" + logicalOperator.toLowerCase(), parts);
    return node;
  }
}
