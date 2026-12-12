package com.realusecase.patterns.proxy;

public class ConstructServiceImpl implements IConstructService {

  @Override
  public String fetch(String id) {
    System.out.println("hitting datastore for " + id);
    return "construct-" + id;
  }
}
