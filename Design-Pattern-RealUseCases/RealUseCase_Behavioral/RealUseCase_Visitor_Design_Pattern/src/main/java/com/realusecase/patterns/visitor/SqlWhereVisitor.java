package com.realusecase.patterns.visitor;

import java.util.List;
import java.util.stream.Collectors;

public class SqlWhereVisitor extends AbstractFilterVisitor<String> {

  @Override
  protected String visitCondition(Condition condition) {
    return condition.getField() + " " + condition.getOperator() + " '" + condition.getValue() + "'";
  }

  @Override
  protected String combine(String logicalOperator, List<String> parts) {
    return "(" + parts.stream().collect(Collectors.joining(" " + logicalOperator + " ")) + ")";
  }
}
