package com.realusecase.patterns.visitor;

import java.util.List;
import java.util.stream.Collectors;

public abstract class AbstractFilterVisitor<T> implements IFilterVisitor<T> {

  @Override
  public final T visit(Filter filter) {
    List<T> parts =
        filter.getConditions().stream()
            .map(condition -> condition.accept(this))
            .collect(Collectors.toList());
    return combine(filter.getLogicalOperator(), parts);
  }

  @Override
  public final T visit(Condition condition) {
    return visitCondition(condition);
  }

  protected abstract T visitCondition(Condition condition);

  protected abstract T combine(String logicalOperator, List<T> parts);
}
