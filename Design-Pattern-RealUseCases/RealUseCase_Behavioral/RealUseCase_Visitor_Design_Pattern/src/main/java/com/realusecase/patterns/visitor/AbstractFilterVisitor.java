package com.realusecase.patterns.visitor;

import java.util.ArrayList;
import java.util.List;

public abstract class AbstractFilterVisitor<T> implements IFilterVisitor<T> {

  @Override
  public final T visit(Filter filter) {
    List<T> parts = new ArrayList<>();
    for (Condition condition : filter.getConditions()) {
      parts.add(condition.accept(this));
    }
    return combine(filter.getLogicalOperator(), parts);
  }

  @Override
  public final T visit(Condition condition) {
    return visitCondition(condition);
  }

  protected abstract T visitCondition(Condition condition);

  protected abstract T combine(String logicalOperator, List<T> parts);
}
