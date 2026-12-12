package com.realusecase.patterns.composite;

public class UICondition extends AbstractUICondition {

  private final String field;
  private final String operator;
  private final String value;

  public UICondition(String field, String operator, String value) {
    this.field = field;
    this.operator = operator;
    this.value = value;
  }

  @Override
  public String toSql() {
    return field + " " + operator + " '" + value + "'";
  }
}
