package com.realusecase.patterns.adapter;

import com.realusecase.patterns.adapter.adaptee.EngineStatement;
import com.realusecase.patterns.adapter.adaptee.IDbSubstrateAdaptee;
import java.util.ArrayList;
import java.util.List;

public class DeclarativeDbSubstrateAdapter implements IDbSubstrateTarget {

  private final IDbSubstrateAdaptee adaptee;

  public DeclarativeDbSubstrateAdapter(IDbSubstrateAdaptee adaptee) {
    this.adaptee = adaptee;
  }

  @Override
  public String plan(String modelId) {
    List<String> artifacts = new ArrayList<>();
    for (EngineStatement statement : adaptee.nativeStatements(modelId)) {
      artifacts.add(adaptee.substrate() + ":" + statement.getCommand());
    }
    return "plan(" + artifacts + ")";
  }
}
