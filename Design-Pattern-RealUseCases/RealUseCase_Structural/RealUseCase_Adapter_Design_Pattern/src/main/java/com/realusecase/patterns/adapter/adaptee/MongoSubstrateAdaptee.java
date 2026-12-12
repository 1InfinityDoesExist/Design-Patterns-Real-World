package com.realusecase.patterns.adapter.adaptee;

import java.util.Arrays;
import java.util.List;

public class MongoSubstrateAdaptee implements IDbSubstrateAdaptee {

  @Override
  public String substrate() {
    return "MONGODB";
  }

  @Override
  public List<EngineStatement> nativeStatements(String name) {
    return Arrays.asList(new EngineStatement(name, "db.createCollection(\"" + name + "\")"));
  }
}
