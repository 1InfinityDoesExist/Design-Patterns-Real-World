package com.realusecase.patterns.strategy;

public class Criteria {

  private final String field;
  private String clause;

  public Criteria(String field) {
    this.field = field;
    this.clause = field;
  }

  public Criteria is(Object value) {
    this.clause = field + " = " + value;
    return this;
  }

  public Criteria gt(Object value) {
    this.clause = field + " > " + value;
    return this;
  }

  public Criteria lt(Object value) {
    this.clause = field + " < " + value;
    return this;
  }

  public Criteria in(Object value) {
    this.clause = field + " in " + value;
    return this;
  }

  @Override
  public String toString() {
    return clause;
  }
}
