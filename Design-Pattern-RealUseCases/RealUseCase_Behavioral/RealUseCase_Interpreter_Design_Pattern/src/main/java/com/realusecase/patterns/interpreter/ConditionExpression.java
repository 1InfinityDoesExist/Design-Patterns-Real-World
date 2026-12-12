package com.realusecase.patterns.interpreter;

public class ConditionExpression implements IExpression {

  private final String field;
  private final String operator;
  private final String value;

  public ConditionExpression(String field, String operator, String value) {
    this.field = field;
    this.operator = operator;
    this.value = value;
  }

  @Override
  public String interpret() {
    return field + " " + operator + " '" + value + "'";
  }
}
