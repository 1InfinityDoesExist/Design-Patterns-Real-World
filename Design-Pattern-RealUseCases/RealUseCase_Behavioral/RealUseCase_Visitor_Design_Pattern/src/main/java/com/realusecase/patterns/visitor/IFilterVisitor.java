package com.realusecase.patterns.visitor;

public interface IFilterVisitor<T> {

  T visit(Filter filter);

  T visit(Condition condition);
}
