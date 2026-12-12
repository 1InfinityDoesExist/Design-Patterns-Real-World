package com.realusecase.patterns;

import com.realusecase.patterns.adapter.DeclarativeDbSubstrateAdapter;
import com.realusecase.patterns.adapter.IDbSubstrateTarget;
import com.realusecase.patterns.adapter.adaptee.MongoSubstrateAdaptee;

public class AdapterDesignPattern {

  public static void main(String[] args) {
    IDbSubstrateTarget target = new DeclarativeDbSubstrateAdapter(new MongoSubstrateAdaptee());
    System.out.println(target.plan("customers"));
  }
}
