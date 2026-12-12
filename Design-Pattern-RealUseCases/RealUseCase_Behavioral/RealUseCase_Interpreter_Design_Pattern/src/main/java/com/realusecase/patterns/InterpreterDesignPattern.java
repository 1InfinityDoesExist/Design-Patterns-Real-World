package com.realusecase.patterns;

import com.realusecase.patterns.interpreter.AndExpression;
import com.realusecase.patterns.interpreter.ConditionExpression;
import com.realusecase.patterns.interpreter.IExpression;
import com.realusecase.patterns.interpreter.OrExpression;

public class InterpreterDesignPattern {

  public static void main(String[] args) {
    IExpression expression =
        new AndExpression(
            new ConditionExpression("age", ">", "18"),
            new OrExpression(
                new ConditionExpression("country", "=", "IN"),
                new ConditionExpression("country", "=", "US")));
    System.out.println(expression.interpret());
  }
}
