package com.realusecase.patterns.strategy.concrete;

import com.realusecase.patterns.strategy.Criteria;
import com.realusecase.patterns.strategy.IComparisonStrategy;

public class EqualToComparisonStrategy implements IComparisonStrategy {

  @Override
  public Criteria apply(Criteria criteria, Object value) {
    return criteria.is(value);
  }
}
