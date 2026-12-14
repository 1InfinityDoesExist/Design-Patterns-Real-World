package com.realusecase.patterns.adapter;

import com.realusecase.patterns.adapter.adaptee.IDbSubstrateAdaptee;
import java.util.List;
import java.util.stream.Collectors;

public class DeclarativeDbSubstrateAdapter implements IDbSubstrateTarget {

  private final IDbSubstrateAdaptee adaptee;

  public DeclarativeDbSubstrateAdapter(IDbSubstrateAdaptee adaptee) {
    this.adaptee = adaptee;
  }

  @Override
  public String plan(String modelId) {
    List<String> artifacts =
        adaptee.nativeStatements(modelId).stream()
            .map(statement -> adaptee.substrate() + ":" + statement.getCommand())
            .collect(Collectors.toList());
    return "plan(" + artifacts + ")";
  }
}
