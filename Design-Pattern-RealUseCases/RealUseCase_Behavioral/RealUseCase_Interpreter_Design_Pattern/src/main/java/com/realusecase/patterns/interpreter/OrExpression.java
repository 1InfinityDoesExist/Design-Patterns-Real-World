package com.realusecase.patterns.interpreter;

public class OrExpression implements IExpression {

  private final IExpression left;
  private final IExpression right;

  public OrExpression(IExpression left, IExpression right) {
    this.left = left;
    this.right = right;
  }

  @Override
  public String interpret() {
    return "(" + left.interpret() + " OR " + right.interpret() + ")";
  }
}
