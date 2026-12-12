package com.realusecase.patterns;

import com.realusecase.patterns.strategy.Criteria;
import com.realusecase.patterns.strategy.CriteriaFilterContext;
import com.realusecase.patterns.strategy.concrete.EqualToComparisonStrategy;
import com.realusecase.patterns.strategy.concrete.GreaterThanComparisonStrategy;

public class StrategyDesignPattern {

  public static void main(String[] args) {
    CriteriaFilterContext context = new CriteriaFilterContext(new EqualToComparisonStrategy());
    System.out.println(context.filter(new Criteria("age"), 18));

    context.setComparisonStrategy(new GreaterThanComparisonStrategy());
    System.out.println(context.filter(new Criteria("age"), 18));
  }
}
