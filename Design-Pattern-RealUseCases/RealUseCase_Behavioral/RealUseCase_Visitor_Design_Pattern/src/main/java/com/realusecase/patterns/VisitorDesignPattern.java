package com.realusecase.patterns;

import com.realusecase.patterns.visitor.Condition;
import com.realusecase.patterns.visitor.Filter;
import com.realusecase.patterns.visitor.MongoFilterVisitor;
import com.realusecase.patterns.visitor.SqlWhereVisitor;

public class VisitorDesignPattern {

  public static void main(String[] args) {
    Filter filter =
        new Filter("AND", new Condition("age", ">", "18"), new Condition("country", "=", "IN"));
    System.out.println("SQL:   " + filter.accept(new SqlWhereVisitor()));
    System.out.println("Mongo: " + filter.accept(new MongoFilterVisitor()));
  }
}
