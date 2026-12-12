package com.realusecase.patterns.strategy;

public class CriteriaFilterContext {

  private IComparisonStrategy comparisonStrategy;

  public CriteriaFilterContext(IComparisonStrategy comparisonStrategy) {
    this.comparisonStrategy = comparisonStrategy;
  }

  public void setComparisonStrategy(IComparisonStrategy comparisonStrategy) {
    this.comparisonStrategy = comparisonStrategy;
  }

  public Criteria filter(Criteria criteria, Object value) {
    return comparisonStrategy.apply(criteria, value);
  }
}
