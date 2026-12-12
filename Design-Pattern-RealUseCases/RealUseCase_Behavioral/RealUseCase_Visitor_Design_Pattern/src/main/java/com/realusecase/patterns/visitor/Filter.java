package com.realusecase.patterns.visitor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Filter implements IFilterElement {

  private final String logicalOperator;
  private final List<Condition> conditions;

  public Filter(String logicalOperator, Condition... conditions) {
    this.logicalOperator = logicalOperator;
    this.conditions = new ArrayList<>(Arrays.asList(conditions));
  }

  public String getLogicalOperator() {
    return logicalOperator;
  }

  public List<Condition> getConditions() {
    return conditions;
  }

  @Override
  public <T> T accept(IFilterVisitor<T> visitor) {
    return visitor.visit(this);
  }
}
