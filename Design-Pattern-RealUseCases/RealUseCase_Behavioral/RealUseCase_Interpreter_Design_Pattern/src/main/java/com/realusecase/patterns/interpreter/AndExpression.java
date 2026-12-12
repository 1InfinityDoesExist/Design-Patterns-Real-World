package com.realusecase.patterns.interpreter;

public class AndExpression implements IExpression {

  private final IExpression left;
  private final IExpression right;

  public AndExpression(IExpression left, IExpression right) {
    this.left = left;
    this.right = right;
  }

  @Override
  public String interpret() {
    return "(" + left.interpret() + " AND " + right.interpret() + ")";
  }
}
