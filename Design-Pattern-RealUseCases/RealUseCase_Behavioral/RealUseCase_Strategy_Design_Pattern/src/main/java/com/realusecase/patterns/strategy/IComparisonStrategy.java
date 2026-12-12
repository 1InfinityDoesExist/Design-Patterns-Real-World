package com.realusecase.patterns.strategy;

public interface IComparisonStrategy {

  Criteria apply(Criteria criteria, Object value);
}
