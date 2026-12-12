package com.realusecase.patterns;

import com.realusecase.patterns.facade.QueryFacade;

public class FacadeDesignPattern {

  public static void main(String[] args) {
    QueryFacade facade = new QueryFacade();
    System.out.println(facade.executeAndIntersect("schema-1", "q1", "q2"));
  }
}
