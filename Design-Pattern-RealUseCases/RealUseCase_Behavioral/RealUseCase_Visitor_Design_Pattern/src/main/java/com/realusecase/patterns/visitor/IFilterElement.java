package com.realusecase.patterns.visitor;

public interface IFilterElement {

  <T> T accept(IFilterVisitor<T> visitor);
}
